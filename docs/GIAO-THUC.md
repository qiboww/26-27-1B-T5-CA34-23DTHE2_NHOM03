# Giao thức TCP v1 và API tích hợp

[Trang chính](../README.md) · [Phân công](PHAN-CONG.md) · [Kiểm thử](KIEM-THU.md)

## Một phiên TCP

Duy có thể đối chiếu với [Probe.java](../src/test/java/client/Probe.java). Bên server xử lý tại [ClientHandler.java](../src/main/java/server/ClientHandler.java). Một socket chỉ chạy một yêu cầu tại một thời điểm. Gọi `flush()` trước khi chờ phản hồi. Dùng `DataInputStream` và `DataOutputStream`. Ký hiệu UTF là một chuỗi `writeUTF/readUTF` của Java (modified UTF-8), số nguyên có thứ tự byte lớn trước. Mỗi mã lỗi, ví dụ `ERR EXISTS`, là **một chuỗi UTF duy nhất**.

| Lệnh | Thứ tự bản tin |
| --- | --- |
| LIST | Client gửi UTF `LIST`. Server trả UTF `OK`, int số tệp, rồi các cặp UTF tên và long số byte gốc. Client gọi `Protocol.readList(in)` ngay, hàm này tự đọc trạng thái. |
| UPLOAD | Client gửi UTF `UPLOAD` và UTF tên. Chờ UTF `OK` lần 1 rồi mới gửi phần tệp. Đọc UTF `OK` lần 2 và UTF tên thực tế server đã lưu. |
| DOWNLOAD | Client gửi UTF `DOWNLOAD` và UTF tên lấy từ LIST. Đọc UTF `OK`, rồi nhận phần tệp. Kết thúc sau khối cuối, không có thêm chuỗi OK. |
| QUIT | Client gửi UTF `QUIT`. Server đóng kết nối. Client nhận EOF và đóng socket. |

**Hai lần OK của UPLOAD rất quan trọng.** Lần đầu cho phép gửi nội dung. Lần sau mới xác nhận tệp đã được công bố. Nếu một bước trả ERR thì không đọc tiếp các trường dành cho OK.

## Duy · ghép FileClient

1. Tạo `Socket` với timeout kết nối, gọi `setSoTimeout(Protocol.READ_TIMEOUT_MS)`. Giữ một cặp stream cho cả phiên. Chạy I/O qua SwingWorker, khóa nút gây yêu cầu trùng và mở lại khi xong.
2. LIST và QUIT không cần khóa. Nạp khóa cho truyền tệp bằng `CryptoUtils.loadKey(Path.of(System.getProperty("user.home"), ".nhom03-ltm", "transfer.key"))`. Khóa phải trùng bản trên server.
3. Tạo trước thư mục tạm riêng, có quyền ghi, cùng ổ với đích. Ví dụ dưới dùng `work` cho thư mục đó, `key` cho SecretKey, `onProgress` cho IntConsumer, `in` và `out` cho hai stream của phiên.

### Gửi

```java
String name = source.getFileName().toString();
try (var t = TransferUtils.prepare(source, work)) {
    out.writeUTF(Protocol.UPLOAD);
    out.writeUTF(name);
    out.flush();
    Protocol.requireOk(in);
    t.send(out, Protocol.UPLOAD, name, key, onProgress);
    out.flush();
    Protocol.requireOk(in);
    String savedName = in.readUTF();
    // Hiển thị savedName và làm mới bảng sau khi hoàn tất.
}
```

### Nhận

```java
out.writeUTF(Protocol.DOWNLOAD);
out.writeUTF(name);
out.flush();
Protocol.requireOk(in);
try (var t = TransferUtils.receive(in, Protocol.DOWNLOAD, name, key, work, onProgress)) {
    Files.move(t.path(), target);
}
```

Chọn đích trước khi gọi DOWNLOAD. `Files.move` mặc định từ chối ghi đè. Hai đối tượng trên tự xóa tệp tạm khi đóng. Đối với SwingWorker có thể truyền `this::setProgress` trong `doInBackground`. Với giao diện dòng lệnh dùng `TransferUtils.NO_PROGRESS`. Phần trăm đo byte GZIP đã xử lý. Báo riêng giai đoạn chuẩn bị, xác thực và lưu. Đạt 100% chưa xác nhận ghi đĩa thành công.

### Lỗi và giới hạn

