package common;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Quy ước dùng chung để hai phía đọc và ghi đúng thứ tự trên luồng TCP. */
public final class Protocol {
    public static final int DEFAULT_PORT = 5050;
    public static final int BUFFER_SIZE = 8192;
    public static final int MAX_FILES = 10_000;
    public static final String LIST = "LIST";
    public static final String UPLOAD = "UPLOAD";
    public static final String DOWNLOAD = "DOWNLOAD";
    public static final String QUIT = "QUIT";
    public static final String OK = "OK";
    public static final String ERR = "ERR";

    private Protocol() {}

    public static void writeList(DataOutput out, List<FileInfo> files) throws IOException {
        if (files.size() > MAX_FILES) {
            out.writeUTF(ERR + " TOO_MANY_FILES");
            return;
        }
        out.writeUTF(OK);
        out.writeInt(files.size());
        for (FileInfo file : files) {
            out.writeUTF(file.name());
            out.writeLong(file.size());
        }
    }

    public static List<FileInfo> readList(DataInput in) throws IOException {
        String status = in.readUTF();
        if (!OK.equals(status)) {
            throw new IOException("LIST: " + status);
        }
        int count = in.readInt();
        if (count < 0 || count > MAX_FILES) {
            throw new IOException("Số tệp không hợp lệ: " + count);
        }
        List<FileInfo> files = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String name = in.readUTF();
            long size = in.readLong();
            if (name.isBlank() || size < 0) {
                throw new IOException("Dữ liệu LIST không hợp lệ");
            }
            files.add(new FileInfo(name, size));
        }
        return List.copyOf(files);
    }
}
