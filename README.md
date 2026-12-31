# Hệ thống File Sharing với Tính năng Nén và Mã hóa Dữ liệu truyền tải

**HUTECH · CMP180 · Lập trình mạng máy tính · 23DTHE2 · Nhóm 03**

Nhóm xây dựng ứng dụng chia sẻ tệp trong mạng LAN. Người dùng chọn tệp trên máy mình, tải lên máy chủ và xem danh sách để tải về từ máy khác. Bên gửi nén bằng GZIP rồi mã hóa bằng AES. Bên nhận giải mã, giải nén và lưu lại tệp gốc. Máy chủ cần phục vụ nhiều kết nối TCP cùng lúc.

> **Nhánh `feat/bao-core-server`** chạy được server TCP độc lập với LIST, UPLOAD, DOWNLOAD và QUIT. Có kho thử và log console. Duy làm client Swing, Lâm thay kho thử và logger bằng bản chính.

## Bắt đầu từ đây

| Người triển khai | Phần phụ trách | Việc đầu tiên |
| --- | --- | --- |
| Phan Quốc Bảo | Điều phối kỹ thuật, giao thức, bảo mật, server đa luồng | Hỗ trợ ghép client và kho chính, review các PR |
| Đỗ Nguyễn Bảo Duy | Client TCP và giao diện Swing | Viết `FileClient` đọc danh sách bằng `Protocol.readList` |
| Nguyễn Sơn Lâm | Lưu trữ, nhật ký, kiểm thử và tài liệu | Viết `StorageManager.list()` và thử với thư mục tạm |

Trần Ngô Trung Kiên đứng tên nhóm trưởng trên phiếu đăng ký. Bảng trên ghi phần triển khai của ba thành viên theo kế hoạch nhóm.

- [Phân công, nhánh Git và điều kiện bàn giao](docs/PHAN-CONG.md)
- [Yêu cầu môn học, lịch nộp và tiêu chí chấm](docs/MON-HOC.md)
- [Kiến trúc, giao thức và API tích hợp v1](docs/GIAO-THUC.md)
- [Kịch bản kiểm thử và minh chứng cho buổi báo cáo](docs/KIEM-THU.md)

## Lấy đúng nhánh

Nếu chưa có repo, clone nhánh nền của Bảo và mở thư mục có `pom.xml` trong Apache NetBeans bằng JDK 22.

```sh
git clone -b feat/bao-core-server https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03.git
cd 26-27-1B-T5-CA34-23DTHE2_NHOM03
```

Nếu đã clone, chạy `git fetch origin`. Xem [cách tạo nhánh cá nhân hoặc ghép vào nhánh đang làm](docs/PHAN-CONG.md) trước khi viết code. Nhánh main vẫn giữ bản trước cho tới khi phần nền được merge.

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

## Bật upload và download

Dừng server. Người giữ khóa chạy lệnh đầu **một lần** để tạo tệp nhị phân 32 byte tại `.nhom03-ltm/transfer.key` trong thư mục người dùng Java. Lệnh từ chối ghi đè nếu đã có khóa.

```sh
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar --init-key
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar
```

Cùng máy và cùng tài khoản hệ điều hành thì dùng chung tệp đó. Trên hai máy, chuyển đúng bản khóa qua kênh riêng và đặt vào cùng đường dẫn tương đối trong thư mục người dùng của client. Không tạo hai khóa khác nhau. Không đưa khóa vào Git, kho chia sẻ hay ảnh minh chứng.

Để thử trên LAN tin cậy, thay IP minh họa dưới đây bằng địa chỉ LAN của máy chủ. Thứ tự tham số là địa chỉ bind, cổng, thư mục kho.

```sh
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar 192.168.1.20 5050 server_storage
```

## Kiểm tra và ghép mã

- `mvn test` tự chạy [CoreChecks](src/test/java/server/CoreChecks.java) với server, khóa và kho tạm riêng. Kiểm tra dòng `PASS: TCP`. Không cần tự tạo khóa để chạy test.
- **Duy** xem [Probe](src/test/java/client/Probe.java) và [thứ tự đọc ghi](docs/GIAO-THUC.md). Dùng các hàm trong [common](src/main/java/common) rồi viết FileClient và ClientGUI trong [client](src/main/java/client).
- **Lâm** xem [Storage](src/main/java/server/Storage.java) và [ServerLog](src/main/java/server/ServerLog.java). Viết hai lớp triển khai trong [server](src/main/java/server). Kho thử hiện trả `ERR EXISTS` khi trùng tên.
- Chỉ dùng dữ liệu mẫu. Tên tệp và danh sách vẫn truyền ở dạng rõ, tệp gốc lưu trên máy chủ. Chưa có đăng nhập cá nhân hoặc giao diện Swing.
