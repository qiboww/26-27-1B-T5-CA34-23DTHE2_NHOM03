package common;

import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.function.IntConsumer;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;

import static common.Protocol.*;

/** Chỉ xử lý phần tệp. Bên gọi quản lý lệnh, phản hồi, flush và vòng đời socket. */
public final class TransferUtils {
    private TransferUtils() {}

    public static final IntConsumer NO_PROGRESS = percent -> {};

    public record Stats(long originalSize, long gzipSize) {}

    /** Dùng try-with-resources. Di chuyển path() đến đích trước khi đóng nếu muốn giữ tệp. */
    public record Received(Path path, Stats stats) implements AutoCloseable {
        @Override public void close() throws IOException {
            Files.deleteIfExists(path);
        }
    }

    public static final class Prepared implements AutoCloseable {
        private final Path gzip;
        private final Stats stats;
        private final byte[] hash;

        private Prepared(Path gzip, Stats stats, byte[] hash) {
            this.gzip = gzip;
            this.stats = stats;
            this.hash = hash;
        }

        public Stats stats() {
            return stats;
        }

        public void send(DataOutput out, String command, String name, SecretKey key,
                         IntConsumer progress) throws IOException {
            checkRequest(command, name);
            byte[] id = CryptoUtils.randomBytes(16);
            out.writeByte(TRANSFER_VERSION);
            out.writeLong(stats.originalSize());
            out.writeLong(stats.gzipSize());
            out.write(hash);
            out.write(id);
            try (var source = new DataInputStream(Files.newInputStream(gzip))) {
                long sent = 0;
                for (int index = 0; sent < stats.gzipSize(); index++) {
                    int size = (int) Math.min(BUFFER_SIZE, stats.gzipSize() - sent);
                    byte[] data = read(source, size);
                    byte[] nonce = CryptoUtils.randomBytes(CryptoUtils.NONCE_SIZE);
                    byte[] aad = metadata(command, name, stats, hash, id, index);
                    out.write(nonce);
                    out.write(CryptoUtils.process(Cipher.ENCRYPT_MODE, key, nonce, aad, data));
                    sent += size;
                    progress.accept((int) (sent * 100 / stats.gzipSize()));
                }
            }
        }

        @Override public void close() throws IOException {
            Files.deleteIfExists(gzip);
        }
    }

    /** Nén trước khi gửi lệnh để biết kích thước, kể cả với tệp rỗng. */
    public static Prepared prepare(Path source, Path work) throws IOException {
        if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)
                || Files.size(source) > MAX_FILE_SIZE) {
            throw new IOException("Tệp không hợp lệ hoặc quá lớn");
        }
        Path gzip = Files.createTempFile(work, "send-", ".part");
        try {
            var digest = HashUtils.sha256();
            long original = CompressUtils.compress(source, gzip, digest);
            return new Prepared(gzip, new Stats(original, Files.size(gzip)), digest.digest());
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(gzip);
            throw e;
        }
    }

    public static Received receive(DataInput in, String command, String name, SecretKey key,
                                   Path work, IntConsumer progress) throws IOException {
        checkRequest(command, name);
        if (in.readUnsignedByte() != TRANSFER_VERSION) {
            throw new IOException("Sai phiên bản truyền tệp");
        }
        var stats = new Stats(in.readLong(), in.readLong());
        if (stats.originalSize() < 0 || stats.originalSize() > MAX_FILE_SIZE
                || stats.gzipSize() < 1 || stats.gzipSize() > MAX_COMPRESSED_SIZE
                || stats.originalSize() + stats.gzipSize() > Files.getFileStore(work).getUsableSpace()) {
            throw new IOException("Kích thước không hợp lệ hoặc thiếu chỗ trống");
        }
        byte[] hash = read(in, 32);
        byte[] id = read(in, 16);
        Path gzip = Files.createTempFile(work, "receive-", ".part");
        try {
            try (var out = Files.newOutputStream(gzip)) {
                long done = 0;
                for (int index = 0; done < stats.gzipSize(); index++) {
                    int size = (int) Math.min(BUFFER_SIZE, stats.gzipSize() - done);
                    byte[] nonce = read(in, CryptoUtils.NONCE_SIZE);
                    byte[] encrypted = read(in, size + CryptoUtils.TAG_SIZE);
                    byte[] aad = metadata(command, name, stats, hash, id, index);
                    out.write(CryptoUtils.process(Cipher.DECRYPT_MODE, key, nonce, aad, encrypted));
                    done += size;
                    progress.accept((int) (done * 100 / stats.gzipSize()));
                }
            }
            Path result = Files.createTempFile(work, "verified-", ".part");
            try {
                CompressUtils.decompress(gzip, result, stats.originalSize(), hash);
                return new Received(result, stats);
            } catch (IOException | RuntimeException e) {
                Files.deleteIfExists(result);
                throw e;
            }
        } finally {
            Files.deleteIfExists(gzip);
        }
    }

    private static byte[] read(DataInput in, int size) throws IOException {
        byte[] data = new byte[size];
        in.readFully(data);
        return data;
    }

    private static void checkRequest(String command, String name) throws IOException {
        if (!(UPLOAD.equals(command) || DOWNLOAD.equals(command)) || !validName(name)) {
            throw new IOException("Lệnh hoặc tên tệp không hợp lệ");
        }
    }

    // Gắn từng khối với đúng phiên truyền, chiều truyền, tên và vị trí trong tệp.
    private static byte[] metadata(String command, String name, Stats stats, byte[] hash,
                                   byte[] id, int index) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.writeByte(TRANSFER_VERSION);
        out.writeUTF(command);
        out.writeUTF(name);
        out.writeLong(stats.originalSize());
        out.writeLong(stats.gzipSize());
        out.write(hash);
        out.write(id);
        out.writeInt(index);
        return bytes.toByteArray();
    }
}
