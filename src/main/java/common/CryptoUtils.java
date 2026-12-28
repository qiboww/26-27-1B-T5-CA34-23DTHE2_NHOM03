package common;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class CryptoUtils {
    static final int NONCE_SIZE = 12;
    static final int TAG_SIZE = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private CryptoUtils() {}

    /** Tạo một lần trên máy chủ. Không ghi đè khóa đang dùng. */
    public static void createKey(Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(file, PosixFilePermissions.asFileAttribute(
                    PosixFilePermissions.fromString("rw-------")));
        } else {
            Files.createFile(file);
        }
        Files.write(file, randomBytes(32));
    }

    public static SecretKey loadKey(Path file) throws IOException {
        try (var input = Files.newInputStream(file)) {
            byte[] bytes = input.readNBytes(33);
            if (bytes.length != 32) {
                throw new IOException("Cần tệp khóa AES gồm đúng 32 byte nhị phân");
            }
            return new SecretKeySpec(bytes, "AES");
        }
    }

    static byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    // Mỗi khối được xác thực riêng để không phải giữ cả tệp trong bộ nhớ.
    static byte[] process(int mode, SecretKey key, byte[] nonce, byte[] aad, byte[] data)
            throws IOException {
        try {
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(TAG_SIZE * 8, nonce));
            cipher.updateAAD(aad);
            return cipher.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IOException("Không thể mã hóa hoặc xác thực khối", e);
        }
    }
}
