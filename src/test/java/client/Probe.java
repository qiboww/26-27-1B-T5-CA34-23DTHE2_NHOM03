package client;

import common.FileInfo;
import common.TransferUtils;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.crypto.SecretKey;

import static common.Protocol.*;
import static common.TransferUtils.NO_PROGRESS;

/** Client kiểm thử cho Duy đối chiếu thứ tự đọc/ghi. Không phụ thuộc server.*. */
public final class Probe implements AutoCloseable {
    private final Socket socket = new Socket();
    private final DataInputStream in;
    private final DataOutputStream out;

    public Probe(String host, int port) throws IOException {
        socket.connect(new InetSocketAddress(host, port), 5000);
        socket.setSoTimeout(READ_TIMEOUT_MS);
        in = new DataInputStream(socket.getInputStream());
        out = new DataOutputStream(socket.getOutputStream());
    }

    public List<FileInfo> list() throws IOException {
        out.writeUTF(LIST);
        out.flush();
        return readList(in);
    }

    private void start(String command, String name) throws IOException {
        out.writeUTF(command);
        out.writeUTF(name);
        out.flush();
        requireOk(in);
    }

    public String upload(Path source, Path work, SecretKey key) throws IOException {
        String name = source.getFileName().toString();
        try (var file = TransferUtils.prepare(source, work)) {
            start(UPLOAD, name);
            file.send(out, UPLOAD, name, key, NO_PROGRESS);
            out.flush();
            requireOk(in);
            return in.readUTF();
        }
    }

    public void download(String name, Path target, Path work, SecretKey key) throws IOException {
        start(DOWNLOAD, name);
        try (var file = TransferUtils.receive(in, DOWNLOAD, name, key, work, NO_PROGRESS)) {
            Files.move(file.path(), target);
        }
    }

    public void quit() throws IOException {
        out.writeUTF(QUIT);
        out.flush();
        if (in.read() != -1) {
            throw new IOException("Cần EOF sau QUIT");
        }
    }

    @Override public void close() throws IOException {
        socket.close();
    }

    public static void main(String[] args) throws IOException {
        try (var client = new Probe(args[0], Integer.parseInt(args[1]))) {
            var files = client.list();
            System.out.println("LIST OK | " + files.size());
            files.forEach(System.out::println);
            client.quit();
            System.out.println("QUIT OK");
        }
    }
}
