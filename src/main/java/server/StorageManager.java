package server;

import common.FileInfo;
import common.Protocol;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Kho tệp chính. Nhiều phiên dùng chung một đối tượng, trùng tên thì tự cấp tên mới. */
public final class StorageManager implements Storage {
    private static final int MAX_NAME_BYTES = 240; // Cùng giới hạn với Protocol.validName.
    private static final int MAX_EXTENSION_BYTES = 32;

    private final Path root;
    private final Path work;

    public StorageManager(Path directory) throws IOException {
        root = Files.createDirectories(directory).toRealPath();
        // Nằm trong kho để cùng ổ đĩa. Tên bắt đầu bằng dấu chấm nên không hợp lệ với client.
        work = root.resolve(".work");
        if (Files.isSymbolicLink(work)) {
            throw new IOException("Thư mục tạm không được là liên kết");
        }
        Files.createDirectories(work);
    }

    @Override public Path workspace() {
        return work;
    }

    @Override public List<FileInfo> list() throws IOException {
        var entries = new ArrayList<FileInfo>();
        try (var paths = Files.newDirectoryStream(root)) {
            for (Path path : paths) {
                String name = path.getFileName().toString();
                if (!Protocol.validName(name) || !isPlainFile(path)) {
                    continue;
                }
                long size;
                try {
                    size = Files.size(path);
                } catch (NoSuchFileException e) {
                    continue; // Tệp vừa bị xóa trong lúc đang duyệt.
                }
                if (size > Protocol.MAX_FILE_SIZE) {
                    continue;
                }
                entries.add(new FileInfo(name, size));
                if (entries.size() > Protocol.MAX_FILES) {
                    break; // Protocol.writeList sẽ trả ERR TOO_MANY_FILES.
                }
            }
        }
        entries.sort(Comparator.comparing(FileInfo::name, String.CASE_INSENSITIVE_ORDER));
        return entries;
    }

    @Override public Path lookup(String name) throws IOException {
        // Kiểm tra tên trước khi ghép đường dẫn để "../" không ra khỏi kho.
        if (!Protocol.validName(name)) {
            throw new NoSuchFileException(name);
        }
        Path path = root.resolve(name);
        if (!isPlainFile(path)) {
            throw new NoSuchFileException(name);
        }
        return path;
    }

    /** Chỉ khóa bước chọn tên và di chuyển. Lúc này dữ liệu đã nhận và kiểm tra xong. */
    @Override public synchronized String publish(Path verified, String requestedName)
            throws IOException {
        if (!Protocol.validName(requestedName)) {
            throw new IOException("Tên không hợp lệ");
        }
        for (int number = 0; number <= Protocol.MAX_FILES; number++) {
            String name = number == 0 ? requestedName : numbered(requestedName, number);
            try {
                // Không dùng REPLACE_EXISTING: trùng tên thì báo lỗi thay vì ghi đè.
                Files.move(verified, root.resolve(name));
                return name;
            } catch (FileAlreadyExistsException e) {
                // Tên đã có, thử số tiếp theo.
            }
        }
        throw new FileAlreadyExistsException(requestedName);
    }

    /** baocao.pdf thành baocao (1).pdf. Cắt bớt phần tên nếu vượt giới hạn byte. */
    private static String numbered(String name, int number) {
        int dot = name.lastIndexOf('.');
        String extension = dot > 0 ? name.substring(dot) : "";
        if (bytes(extension) > MAX_EXTENSION_BYTES) {
            extension = ""; // Quá dài để là đuôi tệp, coi như một phần của tên.
        }
        String stem = name.substring(0, name.length() - extension.length());
        String suffix = " (" + number + ")" + extension;
        while (bytes(stem) + bytes(suffix) > MAX_NAME_BYTES) {
            // Lùi theo ký tự Unicode để không cắt đôi chữ hoặc emoji.
            stem = stem.substring(0, stem.offsetByCodePoints(stem.length(), -1));
        }
        return stem + suffix;
    }

    private static int bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }

    /** Tệp thường, không phải thư mục hay liên kết tượng trưng. */
    private static boolean isPlainFile(Path path) {
        return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
    }
}
