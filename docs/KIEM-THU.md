# Kịch bản kiểm thử

[Trang chính](../README.md) · [Giao thức](GIAO-THUC.md)

Dùng tệp mẫu tự tạo và thư mục riêng. Ghi lại phiên bản commit, JDK, hệ điều hành, số client và kết quả thực tế. Khi demo LAN, chạy server trên một máy và kết nối từ máy khác bằng IP nội bộ.

| Mã | Thao tác | Điều kiện đạt | Trạng thái ban đầu |
| --- | --- | --- | --- |
| T01 | Chạy JAR trên JDK 22 | LIST nhận đúng tên tiếng Việt và tệp 0 byte, QUIT nhận EOF, chương trình thoát | Đạt trên loopback với dữ liệu mẫu |
| T02 | Làm mới khi kho rỗng, thêm tệp thật rồi làm mới lại | Số mục và dung lượng đúng, không hiện tệp đang nhận | Chờ triển khai |
| T03 | Upload rồi tải về TXT, PDF, JPG, ZIP và tệp 0 byte | SHA-256 từng cặp trùng nhau, không yêu cầu ZIP phải nhỏ hơn | Chờ triển khai |
| T04 | Gửi tệp lớn hơn giới hạn heap của JVM trong mức cho phép | Không tràn bộ nhớ, giao diện vẫn phản hồi, tiến trình hoàn tất sau kiểm tra | Chờ triển khai |
| T05 | Hai client cùng gửi tên giống nhau, client thứ ba gọi LIST | Hai bản riêng biệt, không ghi đè, không lộ tệp dở | Chờ triển khai |
| T06 | Ngắt client giữa lúc gửi và kết nối lại | Không có tệp hỏng trong kho, dọn tệp tạm, phiên khác vẫn hoạt động | Chờ triển khai |
| T07 | Dùng sai khóa hoặc sửa một byte dữ liệu mẫu | Xác thực thất bại, không công bố tệp | Chờ triển khai |
| T08 | Yêu cầu tệp thiếu, tên vượt thư mục hoặc kích thước quá giới hạn | Lỗi rõ ràng, không đọc ghi ngoài kho | Chờ triển khai |
| T09 | Thực hiện hai chiều từ hai máy trong LAN | Có ảnh client, log server và kết quả đối chiếu tệp | Chờ triển khai |

### Minh chứng

- Đối chiếu tệp bằng `shasum -a 256 ten-tep` trên macOS, `sha256sum ten-tep` trên Linux hoặc `Get-FileHash .\ten-tep -Algorithm SHA256` trong PowerShell.
- Ghi số byte gốc, sau nén và sau mã hóa thành ba cột riêng. Phần trăm tiết kiệm do nén bằng `100 × (1 − sau_nén / gốc)`. Với tệp rỗng ghi “không áp dụng”.
- Dùng mẫu ghi kết quả `ngày | commit | mã test | người chạy | kết quả | minh chứng hoặc lỗi`. Chỉ chuyển sang đạt sau khi đã chạy. Che dữ liệu cá nhân và khóa trước khi chia sẻ.
