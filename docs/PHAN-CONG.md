# Phân công và cách ghép code

[Trang chính](../README.md) · [Giao thức](GIAO-THUC.md) · [Kiểm thử](KIEM-THU.md)

Nhóm trưởng theo phiếu đăng ký là Trần Ngô Trung Kiên. Phan Quốc Bảo điều phối phần kỹ thuật và tích hợp. Ba người triển khai cùng chịu trách nhiệm kiểm thử phần mình viết và giải thích được đoạn dữ liệu đi qua phần đó.

## Phan Quốc Bảo · `feat/bao-core-server`

- **Làm trước** — Viết `server.FileServer` mở `ServerSocket`, giới hạn số phiên đồng thời. Mỗi `ClientHandler` đọc nhiều lệnh đến khi gặp `QUIT`, hết thời gian chờ hoặc ngắt kết nối. Dùng danh sách mẫu khi chờ kho tệp.
- **Ghép với Lâm** — Lấy danh sách qua `StorageManager.list()`, chuyển sự kiện cho `ServerLogger`. Sau đó tích hợp nhận và gửi tệp qua vị trí tạm do kho cấp.
- **Ghép với Duy** — Chốt định dạng truyền, thống nhất API trong `common` cho GZIP, AES và SHA-256 trước khi viết hai đầu. Cùng kiểm tra tệp rỗng, tệp lớn và sai khóa.
- **Bàn giao** — Hai client có thể gửi nhiều lệnh độc lập. Một client ngắt giữa chừng không làm dừng server. Review các PR tích hợp, trình bày giao thức, đa luồng và bảo mật.

## Đỗ Nguyễn Bảo Duy · `feat/duy-client-gui`

- **Làm trước** — Viết `client.FileClient` để kết nối theo IP và cổng, gửi `LIST`, đọc bằng `Protocol.readList`, gửi `QUIT` rồi đóng socket. Tham khảo phía client trong `common.ProtocolDemo`. Ví dụ tự chạy và tự đóng nên cần server riêng khi thử client độc lập.
- **Giao diện** — Viết `ClientGUI` với ô IP/cổng, kết nối, ngắt, bảng tệp, làm mới, chọn tệp, tải lên, tải xuống, thanh tiến trình và thông báo lỗi. Dùng `SwingWorker` cho I/O và cập nhật giao diện trên EDT.
- **Bàn giao** — Người dùng chọn nơi lưu, biết khi nào đang xử lý, nhận được thông báo nếu mất mạng và có thể kết nối lại. Demo thao tác trên máy client.

## Nguyễn Sơn Lâm · `feat/lam-storage-logging`

- **Làm trước** — Viết `server.StorageManager` dùng thư mục cấu hình được. Liệt kê tệp đã hoàn thành, bỏ qua tệp tạm và liên kết tượng trưng. Kiểm thử bằng thư mục tạm riêng.
- **Lưu trữ và log** — Giữ chỗ tên khi trùng, chỉ công bố tệp đã kiểm tra. Viết `ServerLogger` ghi thời gian, luồng, IP, lệnh, kết quả và số byte trước/sau nén. Không ghi khóa hoặc nội dung tệp.
- **Bàn giao** — Hai lượt tải lên cùng tên không ghi đè. Chạy [bộ kiểm thử](KIEM-THU.md), lưu minh chứng đã che dữ liệu cá nhân. Tổng hợp README, báo cáo theo mẫu khoa và slide. Trình bày kết quả kiểm thử.

## Ba mốc tích hợp

| Mốc | Phần cần thống nhất | Điều kiện chuyển bước |
| --- | --- | --- |
| 1. Danh sách thật | Bảo dùng `Protocol.writeList`, Lâm trả `List<FileInfo>`, Duy dùng `Protocol.readList` | Hai client làm mới được bảng, đóng một phiên không ảnh hưởng phiên kia |
| 2. Truyền tệp | Chốt bản tin và API trong PR chung trước khi viết riêng | Upload rồi download cho kết quả cùng SHA-256, lỗi không để lại tệp hoàn chỉnh giả |
| 3. Demo LAN | Chạy trên hai máy, phân chia phần nói và câu hỏi | Có log, số đo, ảnh minh chứng, báo cáo, slide và phiếu thuyết minh |

## Làm việc với Git

Dùng tài khoản GitHub của chính mình. Trong thư mục clone sạch, kiểm tra tên và email tác giả bằng `git var GIT_AUTHOR_IDENT` và `git var GIT_COMMITTER_IDENT`. Email nên là địa chỉ đã xác minh hoặc địa chỉ noreply của chính tài khoản đó.

Ví dụ cho Duy khi tạo nhánh lần đầu. Bảo và Lâm thay tên nhánh theo tiêu đề phần mình.

```sh
git switch main
git pull --ff-only origin main
git switch -c feat/duy-client-gui
# Sau khi đã viết và chạy thử FileClient
git add src/main/java/client/FileClient.java
git diff --cached
git commit -m "feat(client): kết nối và đọc danh sách tệp"
git push -u origin feat/duy-client-gui
```

Nếu nhánh đã tồn tại, dùng `git switch <tên-nhánh>` để quay lại. Tạo pull request vào `main`, ghi rõ thay đổi, cách chạy, kết quả và phần còn thiếu. Bảo review phần tích hợp, Duy hoặc Lâm kiểm tra thay đổi của Bảo ở giao thức chung. Chỉ merge sau khi build và kiểm tra lại phần liên quan.

Mỗi commit nên phản ánh một thay đổi có thể giải thích. Dùng `feat`, `fix`, `test` hoặc `docs` theo nội dung. Lịch sử commit, review và kết quả test là minh chứng cho phần việc thật của từng người.
