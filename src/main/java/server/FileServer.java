package server;

import common.CryptoUtils;
import common.Protocol;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.crypto.SecretKey;

public final class FileServer implements AutoCloseable {
    public static final int MAX_CLIENTS = 16;
    private final ServerSocket listener;
    private final Storage storage;
    private final ServerLog log;
    private final SecretKey key;
    private final Set<Socket> active = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(
            0, MAX_CLIENTS, 30, TimeUnit.SECONDS, new SynchronousQueue<>());

    public FileServer(InetAddress address, int port, Storage storage, ServerLog log, SecretKey key)
            throws IOException {
        this.storage = storage;
        this.log = log;
        this.key = key;
        listener = new ServerSocket(port, MAX_CLIENTS, address);
    }

    public int port() {
        return listener.getLocalPort();
    }

    public void serve() throws IOException {
        while (!listener.isClosed()) {
            Socket socket;
            try {
                socket = listener.accept();
            } catch (SocketException e) {
                if (listener.isClosed()) {
                    return;
                }
                throw e;
            }
            active.add(socket);
            try {
                pool.execute(() -> {
                    try {
                        new ClientHandler(socket, storage, log, key).run();
                    } finally {
                        active.remove(socket);
                    }
                });
            } catch (RejectedExecutionException e) {
                active.remove(socket);
                socket.close();
                log.record(socket.getRemoteSocketAddress().toString(), "CONNECT", "BUSY", null);
            }
        }
    }

    @Override public void close() throws IOException {
        listener.close();
        pool.shutdownNow();
        // Đóng socket để đánh thức cả read và write đang chờ.
        for (Socket socket : active) {
            try {
                socket.close();
            } catch (IOException e) {
                log.record("local", "CLOSE", e.getClass().getSimpleName(), null);
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Path keyFile = Path.of(System.getProperty("user.home"), ".nhom03-ltm", "transfer.key");
        if (args.length == 1 && "--init-key".equals(args[0])) {
            CryptoUtils.createKey(keyFile);
            System.out.println("Đã tạo khóa riêng tại " + keyFile);
            return;
        }
        if (args.length > 3 || (args.length > 0 && args[0].startsWith("--"))) {
            System.out.println("FileServer [địa-chỉ-bind [cổng [thư-mục-kho]]] hoặc --init-key");
            return;
        }
        InetAddress address = InetAddress.getByName(args.length > 0 ? args[0] : "127.0.0.1");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Protocol.DEFAULT_PORT;
        Path root = Path.of(args.length > 2 ? args[2] : "server_storage");
        var storage = new StorageManager(root);
        if (Files.exists(keyFile) && keyFile.toRealPath().startsWith(root.toRealPath())) {
            throw new IOException("Khóa phải nằm ngoài kho chia sẻ");
        }
        SecretKey key = Files.notExists(keyFile) ? null : CryptoUtils.loadKey(keyFile);
        ServerLog console = (peer, action, status, stats) -> System.out.printf(
                "%s %s %s %s%n", peer, action, status, stats == null ? "" : stats);
        try (var server = new FileServer(address, port, storage, console, key)) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    server.close();
                } catch (IOException e) {
                    System.err.println(e.getMessage());
                }
            }));
            System.out.printf("TCP %s:%d | %s | %s%n", address.getHostAddress(), server.port(),
                    root.toAbsolutePath(), key == null ? "LIST, QUIT (thiếu khóa)" : "LIST, UPLOAD, DOWNLOAD, QUIT");
            server.serve();
        }
    }
}
