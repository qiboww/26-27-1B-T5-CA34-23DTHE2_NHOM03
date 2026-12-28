# Hệ thống File Sharing với Tính năng Nén và Mã hóa Dữ liệu truyền tải

**HUTECH · CMP180 · Lập trình mạng máy tính · 23DTHE2 · Nhóm 03**

Nhóm xây dựng ứng dụng chia sẻ tệp trong mạng LAN. Người dùng chọn tệp trên máy mình, tải lên máy chủ và xem danh sách để tải về từ máy khác. Bên gửi nén bằng GZIP rồi mã hóa bằng AES. Bên nhận giải mã, giải nén và lưu lại tệp gốc. Máy chủ cần phục vụ nhiều kết nối TCP cùng lúc.

> **Bản khởi tạo ngày 28/12/2026** — Chạy được ví dụ TCP trên cùng một máy với `LIST` và `QUIT`. Hai mục hiển thị là dữ liệu mẫu. Chưa có giao diện, kho tệp, truyền tệp thật, nén hay mã hóa.

## Bắt đầu từ đây

| Người triển khai | Phần phụ trách | Việc đầu tiên |
| --- | --- | --- |
| Phan Quốc Bảo | Điều phối kỹ thuật, giao thức, bảo mật, server đa luồng | Tách server khỏi ví dụ, xử lý nhiều phiên `LIST` và `QUIT` |
| Đỗ Nguyễn Bảo Duy | Client TCP và giao diện Swing | Viết `FileClient` đọc danh sách bằng `Protocol.readList` |
| Nguyễn Sơn Lâm | Lưu trữ, nhật ký, kiểm thử và tài liệu | Viết `StorageManager.list()` và thử với thư mục tạm |

Trần Ngô Trung Kiên đứng tên nhóm trưởng trên phiếu đăng ký. Bảng trên ghi phần triển khai của ba thành viên theo kế hoạch nhóm.

- [Phân công, nhánh Git và điều kiện bàn giao](docs/PHAN-CONG.md)
- [Yêu cầu môn học, lịch nộp và tiêu chí chấm](docs/MON-HOC.md)
- [Kiến trúc, giao thức và các quyết định cần chốt](docs/GIAO-THUC.md)
- [Kịch bản kiểm thử và minh chứng cho buổi báo cáo](docs/KIEM-THU.md)

## Chạy thử trong NetBeans

1. Cài **JDK 22** và Apache NetBeans hỗ trợ JDK 22. Kiểm tra `java -version` và `javac -version`.
2. Clone repo bằng lệnh bên dưới hoặc dùng **Team → Git → Clone** trong NetBeans.
3. Chọn **File → Open Project** và mở thư mục chứa `pom.xml`. Chọn JDK 22 cho project. Lần build đầu Maven có thể cần mạng để tải plugin.
4. Chọn **Clean and Build**, sau đó **Run Project**. Nếu IDE hỏi lớp khởi chạy, chọn `common.ProtocolDemo`. Chỉ cần chạy một lần vì ví dụ tự mở cả hai đầu kết nối.

```sh
git clone https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03.git
cd 26-27-1B-T5-CA34-23DTHE2_NHOM03
```

Nếu đã có Maven trong terminal, kiểm tra `mvn -version` đang dùng JDK 22 rồi chạy tại thư mục gốc.

```sh
mvn clean package
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar
```

Kết quả mong đợi trong cửa sổ Output

```text
LIST OK | 2 tệp mẫu
Báo cáo.pdf (2048 B)
empty.txt (0 B)
QUIT OK | Đã đóng kết nối TCP
```

Ví dụ dùng cổng trống do hệ điều hành cấp trên địa chỉ loopback. Chương trình tự thoát sau khi kiểm tra phản hồi. Không cần mở firewall hoặc tạo khóa để chạy bước này.

## Cấu trúc mã nguồn

| Thư mục | Nội dung |
| --- | --- |
| [common](src/main/java/common) | `Protocol`, `FileInfo`, ví dụ `ProtocolDemo`. Các tiện ích nén, mã hóa và băm sẽ đặt ở đây. |
| [client](src/main/java/client) | Khung package cho kết nối TCP và Swing |
| [server](src/main/java/server) | Khung package cho server, lưu trữ và nhật ký |
| [docs](docs) | Tài liệu dùng chung, cập nhật cùng pull request khi thay đổi thiết kế |

**Mốc tích hợp đầu tiên** là hai client cùng xem được danh sách tệp thật trên server. Sau đó nhóm ghép truyền tệp hai chiều và kiểm tra trên LAN. Repo công khai, chỉ dùng dữ liệu mẫu và giữ khóa bí mật ngoài Git.
