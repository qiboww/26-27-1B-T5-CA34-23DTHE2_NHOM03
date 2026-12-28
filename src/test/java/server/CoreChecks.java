package server;

import client.Probe;
import common.CryptoUtils;
import common.FileInfo;
import common.HashUtils;
import common.Protocol;
import common.TransferUtils;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.crypto.SecretKey;

/** Chạy qua mvn test. Toàn bộ khóa, kho và tệp mẫu được tạo trong thư mục tạm. */
public final class CoreChecks {
    private static final String HOST = "127.0.0.1";

    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("cmp180-");
        try {
            Path keyPath = base.resolve("test.key");
            CryptoUtils.createKey(keyPath);
            SecretKey key = CryptoUtils.loadKey(keyPath);
            expectError(null, () -> CryptoUtils.createKey(keyPath));
            var store = new DemoStorage(base.resolve("storage"));
            var work = Files.createDirectory(base.resolve("client-work"));
            var empty = Files.createFile(base.resolve("empty.txt"));
            var sample = base.resolve("Báo cáo.bin");
            int blocks = args.length == 0 ? 40 : Integer.parseInt(args[0]);
            try (var output = Files.newOutputStream(sample)) {
                var random = new Random(42);
                byte[] bytes = new byte[Protocol.BUFFER_SIZE];
                for (int i = 0; i < blocks; i++) {
                    random.nextBytes(bytes);
                    output.write(bytes);
                }
            }
            check(!Protocol.validName("../file") && !Protocol.validName("..\\file")
                    && !Protocol.validName(".work") && !Protocol.validName("a/b"), "Tên không an toàn");
            // Tệp nhỏ riêng cho phép sửa một byte để kiểm tra tag mà không nạp tệp lớn.
            var small = Files.writeString(base.resolve("small.txt"), "Lập trình mạng".repeat(30));
            checkAuthentication(small, work, key);
            var interrupted = new CountDownLatch(1);
            ServerLog log = (peer, action, result, stats) -> {
                if ("ERR TRANSFER_FAILED".equals(result)) {
                    interrupted.countDown();
                }
            };
            try (var tasks = Executors.newSingleThreadExecutor();
                 var server = new FileServer(InetAddress.getByName(HOST), 0, store, log, key)) {
                var serving = tasks.submit(() -> { server.serve(); return null; });
                try (var first = new Probe(HOST, server.port());
                     var second = new Probe(HOST, server.port())) {
                    check(first.list().isEmpty() && second.list().isEmpty(), "Kho ban đầu");
                    for (var source : new Path[] {empty, sample}) {
                        String name = first.upload(source, work, key);
                        check(name.equals(source.getFileName().toString()), "Tên sau upload");
                        check(second.list().contains(new FileInfo(name, Files.size(source))), "LIST");
                        Path target = base.resolve("copy-" + name);
                        second.download(name, target, work, key);
                        check(Files.mismatch(source, target) == -1
                                && HashUtils.sha256(source).equals(HashUtils.sha256(target)), "Nội dung");
                    }
                    expectError("ERR EXISTS", () -> first.upload(empty, work, key));
                    expectError("ERR NOT_FOUND", () -> second.download("missing", sample, work, key));
                    expectError("ERR INVALID_NAME", () -> second.download("../test.key", sample, work, key));
                    interruptUpload(server.port());
                    check(interrupted.await(5, TimeUnit.SECONDS), "Server phải hủy upload dở");
                    check(first.list().size() == 2, "Tệp dở không được công bố");
                    first.quit();
                    check(second.list().size() == 2, "Phiên khác vẫn hoạt động");
                    second.quit();
                    checkEmpty(work);
                    checkEmpty(store.workspace());
                }
                server.close();
                serving.get(5, TimeUnit.SECONDS);
            }
            System.out.println("PASS: TCP LIST / UPLOAD / DOWNLOAD / QUIT, "
                    + Files.size(sample) + " B, SHA-256, AES-GCM, lỗi và dọn tệp tạm");
        } finally {
            try (var paths = Files.walk(base)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static void checkAuthentication(Path source, Path work, SecretKey key) throws IOException {
        String name = source.getFileName().toString();
        var data = new ByteArrayOutputStream();
        try (var file = TransferUtils.prepare(source, work)) {
            file.send(new DataOutputStream(data), Protocol.UPLOAD, name, key, TransferUtils.NO_PROGRESS);
        }
        byte[] bytes = data.toByteArray();
        Path other = source.resolveSibling("other.key");
        CryptoUtils.createKey(other);
        expectError(null, () -> receive(bytes, name, CryptoUtils.loadKey(other), work));
        expectError(null, () -> receive(bytes, "renamed.txt", key, work));
        bytes[bytes.length - 1] ^= 1;
        expectError(null, () -> receive(bytes, name, key, work));
        checkEmpty(work);
    }

    private static void receive(byte[] bytes, String name, SecretKey key, Path work) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        try (var file = TransferUtils.receive(in, Protocol.UPLOAD, name, key, work,
                TransferUtils.NO_PROGRESS)) {
            throw new AssertionError("Đã nhận nhầm dữ liệu sai xác thực");
        }
    }

    private static void interruptUpload(int port) throws IOException {
        try (var socket = new Socket(HOST, port)) {
            socket.setSoTimeout(5000);
            var out = new DataOutputStream(socket.getOutputStream());
            out.writeUTF(Protocol.UPLOAD);
            out.writeUTF("broken.bin");
            out.flush();
            Protocol.requireOk(new DataInputStream(socket.getInputStream()));
            out.writeByte(Protocol.TRANSFER_VERSION);
            out.writeLong(100);
            out.writeLong(120);
            out.write(new byte[52]); // Đã gửi hash, ID và một phần nonce.
            out.flush();
        }
    }

    private interface Operation {
        void run() throws IOException;
    }

    private static void expectError(String message, Operation op) {
        try {
            op.run();
            throw new AssertionError("Thiếu lỗi " + message);
        } catch (IOException e) {
            check(message == null || message.equals(e.getMessage()), "Sai phản hồi: " + e);
        }
    }

    private static void checkEmpty(Path work) throws IOException {
        try (var files = Files.list(work)) {
            check(files.findAny().isEmpty(), "Còn tệp tạm");
        }
    }

    private static void check(boolean valid, String description) {
        if (!valid) {
            throw new AssertionError(description);
        }
    }
}
