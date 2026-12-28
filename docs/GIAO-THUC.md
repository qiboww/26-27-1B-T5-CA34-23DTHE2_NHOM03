# Kiến trúc và giao thức TCP

[Trang chính](../README.md) · [Phân công](PHAN-CONG.md) · [Kiểm thử](KIEM-THU.md)

## Luồng mục tiêu

```text
Upload     Client → GZIP → AES → TCP → Server → giải mã → giải nén → kho
Download   Kho → Server → GZIP → AES → TCP → Client → giải mã → giải nén → nơi lưu
```

Server lưu tệp gốc sau khi kiểm tra. Mã hóa trong thiết kế này bảo vệ nội dung khi truyền. Tên tệp, kích thước và danh sách vẫn có thể lộ trên mạng. Khóa chung không phân biệt được từng người dùng. Phạm vi demo là LAN thử nghiệm, dùng tệp mẫu.

## Phần đã chạy trong ProtocolDemo

Mở một socket TCP trên loopback, xử lý đúng một lượt `LIST` rồi `QUIT`. Xem [Protocol.java](../src/main/java/common/Protocol.java) và [FileInfo.java](../src/main/java/common/FileInfo.java).

| Bước | Client ghi | Server ghi |
| --- | --- | --- |
| 1 | `writeUTF("LIST")` | `writeUTF("OK")`, `writeInt(count)`, sau đó lặp `count` lần cặp `writeUTF(name)`, `writeLong(size)` |
| 2 | `writeUTF("QUIT")` | Đóng kết nối để client đọc được EOF |

`size` là số byte của tệp gốc, có thể bằng 0. `count` nằm trong khoảng 0 đến 10.000. Khi vượt giới hạn, `writeList` gửi duy nhất chuỗi `ERR TOO_MANY_FILES`. Hai phía dùng `DataInputStream` và `DataOutputStream`. Chuỗi theo modified UTF-8 của Java, số nguyên theo thứ tự byte lớn trước. Gọi `flush()` khi gửi xong một yêu cầu hoặc phản hồi.

## Phần đề xuất cho lần tích hợp đầu

- `FileServer` lắng nghe cổng cấu hình được, mặc định 5050. Một tác vụ xử lý tuần tự các lệnh trên một kết nối. Dùng giới hạn số luồng, hàng đợi hữu hạn và thời gian chờ đọc.
- `StorageManager.list()` trả `List<FileInfo>` là bản chụp các tệp đã hoàn tất. `ClientHandler` ghi bằng `Protocol.writeList(out, files)`.
- `FileClient` cung cấp `connect(host, port)`, `list()`, `close()`. Không chạy hai yêu cầu cùng lúc trên một socket. Làm mới bảng sau khi tải lên thành công.

## Bản nháp UPLOAD và DOWNLOAD · cần thống nhất trước khi code

Mã hiện tại chỉ khai báo tên lệnh. Phiếu đăng ký đã chọn AES, chưa quy định mode. Đề xuất dùng AES-GCM với từng khối có xác thực để bộ nhớ không tăng theo kích thước tệp. Bản nháp này thay đổi phần IV 16 byte của phương án CBC ban đầu. Hai phía phải cùng dùng một phiên bản.

| Lệnh | Client → Server | Server → Client |
| --- | --- | --- |
| UPLOAD | `UTF UPLOAD`, `UTF name`, phần tệp | `UTF OK` và `UTF tên đã lưu` hoặc `UTF ERR <mã>` |
| DOWNLOAD | `UTF DOWNLOAD`, `UTF name` | `UTF OK` và phần tệp hoặc `UTF ERR NOT_FOUND` |

**Đề xuất phần tệp** gồm kích thước gốc (long), kích thước sau nén (long), SHA-256 gốc (32 byte), rồi các khối GZIP đã mã hóa. Mỗi khối chứa nonce mới 12 byte, bản mã và thẻ GCM 16 byte. Chia luồng đã nén thành khối 8.192 byte, khối cuối có thể ngắn hơn. Số khối bằng kích thước sau nén chia 8.192 và làm tròn lên. Tổng số byte của các khối bằng kích thước sau nén cộng 28 lần số khối.

1. Cấp khóa AES-256 ngẫu nhiên cho đợt demo, chia sẻ qua kênh riêng và giữ ngoài Git. Dùng `SecureRandom` sinh nonce mới cho từng khối, không tái sử dụng nonce với cùng khóa. Thống nhất cách mã hóa dữ liệu xác thực bổ sung (AAD) gồm lệnh, tên, kích thước, hàm băm và chỉ số khối trước khi ghép hai đầu.
2. Đọc tệp theo buffer, cập nhật SHA-256 và nén GZIP vào tệp tạm riêng để biết kích thước. Đọc từng khối đã nén, mã hóa và gửi. Hiển thị riêng giai đoạn chuẩn bị và phần trăm đã truyền.
3. Kiểm tra giới hạn kích thước và dung lượng trống. Đọc đủ byte bằng `readFully` cho từng trường cố định và khối, không dựa vào ranh giới gói TCP. Xác thực từng khối trước khi dùng. Giới hạn số byte giải nén theo kích thước gốc và mức tối đa của ứng dụng.
4. Ghi ra tệp tạm trong vùng riêng cùng hệ thống tệp với đích. So sánh kích thước và SHA-256 trước khi đổi tên. Không hiển thị tệp đang nhận trong danh sách. Xóa tệp tạm cả hai phía khi kết thúc hoặc khi có lỗi.
5. Chỉ chấp nhận tên đơn, loại đường dẫn tuyệt đối, dấu phân cách, `.`, `..` và liên kết tượng trưng. Khi công bố tệp, khóa thao tác chọn tên và di chuyển, không ghi đè. Nếu tên đã có, dùng `ten (1).ext`, `ten (2).ext` và trả tên thực tế.
6. Khi mất kết nối, sai thẻ xác thực, sai độ dài hoặc không còn biết ranh giới bản tin, hủy phiên và yêu cầu kết nối lại. Không cố đọc lệnh kế tiếp giữa dữ liệu dở dang.

Trước khi ghép truyền tệp, Bảo và Duy cần chốt định dạng trên bằng một ví dụ byte dùng chung. Lâm cùng Bảo chốt giới hạn kích thước, thư mục tạm, timeout và cách dọn tệp sau khi tiến trình bị dừng.
