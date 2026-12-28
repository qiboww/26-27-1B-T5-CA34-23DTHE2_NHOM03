package common;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Băm trên dữ liệu gốc trong cùng lượt đọc hoặc giải nén. */
public final class CompressUtils {
    private CompressUtils() {}

    static long compress(Path source, Path temp, MessageDigest digest) throws IOException {
        try (var in = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS);
             var out = new GZIPOutputStream(Files.newOutputStream(temp), Protocol.BUFFER_SIZE)) {
            return copy(in, out, Protocol.MAX_FILE_SIZE, digest);
        }
    }

    static void decompress(Path temp, Path result, long size, byte[] hash) throws IOException {
        var digest = HashUtils.sha256();
        try (var in = new GZIPInputStream(Files.newInputStream(temp), Protocol.BUFFER_SIZE);
             var out = Files.newOutputStream(result)) {
            if (copy(in, out, size, digest) != size || !MessageDigest.isEqual(hash, digest.digest())) {
                throw new IOException("Sai kích thước hoặc SHA-256");
            }
        }
    }

    private static long copy(InputStream in, OutputStream out, long limit, MessageDigest hash)
            throws IOException {
        byte[] buffer = new byte[Protocol.BUFFER_SIZE];
        long total = 0;
        for (int n; (n = in.read(buffer)) != -1;) {
            total += n;
            if (total > limit) {
                throw new IOException("Dữ liệu vượt giới hạn");
            }
            hash.update(buffer, 0, n);
            out.write(buffer, 0, n);
        }
        return total;
    }
}
