# Phân công và cách ghép code

[Trang chính](../README.md) · [Giao thức](GIAO-THUC.md) · [Kiểm thử](KIEM-THU.md)

Nhóm trưởng theo phiếu đăng ký là Trần Ngô Trung Kiên. Phan Quốc Bảo điều phối phần kỹ thuật và tích hợp. Ba người triển khai cùng chịu trách nhiệm kiểm thử phần mình viết và giải thích được đoạn dữ liệu đi qua phần đó.

## Phan Quốc Bảo · `feat/bao-core-server`

- **Đã có trên nhánh nền** — FileServer, ClientHandler, thư viện GZIP, AES-GCM, SHA-256, TransferUtils, API lưu trữ và nhật ký. Xem [giao thức v1](GIAO-THUC.md).
- **Ghép với Lâm** — Thay DemoStorage và log console bằng StorageManager và ServerLogger sau khi kiểm tra trùng tên và nhiều phiên.
- **Ghép với Duy** — Kiểm tra client thật theo Probe, theo dõi tiến trình và thử trên LAN. Review thay đổi giao thức, demo đa luồng và bảo mật.

## Đỗ Nguyễn Bảo Duy · `feat/duy-client-gui`

- **Làm trước** — Viết `client.FileClient` để kết nối theo IP và cổng, gửi `LIST`, đọc bằng `Protocol.readList`, gửi `QUIT` rồi đóng socket. Chạy `server.FileServer` độc lập và đối chiếu [Probe.java](../src/test/java/client/Probe.java). Dùng TransferUtils với giao thức v1 cho hai chiều truyền.
- **Giao diện** — Viết `ClientGUI` với ô IP/cổng, kết nối, ngắt, bảng tệp, làm mới, chọn tệp, tải lên, tải xuống, thanh tiến trình và thông báo lỗi. Dùng `SwingWorker` cho I/O và cập nhật giao diện trên EDT.
- **Bàn giao** — Người dùng chọn nơi lưu, biết khi nào đang xử lý, nhận được thông báo nếu mất mạng và có thể kết nối lại. Demo thao tác trên máy client.

## Nguyễn Sơn Lâm · `feat/lam-storage-logging`

- **Làm trước** — Viết `server.StorageManager implements Storage` dùng thư mục cấu hình được. Liệt kê tệp đã hoàn thành, bỏ qua tệp tạm và liên kết tượng trưng. Kiểm thử bằng thư mục tạm riêng.
- **Lưu trữ và log** — Giữ chỗ tên khi trùng, chỉ công bố tệp đã kiểm tra. Viết `ServerLogger implements ServerLog` ghi thời gian, luồng, IP, lệnh, kết quả và số byte trước/sau nén. Không ghi khóa hoặc nội dung tệp.
- **Bàn giao** — Hai lượt tải lên cùng tên không ghi đè. Chạy [bộ kiểm thử](KIEM-THU.md), lưu minh chứng đã che dữ liệu cá nhân. Tổng hợp README, báo cáo theo mẫu khoa và slide. Trình bày kết quả kiểm thử.

## Ba mốc tích hợp

| Mốc | Phần cần thống nhất | Điều kiện chuyển bước |
| --- | --- | --- |
| 1. Danh sách thật | Bảo dùng `Protocol.writeList`, Lâm trả `List<FileInfo>`, Duy dùng `Protocol.readList` | Hai client làm mới được bảng, đóng một phiên không ảnh hưởng phiên kia |
| 2. Truyền tệp | Dùng định dạng v1 và API chung trong TransferUtils | Upload rồi download cho kết quả cùng SHA-256, lỗi không để lại tệp hoàn chỉnh giả |
| 3. Demo LAN | Chạy trên hai máy, phân chia phần nói và câu hỏi | Có log, số đo, ảnh minh chứng, báo cáo, slide và phiếu thuyết minh |

## Làm việc với Git

Dùng tài khoản GitHub của chính mình. Trong thư mục clone sạch, kiểm tra tên và email tác giả bằng `git var GIT_AUTHOR_IDENT` và `git var GIT_COMMITTER_IDENT`. Email nên là địa chỉ đã xác minh hoặc địa chỉ noreply của chính tài khoản đó.

### Nếu chưa có nhánh cá nhân

Sau khi clone, chạy `git fetch origin`. Mỗi người chỉ chạy dòng của mình. Tùy chọn `--no-track` tránh để nhánh cá nhân theo dõi nhánh Bảo.

```sh
# Duy
git switch --no-track -c feat/duy-client-gui origin/feat/bao-core-server
# Lâm
git switch --no-track -c feat/lam-storage-logging origin/feat/bao-core-server
```

### Nếu đã có nhánh riêng

Commit hoặc cất thay đổi đang làm trước khi ghép. Chuyển sang đúng nhánh của mình, ví dụ `git switch feat/duy-client-gui` hoặc `git switch feat/lam-storage-logging`. Sau đó chạy:

```sh
git fetch origin
git merge origin/feat/bao-core-server
mvn clean package
```

Nếu chỉ có nhánh cá nhân trên GitHub, dùng `git switch --track origin/<tên-nhánh>` ở bước chuyển nhánh. Khi gặp xung đột, kiểm tra từng file trước khi commit. Không reset hoặc force push để lấy bản nền.

### Gửi thay đổi

Kiểm tra `git branch --show-current`. Không push trực tiếp lên nhánh Bảo. Ví dụ khi Duy đã hoàn thành phần kết nối:

```sh
git add src/main/java/client/FileClient.java
git diff --cached
git commit -m "feat(client): kết nối và đọc danh sách tệp"
git push -u origin feat/duy-client-gui
```

Lâm chỉ thêm các file mình sửa và push lên `feat/lam-storage-logging`. Khi phần nền chưa vào main, dùng `feat/bao-core-server` làm nhánh đích để review riêng phần thay đổi. Chuyển đích PR sang main sau khi phần nền được merge. Ghi rõ cách chạy, kết quả và phần còn thiếu. Bảo review phần tích hợp, Duy hoặc Lâm kiểm tra thay đổi chung.

Mỗi commit nên phản ánh một thay đổi có thể giải thích. Dùng `feat`, `fix`, `test` hoặc `docs` theo nội dung. Lịch sử commit, review và kết quả test là minh chứng cho phần việc thật của từng người.
