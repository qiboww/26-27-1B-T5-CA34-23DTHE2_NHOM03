package client;

import common.CryptoUtils;
import common.FileInfo;
import common.Protocol;
import common.TransferUtils;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.crypto.SecretKey;

/**
 * Một phiên TCP tới FileServer theo giao thức v1.
 * Các lệnh chạy tuần tự (synchronized). close() không khóa để có thể ngắt giữa chừng.
 *
 * @author 2280600436
 */
public final class FileClient implements AutoCloseable {
    private static final int CONNECT_TIMEOUT_MS = 5000;

    /** Server trả ERR nhưng phiên vẫn dùng tiếp được. */
    public static final class ServerException extends IOException {
        ServerException(String status) {
            super(status);
        }
    }

    private final Path keyFile;
    private String host;
    private int port;
    private volatile Socket socket;
    private volatile boolean closed;
    private DataInputStream in;
    private DataOutputStream out;

    public FileClient() {
        this(Path.of(System.getProperty("user.home"), ".nhom03-ltm", "transfer.key"));
    }

    public FileClient(Path keyFile) {
        this.keyFile = keyFile;
    }

    public synchronized void connect(String host, int port) throws IOException {
        this.host = host;
        this.port = port;
        open();
    }

    public boolean isConnected() {
        Socket s = socket;
        return !closed && s != null && !s.isClosed();
    }

    public synchronized List<FileInfo> list() throws IOException {
        if (!isConnected()) {
            throw new IOException("Chưa kết nối");
        }
        try {
            out.writeUTF(Protocol.LIST);
            out.flush();
            return Protocol.readList(in);
        } catch (IOException e) {
            if (("LIST: " + Protocol.ERR + " TOO_MANY_FILES").equals(e.getMessage())) {
                throw new ServerException("ERR TOO_MANY_FILES");
            }
            drop();
            throw e;
        }
    }

    /** Trả về tên mà server đã lưu. */
    public synchronized String upload(Path source, IntConsumer progress, Consumer<String> stage)
            throws IOException {
        String name = source.getFileName().toString();
        if (!Protocol.validName(name)) {
            throw new IOException("Tên tệp không được hỗ trợ: " + name);
        }
        SecretKey key = loadKey();
        Path work = Files.createTempDirectory("nhom03-send-");
        try {
            stage.accept("Đang nén tệp…");
            // Nén xong mới gửi lệnh, để server không phải chờ trong lúc nén tệp lớn.
            try (var file = TransferUtils.prepare(source, work)) {
                ensureAlive();
                try {
                    sendRequest(Protocol.UPLOAD, name);
                    requireOk();
                    stage.accept("Đang mã hóa và gửi…");
                    file.send(out, Protocol.UPLOAD, name, key, percent -> {
                        progress.accept(percent);
                        if (percent == 100) {
                            stage.accept("Đang chờ server kiểm tra…");
                        }
                    });
                    out.flush();
                    requireOk();
                    return in.readUTF();
                } catch (ServerException e) {
                    throw e;
                } catch (IOException e) {
                    drop();
                    throw e;
                }
            }
        } finally {
            Files.deleteIfExists(work);
        }
    }

    /** Lưu vào target, không ghi đè tệp đã có. */
    public synchronized void download(String name, Path target, IntConsumer progress,
                                      Consumer<String> stage) throws IOException {
        Path destination = target.toAbsolutePath();
        if (Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(destination.toString());
        }
        SecretKey key = loadKey();
        // Thư mục tạm nằm cạnh tệp đích để Files.move chỉ là đổi tên trên cùng ổ đĩa.
        Path work = Files.createTempDirectory(destination.getParent(), ".nhom03-");
        try {
            ensureAlive();
            TransferUtils.Received received;
            try {
                stage.accept("Đang chờ server chuẩn bị tệp…");
                sendRequest(Protocol.DOWNLOAD, name);
                requireOk();
                stage.accept("Đang nhận và giải mã…");
                received = TransferUtils.receive(in, Protocol.DOWNLOAD, name, key, work, percent -> {
                    progress.accept(percent);
                    if (percent == 100) {
                        stage.accept("Đang giải nén và kiểm tra SHA-256…");
                    }
                });
            } catch (ServerException e) {
                throw e;
            } catch (IOException e) {
                drop(); // Luồng có thể còn dữ liệu dở dang (sai khóa, mất mạng...).
                throw e;
            }
            try (received) {
                Files.move(received.path(), destination);
            }
        } finally {
            Files.deleteIfExists(work);
        }
    }

    /** Gửi QUIT rồi đóng. Gọi khi không có lệnh nào đang chạy. */
    public synchronized void quit() throws IOException {
        try {
            if (isConnected()) {
                out.writeUTF(Protocol.QUIT);
                out.flush();
                in.read(); // Chờ server đóng kết nối (EOF).
            }
        } finally {
            close();
        }
    }

    /** Ngắt ngay, an toàn khi gọi từ luồng khác. Đối tượng này không dùng lại được. */
    @Override public void close() {
        closed = true;
        drop();
    }

    private void open() throws IOException {
        drop();
        Socket next = new Socket();
        socket = next;
        try {
            if (closed) {
                throw new IOException("Đã ngắt kết nối");
            }
            next.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            next.setSoTimeout(Protocol.READ_TIMEOUT_MS);
            in = new DataInputStream(new BufferedInputStream(next.getInputStream()));
            out = new DataOutputStream(new BufferedOutputStream(next.getOutputStream()));
        } catch (IOException e) {
            drop();
            throw e;
        }
    }

    /** Server đóng phiên nhàn rỗi sau 60 giây, nên thử LIST và nối lại trước khi truyền tệp. */
    private void ensureAlive() throws IOException {
        try {
            list();
        } catch (ServerException e) {
            // Phiên vẫn sống.
        } catch (IOException e) {
            open();
        }
    }

    private SecretKey loadKey() throws IOException {
        if (Files.notExists(keyFile)) {
            throw new IOException("Chưa có khóa. Chép transfer.key của server vào " + keyFile);
        }
        return CryptoUtils.loadKey(keyFile);
    }

    private void sendRequest(String command, String name) throws IOException {
        out.writeUTF(command);
        out.writeUTF(name);
        out.flush();
    }

    private void requireOk() throws IOException {
        String status = in.readUTF();
        if (Protocol.OK.equals(status)) {
            return;
        }
        // Hai mã này server gửi xong là đóng phiên.
        if (status.endsWith("TRANSFER_FAILED") || status.endsWith("BAD_COMMAND")) {
            throw new IOException(status);
        }
        throw new ServerException(status);
    }

    private void drop() {
        Socket s = socket;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
                // Đang đóng, không còn gì để xử lý.
            }
        }
    }
}
