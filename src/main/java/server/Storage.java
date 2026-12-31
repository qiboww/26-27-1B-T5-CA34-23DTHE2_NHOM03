package server;

import common.FileInfo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Hợp đồng cho StorageManager. Các phương thức có thể được gọi từ nhiều phiên. */
public interface Storage {
    List<FileInfo> list() throws IOException;

    /** Trả tệp thường trong kho hoặc ném NoSuchFileException. */
    Path lookup(String name) throws IOException;

    /** Thư mục tạm riêng, cùng hệ thống tệp với kho, không xuất hiện trong LIST. */
    Path workspace();

    /** Di chuyển tệp đã kiểm tra, không ghi đè, trả tên thực tế cho client. */
    String publish(Path verified, String requestedName) throws IOException;
}
