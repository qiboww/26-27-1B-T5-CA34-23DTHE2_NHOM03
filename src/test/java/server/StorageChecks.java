package server;

import client.Probe;
import common.CryptoUtils;
import common.FileInfo;
import common.Protocol;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.crypto.SecretKey;

/** Kiểm thử StorageManager bằng thư mục tạm riêng. Chạy qua mvn test. */
public final class StorageChecks {
    private static final String HOST = "127.0.0.1";

    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("cmp180-storage-");
        try {
            checkNames(new StorageManager(base.resolve("names")));
            checkListAndLookup(base);
            checkParallelPublish(new StorageManager(base.resolve("parallel")));
            checkParallelUpload(base);
            System.out.println("PASS: STORAGE trùng tên, tên dài, LIST, liên kết, "
                    + "publish song song và upload TCP song song");
        } finally {
            try (var paths = Files.walk(base)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static void checkNames(StorageManager store) throws IOException {
        equal("Báo cáo.pdf", put(store, "Báo cáo.pdf", "một"));
        equal("Báo cáo (1).pdf", put(store, "Báo cáo.pdf", "hai"));
        equal("Báo cáo (2).pdf", put(store, "Báo cáo.pdf", "ba"));
        equal("một", Files.readString(store.lookup("Báo cáo.pdf")));
        equal("hai", Files.readString(store.lookup("Báo cáo (1).pdf")));
        equal("ba", Files.readString(store.lookup("Báo cáo (2).pdf")));
        equal("README", put(store, "README", "a"));
        equal("README (1)", put(store, "README", "b"));

        String longest = "ệ".repeat(78) + "ab.txt"; // 78 × 3 + 6 = 240 byte.
        equal(longest, put(store, longest, "a"));
        String renamed = put(store, longest, "b");
        check(Protocol.validName(renamed) && renamed.endsWith(" (1).txt"), "Tên dài: " + renamed);

        for (String bad : List.of("../x", "a/b", ".work", "CON", "")) {
            Path part = Files.createTempFile(store.workspace(), "verified-", ".part");
            try {
                store.publish(part, bad);
                throw new AssertionError("Đã nhận tên xấu: " + bad);
            } catch (IOException expected) {
                Files.delete(part);
            }
        }
        checkEmpty(store.workspace());
    }

    private static void checkListAndLookup(Path base) throws IOException {
        Path root = base.resolve("list");
        var store = new StorageManager(root);
        check(store.list().isEmpty(), "Kho rỗng");
        put(store, "b.txt", "12345");
        put(store, "A.txt", "");
        Files.writeString(store.workspace().resolve("receive-1.part"), "đang nhận");
        Files.createDirectory(root.resolve("folder"));
        Path secret = Files.writeString(base.resolve("secret.txt"), "ngoài kho");
        try {
            Files.createSymbolicLink(root.resolve("link.txt"), secret);
            missing(store, "link.txt");
        } catch (IOException | UnsupportedOperationException e) {
            // Windows cần quyền riêng để tạo liên kết.
            System.out.println("BỎ QUA: máy này không cho tạo liên kết tượng trưng");
        }
        equal(List.of(new FileInfo("A.txt", 0), new FileInfo("b.txt", 5)), store.list());
        for (String name : List.of("missing", "folder", "../secret.txt", ".work")) {
            missing(store, name);
        }
    }

    private static void checkParallelPublish(StorageManager store) throws Exception {
        int count = 32;
        var start = new CyclicBarrier(count);
        var results = new ArrayList<Future<String>>();
        try (var pool = Executors.newFixedThreadPool(count)) {
            for (int i = 0; i < count; i++) {
                String content = "phiên " + i;
                results.add(pool.submit(() -> {
                    Path part = part(store, content);
                    start.await(10, TimeUnit.SECONDS);
                    return store.publish(part, "same.txt");
                }));
            }
        }
        var names = new HashSet<String>();
        for (int i = 0; i < count; i++) {
            String name = results.get(i).get();
            check(names.add(name), "Cấp trùng tên " + name);
            equal("phiên " + i, Files.readString(store.lookup(name)));
        }
        equal(count, store.list().size());
    }

    /** T05: hai client gửi cùng tên cùng lúc, client thứ ba gọi LIST. */
    private static void checkParallelUpload(Path base) throws Exception {
        Path keyPath = base.resolve("test.key");
        CryptoUtils.createKey(keyPath);
        SecretKey key = CryptoUtils.loadKey(keyPath);
        var store = new StorageManager(base.resolve("tcp"));
        var sources = new ArrayList<Path>();
        for (String content : List.of("client một".repeat(5000), "client hai".repeat(9000))) {
            Path folder = Files.createDirectory(base.resolve("client" + sources.size()));
            sources.add(Files.writeString(folder.resolve("baocao.txt"), content));
        }
        ServerLog quiet = (peer, action, result, stats) -> { };
        try (var pool = Executors.newFixedThreadPool(3);
             var server = new FileServer(InetAddress.getByName(HOST), 0, store, quiet, key)) {
            var serving = pool.submit(() -> { server.serve(); return null; });
            var start = new CyclicBarrier(2);
            var uploads = new ArrayList<Future<String>>();
            for (Path source : sources) {
                uploads.add(pool.submit(() -> {
                    try (var client = new Probe(HOST, server.port())) {
                        start.await(10, TimeUnit.SECONDS);
                        String saved = client.upload(source, source.getParent(), key);
                        client.quit();
                        return saved;
                    }
                }));
            }
            var saved = new ArrayList<String>();
            for (var upload : uploads) {
                saved.add(upload.get(20, TimeUnit.SECONDS));
            }
            equal(Set.of("baocao.txt", "baocao (1).txt"), Set.copyOf(saved));
            try (var third = new Probe(HOST, server.port())) {
                equal(2, third.list().size());
                for (int i = 0; i < 2; i++) {
                    Path copy = base.resolve("copy" + i);
                    third.download(saved.get(i), copy, base.resolve("client0"), key);
                    check(Files.mismatch(sources.get(i), copy) == -1, "Nội dung " + saved.get(i));
                }
                third.quit();
            }
            server.close();
            serving.get(5, TimeUnit.SECONDS);
        }
        checkEmpty(store.workspace());
    }

    private static String put(Storage store, String name, String content) throws IOException {
        return store.publish(part(store, content), name);
    }

    private static Path part(Storage store, String content) throws IOException {
        return Files.writeString(Files.createTempFile(store.workspace(), "verified-", ".part"), content);
    }

    private static void missing(Storage store, String name) throws IOException {
        try {
            store.lookup(name);
        } catch (NoSuchFileException expected) {
            return;
        }
        throw new AssertionError("lookup phải từ chối " + name);
    }

    private static void checkEmpty(Path work) throws IOException {
        try (var files = Files.list(work)) {
            check(files.findAny().isEmpty(), "Còn tệp tạm");
        }
    }

    private static void equal(Object expected, Object actual) {
        check(expected.equals(actual), "Cần " + expected + ", nhận " + actual);
    }

    private static void check(boolean valid, String description) {
        if (!valid) {
            throw new AssertionError(description);
        }
    }
}
