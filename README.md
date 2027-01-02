# Hệ thống File Sharing với Tính năng Nén và Mã hóa Dữ liệu truyền tải

**Kế hoạch, chưa triển khai** — [Tự dò server qua UDP và phân công Bảo #18, Duy #19](docs/TU-DO-SERVER.md). Hiện tại vẫn nhập IP ZeroTier và cổng TCP bằng tay.

**HUTECH · CMP180 · Lập trình mạng máy tính · 23DTHE2 · Nhóm 03**

**[Hướng dẫn demo 3 máy qua ZeroTier](docs/ZEROTIER.md)** — Bảo chạy server, Duy và Lâm chạy client. Mỗi máy dùng một mạng Internet riêng. Đã kết nối ZeroTier, đang chờ kiểm thử truyền tệp trên cả ba máy.

Nhóm xây dựng ứng dụng chia sẻ tệp trên LAN, gồm cả LAN ảo qua ZeroTier. Người dùng chọn tệp trên máy mình, tải lên máy chủ và xem danh sách để tải về từ máy khác. Bên gửi nén bằng GZIP rồi mã hóa bằng AES. Bên nhận giải mã, giải nén và lưu lại tệp gốc. Máy chủ cần phục vụ nhiều kết nối TCP cùng lúc.

**Trạng thái trên main** — Đã tích hợp server TCP, thư viện truyền tệp, FileClient và giao diện Swing. Kho tệp dùng StorageManager, log vẫn ra console. Xem [các việc còn lại](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/milestone/1).

## Bảng đóng góp

| MSSV | Họ và tên | Công việc đã thực hiện có thể đối chiếu trên GitHub | Pull Request |
| --- | --- | --- | --- |
| 2280600227 | Phan Quốc Bảo | Khởi tạo dự án, giao thức TCP, server đa luồng, GZIP, AES-GCM, SHA-256, kiểm thử, tích hợp và tài liệu quy trình Git | [#3](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/pull/3), [#12](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/pull/12) |
| 2280600436 | Đỗ Nguyễn Bảo Duy | FileClient, ClientGUI Swing, cấu hình chạy và sửa thanh tiến trình khi ngắt | [#1](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/pull/1), [#2](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/pull/2) |
| 2180604341 | Nguyễn Sơn Lâm | Chưa có PR đã tích hợp | — |
| 2180607664 | Trần Ngô Trung Kiên | Nhóm trưởng theo phiếu đăng ký, chưa có PR đã tích hợp | — |

Bảng ghi nhận phần đã tích hợp. Xem [lịch sử main](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/commits/main/) để đối chiếu các commit khởi tạo. Các PR #1 và #2 được tích hợp qua nhánh của Bảo trước khi vào main bằng PR #3.

- [Phân công, nhánh Git và điều kiện bàn giao](docs/PHAN-CONG.md)
- [Yêu cầu môn học, lịch nộp và tiêu chí chấm](docs/MON-HOC.md)
- [Kiến trúc, giao thức và API tích hợp v1](docs/GIAO-THUC.md)
- [Kịch bản kiểm thử và minh chứng cho buổi báo cáo](docs/KIEM-THU.md)

## Bắt đầu từ main

Trước khi làm, đọc [quy trình Git và hướng dẫn riêng từng người](docs/PHAN-CONG.md). Mỗi Issue có một nhánh mới từ main. Nếu máy chưa có repo, chạy một lần:

```sh
git clone https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03.git
cd 26-27-1B-T5-CA34-23DTHE2_NHOM03
```

## Chạy server

Trong NetBeans chọn **Clean and Build → Run Project** với lớp `server.FileServer`. Giao diện Output sẽ hiện địa chỉ máy chủ. Server tiếp tục lắng nghe đến khi nhấn Stop. Với terminal có Maven, kiểm tra `mvn -version` dùng Java 22 rồi chạy:

```sh
mvn clean package
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar
```

Mặc định server dùng `127.0.0.1:5050` và thư mục `server_storage/` tại nơi chạy. Khi chưa có khóa vẫn dùng được LIST và QUIT. Đặt thử một tệp văn bản vào kho rồi chạy [client kiểm tra](src/test/java/client/Probe.java) trong terminal thứ hai tại thư mục dự án.

```sh
# macOS hoặc Linux
java -cp "target/classes:target/test-classes" client.Probe 127.0.0.1 5050
# Windows PowerShell hoặc CMD
java -cp "target/classes;target/test-classes" client.Probe 127.0.0.1 5050
```

Kết quả có `LIST OK`, số tệp, từng mục và `QUIT OK`. Chỉ client kiểm tra thoát. Server sẵn sàng nhận kết nối khác.

## Chạy giao diện Swing

Giữ server đang chạy, chọn Run File cho [ClientGUI.java](src/main/java/client/ClientGUI.java) hoặc chạy `java -cp target/classes client.ClientGUI` ở terminal thứ hai. Kết nối đến IP và cổng server. Để thử tải lên và tải xuống, chuẩn bị khóa theo phần sau.

## Bật upload và download

Dừng server. Người giữ khóa chạy lệnh đầu **một lần** để tạo tệp nhị phân 32 byte tại `.nhom03-ltm/transfer.key` trong thư mục người dùng Java. Lệnh từ chối ghi đè nếu đã có khóa.

```sh
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar --init-key
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar
```

Cùng máy và cùng tài khoản hệ điều hành thì dùng chung tệp đó. Khi dùng nhiều máy, chuyển cùng một khóa từ server cho mỗi client qua kênh riêng và đặt vào cùng đường dẫn tương đối trong thư mục người dùng của client. Không tạo hai khóa khác nhau. Không đưa khóa vào Git, kho chia sẻ hay ảnh minh chứng.

Khi demo, thay IP minh họa dưới đây bằng IPv4 ZeroTier của máy Bảo (không kèm /24). Thứ tự tham số là địa chỉ bind, cổng, thư mục kho.

```sh
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar 192.168.1.20 5050 server_storage
```

## Kiểm tra và ghép mã

- `mvn test` tự chạy [CoreChecks](src/test/java/server/CoreChecks.java) với server, khóa và kho tạm riêng. Kiểm tra dòng `PASS: TCP`. Không cần tự tạo khóa để chạy test.
- **Duy** xem [Probe](src/test/java/client/Probe.java) và [thứ tự đọc ghi](docs/GIAO-THUC.md). Dùng các hàm trong [common](src/main/java/common) khi kiểm thử FileClient và ClientGUI trong [client](src/main/java/client).
- **Lâm** xem [Storage](src/main/java/server/Storage.java) và [ServerLog](src/main/java/server/ServerLog.java). Viết hai lớp triển khai trong [server](src/main/java/server). Kho thử hiện trả `ERR EXISTS` khi trùng tên.
- Chỉ dùng dữ liệu mẫu. Tên tệp và danh sách vẫn truyền ở dạng rõ, tệp gốc lưu trên máy chủ. Chưa có đăng nhập cá nhân.