| Phản hồi | Ý nghĩa và cách xử lý |
| --- | --- |
| ERR INVALID_NAME | Chỉ nhận tên đơn hợp lệ theo `Protocol.validName`. Chặn tên ẩn, đường dẫn và tên dài quá 240 byte UTF-8. |
| ERR KEY_REQUIRED | Server chưa nạp khóa. Khởi tạo khóa một lần và khởi động lại. |
| ERR EXISTS | Tên đã có và kho không cấp được tên mới. StorageManager tự thêm ` (1)`, ` (2)`, kho thử luôn trả lỗi này. |
| ERR NOT_FOUND, ERR UNAVAILABLE | Tệp thiếu hoặc không chuẩn bị được. Làm mới danh sách, kiểm tra dung lượng hoặc quyền đọc. |
| ERR TOO_MANY_FILES | Kho vượt 10.000 mục. |
| ERR BAD_COMMAND, ERR TRANSFER_FAILED | Server đóng phiên. Khi lỗi giữa bản tin, có thể chỉ nhận EOF hoặc lỗi socket. |

`Protocol.requireOk` ném IOException khi không nhận OK. Nếu gặp lỗi xác thực, lỗi I/O giữa chừng hoặc không biết đã đọc hết bản tin chưa, đóng socket và kết nối lại. Server giới hạn 16 phiên đang xử lý, đóng kết nối vượt mức và chờ đọc tối đa 60 giây mỗi lần. Client nhàn rỗi lâu có thể cần kết nối lại.

## Lâm · ghép kho và nhật ký

- Viết `StorageManager implements Storage` theo [Storage.java](../src/main/java/server/Storage.java). `list()` trả `List<FileInfo>` gồm tên và kích thước gốc. `lookup(String)` trả Path đến tệp thường an toàn hoặc ném NoSuchFileException. Không theo liên kết tượng trưng.
- `workspace()` trả thư mục tạm đã tồn tại, không hiện trong LIST. `publish(Path verified, String requestedName)` chuyển tệp đã xác thực vào kho và trả đúng tên đã lưu. Khóa bước chọn tên và công bố, không giữ khóa trong lúc truyền. Kho thử từ chối trùng tên. Bản chính dự kiến tự thêm ` (1)`, ` (2)` trước đuôi và giữ tên hợp lệ.
- Viết `ServerLogger implements ServerLog` theo [ServerLog.java](../src/main/java/server/ServerLog.java). Hàm `record(String peer, String action, String result, TransferUtils.Stats stats)` nhận IP/cổng, hành động, kết quả và số byte. Kiểm tra `stats != null` trước khi đọc `originalSize()` và `gzipSize()`. Logger phải an toàn khi gọi đồng thời, không để lỗi ghi log phá phiên.
- Tại [FileServer.main](../src/main/java/server/FileServer.java), thay `new DemoStorage(root)` và biến `console` bằng hai lớp trên. Giữ constructor `FileServer(InetAddress, int, Storage, ServerLog, SecretKey)`. Tạo test cho kho thật trong PR của Lâm vì CoreChecks đang dùng kho thử.

## Phần tệp trên đường truyền

Cả hai chiều dùng [TransferUtils](../src/main/java/common/TransferUtils.java). Không nén hoặc mã hóa thêm ở FileClient.

| Trường | Kiểu | Quy ước |
| --- | --- | --- |
| Phiên bản | 1 byte | 1 |
| Kích thước gốc | long | 0 đến 1 GiB |
| Kích thước GZIP | long | Dương, tối đa 1 GiB + 2 MiB |
| SHA-256 | 32 byte | Băm dữ liệu gốc, dạng nhị phân |
| ID lượt truyền | 16 byte | Ngẫu nhiên cho mỗi lần gửi |
| Các khối | lặp đến đủ kích thước GZIP | Nonce 12 byte, bản mã bằng số byte khối, tag GCM 16 byte |

Mỗi khối nhận tối đa 8.192 byte GZIP. Kích thước phần tệp là 65 + số byte GZIP + 28 × số khối. Số khối bằng số byte GZIP chia 8.192, làm tròn lên. Tệp gốc rỗng vẫn tạo luồng GZIP. Đọc đủ từng trường bằng `readFully`, không dựa vào kích thước gói TCP.

AES-256-GCM xác thực từng khối với AAD theo thứ tự phiên bản, UTF lệnh, UTF tên, hai long kích thước, SHA-256, ID lượt truyền và int chỉ số khối từ 0. Mỗi khối có nonce mới. Sau khi nhận và xác thực, giải nén có giới hạn và kiểm tra kích thước cùng SHA-256 rồi mới công bố. Bên nhận cần chỗ trống cho cả bản nén và bản khôi phục.

**Phạm vi an toàn** — Dùng LAN thử nghiệm tin cậy. Tên, danh sách, kích thước, hash và lệnh vẫn ở dạng rõ. Khóa chung không xác thực riêng từng người, không ngăn phát lại toàn bộ bản tin. Kho và tệp tạm chứa dữ liệu chưa mã hóa trên đĩa. Không dùng tệp cá nhân hoặc mở cổng ra Internet.
