# Kịch bản kiểm thử

[Trang chính](../README.md) · [Giao thức](GIAO-THUC.md)

Dùng tệp mẫu tự tạo và thư mục riêng. Ghi lại phiên bản commit, JDK, hệ điều hành, số client và kết quả thực tế. Khi demo, làm theo [hướng dẫn ZeroTier](ZEROTIER.md) trên ba máy dùng ba mạng Internet riêng.

| Mã | Thao tác | Điều kiện đạt | Kết quả trên nhánh Bảo |
| --- | --- | --- | --- |
| T01 | Chạy common.ProtocolDemo trên JDK 22 | LIST nhận đúng tên tiếng Việt và tệp 0 byte, QUIT nhận EOF, chương trình thoát | Đạt trên loopback với dữ liệu mẫu |
| T02 | Làm mới khi kho rỗng, thêm tệp thật rồi làm mới lại | Số mục và dung lượng đúng, không hiện tệp đang nhận | Đạt với Probe và DemoStorage |
| T03 | Upload rồi tải về TXT, PDF, JPG, ZIP và tệp 0 byte | SHA-256 từng cặp trùng nhau, không yêu cầu ZIP phải nhỏ hơn | Đạt tệp rỗng và nhị phân nhiều khối, còn các định dạng thực tế |
| T04 | Gửi tệp lớn hơn giới hạn heap của JVM trong mức cho phép | Không tràn bộ nhớ, giao diện vẫn phản hồi, tiến trình hoàn tất sau kiểm tra | Đạt 64 MiB với heap 32 MiB trên loopback, chờ GUI |
| T05 | Hai client cùng gửi tên giống nhau, client thứ ba gọi LIST | Hai bản riêng biệt, không ghi đè, không lộ tệp dở | Kho thử trả ERR EXISTS, chờ kho chính và test đồng thời cùng tên |
| T06 | Ngắt client giữa lúc gửi và kết nối lại | Không có tệp hỏng trong kho, dọn tệp tạm, phiên khác vẫn hoạt động | Đạt dọn tệp và duy trì phiên còn lại, chờ thử kết nối lại bằng GUI |
| T07 | Dùng sai khóa hoặc sửa một byte dữ liệu mẫu | Xác thực thất bại, không công bố tệp | Đạt sai khóa, sai tên trong AAD và sửa tag ở tầng TransferUtils |
| T08 | Yêu cầu tệp thiếu, tên vượt thư mục hoặc kích thước quá giới hạn | Lỗi rõ ràng, không đọc ghi ngoài kho | Đạt tên không hợp lệ và thiếu tệp, chờ test vượt hạn mức |
| T09 | Duy gửi, Lâm tải về qua server Bảo rồi đổi vai trò trên ZeroTier | Có ảnh client, log server và kết quả đối chiếu tệp | Chờ kiểm thử ba máy |

### Chạy lại kiểm thử

`mvn clean package` chạy CoreChecks trong pha test bằng maven-antrun-plugin. Kiểm tra dòng `PASS: TCP` và `BUILD SUCCESS`. Bài thử tự tạo khóa, tệp và hai phiên TCP độc lập, mở phiên thứ ba để ngắt giữa lúc upload, sau đó dọn thư mục tạm. Không dùng kho cá nhân. Lệnh dưới đây chạy lại với 8.192 khối × 8.192 byte dữ liệu ngẫu nhiên. Cần khoảng 300 MiB đĩa trống.

```sh
java -Xmx32m -cp "target/classes:target/test-classes" server.CoreChecks 8192
```

Trên Windows thay dấu hai chấm trong classpath bằng dấu chấm phẩy. Để thử thủ công server và Probe ở hai tiến trình riêng, xem [README](../README.md). Client thử trong terminal chỉ gọi LIST và QUIT. CoreChecks gọi thêm upload và download.

### Minh chứng

- Đối chiếu tệp bằng `shasum -a 256 ten-tep` trên macOS, `sha256sum ten-tep` trên Linux hoặc `Get-FileHash .\ten-tep -Algorithm SHA256` trong PowerShell.
- Ghi số byte gốc, sau nén và sau mã hóa thành ba cột riêng. Phần trăm tiết kiệm do nén bằng `100 × (1 − sau_nén / gốc)`. Với tệp rỗng ghi “không áp dụng”.
- Dùng mẫu ghi kết quả `ngày | commit | mã test | người chạy | kết quả | minh chứng hoặc lỗi`. Chỉ chuyển sang đạt sau khi đã chạy. Che dữ liệu cá nhân và khóa trước khi chia sẻ.
