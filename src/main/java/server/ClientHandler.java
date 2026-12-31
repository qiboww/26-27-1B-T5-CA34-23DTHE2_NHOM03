package server;

import common.TransferUtils;
import common.TransferUtils.Stats;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.NoSuchFileException;
import javax.crypto.SecretKey;

import static common.Protocol.*;
import static common.TransferUtils.NO_PROGRESS;

/** Một phiên TCP đọc tuần tự các yêu cầu. Chỉ tiếp tục khi biết rõ biên bản tin. */
final class ClientHandler implements Runnable {
    private final Socket socket;
    private final Storage storage;
    private final ServerLog log;
    private final SecretKey key;
    private final String peer;

    ClientHandler(Socket socket, Storage storage, ServerLog log, SecretKey key) {
        this.socket = socket;
        this.storage = storage;
        this.log = log;
        this.key = key;
        peer = socket.getRemoteSocketAddress().toString();
    }

    @Override public void run() {
        String action = "CONNECT";
        try (socket) {
            socket.setSoTimeout(READ_TIMEOUT_MS);
            var in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            var out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            log.record(peer, action, OK, null);
            while (true) {
                action = "READ";
                String command = in.readUTF();
                action = switch (command) {
                    case LIST, UPLOAD, DOWNLOAD, QUIT -> command;
                    default -> "UNKNOWN";
                };
                switch (action) {
                    case QUIT -> {
                        log.record(peer, QUIT, OK, null);
                        return;
                    }
                    case LIST -> {
                        var files = storage.list();
                        writeList(out, files);
                        log.record(peer, LIST, files.size() > MAX_FILES ? "TOO_MANY_FILES" : OK, null);
                    }
                    case UPLOAD, DOWNLOAD -> {
                        String name = in.readUTF();
                        if (!validName(name)) {
                            reply(out, action, "ERR INVALID_NAME", null);
                        } else if (key == null) {
                            reply(out, action, "ERR KEY_REQUIRED", null);
                        } else if (UPLOAD.equals(action)) {
                            if (!upload(in, out, name)) {
                                return;
                            }
                        } else {
                            download(out, name);
                        }
                    }
                    default -> {
                        reply(out, action, "ERR BAD_COMMAND", null);
                        return;
                    }
                }
                out.flush();
            }
        } catch (IOException e) {
            log.record(peer, action, e.getClass().getSimpleName(), null);
        }
    }

    private boolean upload(DataInputStream in, DataOutputStream out, String name) throws IOException {
        out.writeUTF(OK); // Cho phép client bắt đầu gửi nội dung.
        out.flush();
        try (var file = TransferUtils.receive(in, UPLOAD, name, key, storage.workspace(), NO_PROGRESS)) {
            String saved;
            try {
                saved = storage.publish(file.path(), name);
            } catch (FileAlreadyExistsException e) {
                reply(out, UPLOAD, "ERR EXISTS", file.stats());
                return true;
            }
            out.writeUTF(OK);
            out.writeUTF(saved);
            out.flush();
            log.record(peer, UPLOAD, OK, file.stats());
            return true;
        } catch (IOException e) {
            // Không tiếp tục đọc lệnh từ luồng có thể còn dữ liệu nhị phân.
            reply(out, UPLOAD, "ERR TRANSFER_FAILED", null);
            return false;
        }
    }

    private void download(DataOutputStream out, String name) throws IOException {
        TransferUtils.Prepared file;
        try {
            file = TransferUtils.prepare(storage.lookup(name), storage.workspace());
        } catch (NoSuchFileException e) {
            reply(out, DOWNLOAD, "ERR NOT_FOUND", null);
            return;
        } catch (IOException e) {
            reply(out, DOWNLOAD, "ERR UNAVAILABLE", null);
            return;
        }
        // Sau OK, khi có lỗi chỉ đóng phiên, không chèn chuỗi lỗi giữa các khối.
        try (file) {
            out.writeUTF(OK);
            file.send(out, DOWNLOAD, name, key, NO_PROGRESS);
            out.flush();
            log.record(peer, DOWNLOAD, OK, file.stats());
        }
    }

    private void reply(DataOutputStream out, String action, String status, Stats stats)
            throws IOException {
        out.writeUTF(status);
        out.flush();
        log.record(peer, action, status, stats);
    }
}
