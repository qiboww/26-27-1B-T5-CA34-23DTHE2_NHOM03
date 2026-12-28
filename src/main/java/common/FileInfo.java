package common;

/** Tên hiển thị và số byte của tệp gốc. */
public record FileInfo(String name, long size) {
    public FileInfo {
        if (name == null || name.isBlank() || size < 0) {
            throw new IllegalArgumentException("Tên hoặc kích thước tệp không hợp lệ");
        }
    }
}
