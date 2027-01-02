# Phân công và cách ghép code

**Kế hoạch, chưa triển khai** — [Tự dò server qua UDP và phân công Bảo #18, Duy #19](TU-DO-SERVER.md). Hiện tại vẫn nhập IP ZeroTier và cổng TCP bằng tay.

[Trang chính](../README.md) · [Giao thức](GIAO-THUC.md) · [Kiểm thử](KIEM-THU.md)

Nhóm trưởng theo phiếu đăng ký là Trần Ngô Trung Kiên. Phan Quốc Bảo điều phối phần kỹ thuật và tích hợp. Ba người triển khai cùng chịu trách nhiệm kiểm thử phần mình viết và giải thích được đoạn dữ liệu đi qua phần đó.

## Phan Quốc Bảo

- **Đã có trên nhánh nền** — FileServer, ClientHandler, thư viện GZIP, AES-GCM, SHA-256, TransferUtils, API lưu trữ và nhật ký. Xem [giao thức v1](GIAO-THUC.md).
- **Ghép với Lâm** — Thay DemoStorage và log console bằng StorageManager và ServerLogger sau khi kiểm tra trùng tên và nhiều phiên.
- **Ghép với Duy** — Kiểm tra client thật theo Probe, theo dõi tiến trình và thử qua ZeroTier. Review thay đổi giao thức, demo đa luồng và bảo mật.

## Đỗ Nguyễn Bảo Duy

- **Đã tích hợp** — Có `client.FileClient` để kết nối theo IP và cổng, gửi `LIST`, đọc bằng `Protocol.readList`, gửi `QUIT` rồi đóng socket. Chạy `server.FileServer` độc lập và đối chiếu [Probe.java](../src/test/java/client/Probe.java). Dùng TransferUtils với giao thức v1 cho hai chiều truyền.
- **Giao diện đã có** — Kiểm thử `ClientGUI` với ô IP/cổng, kết nối, ngắt, bảng tệp, làm mới, chọn tệp, tải lên, tải xuống, thanh tiến trình và thông báo lỗi. Dùng `SwingWorker` cho I/O và cập nhật giao diện trên EDT.
- **Bàn giao** — Người dùng chọn nơi lưu, biết khi nào đang xử lý, nhận được thông báo nếu mất mạng và có thể kết nối lại. Demo thao tác trên máy client.

## Nguyễn Sơn Lâm

- **Làm trước** — Viết `server.StorageManager implements Storage` dùng thư mục cấu hình được. Liệt kê tệp đã hoàn thành, bỏ qua tệp tạm và liên kết tượng trưng. Kiểm thử bằng thư mục tạm riêng.
- **Lưu trữ và log** — Giữ chỗ tên khi trùng, chỉ công bố tệp đã kiểm tra. Viết `ServerLogger implements ServerLog` ghi thời gian, luồng, IP, lệnh, kết quả và số byte trước/sau nén. Không ghi khóa hoặc nội dung tệp.
- **Bàn giao** — Hai lượt tải lên cùng tên không ghi đè. Chạy [bộ kiểm thử](KIEM-THU.md), lưu minh chứng đã che dữ liệu cá nhân. Cung cấp log và số liệu cho Bảo viết báo cáo. Trình bày kết quả kiểm thử.

## Báo cáo Word, slide và demo

- **Bảo** viết báo cáo Word theo mẫu khoa và tổng hợp phiếu thuyết minh. Duy gửi ảnh giao diện, Lâm gửi log và số đo LAN.
- **Cả nhóm** cùng làm slide và trình bày. Bảo phụ trách server, giao thức, nén và mã hóa. Duy trình diễn kết nối, tải lên và tải xuống. Lâm trình bày kho tệp, nhật ký và kết quả kiểm thử.
- Lâm điều phối Issue #11 và ghép nội dung. Cả ba chạy thử trên ba máy khác mạng qua ZeroTier, thống nhất thứ tự trình bày và chuẩn bị phương án dự phòng.

## Ba mốc tích hợp

| Mốc | Phần cần thống nhất | Điều kiện chuyển bước |
| --- | --- | --- |
| 1. Danh sách thật | Bảo dùng `Protocol.writeList`, Lâm trả `List<FileInfo>`, Duy dùng `Protocol.readList` | Hai client làm mới được bảng, đóng một phiên không ảnh hưởng phiên kia |
| 2. Truyền tệp | Dùng định dạng v1 và API chung trong TransferUtils | Upload rồi download cho kết quả cùng SHA-256, lỗi không để lại tệp hoàn chỉnh giả |
| 3. Demo ZeroTier | Chạy trên ba máy khác mạng qua ZeroTier, phân chia phần nói và câu hỏi | Có log, số đo, ảnh minh chứng, báo cáo, slide và phiếu thuyết minh |

## Quy trình Git theo tài liệu học phần

### 1. Xác minh danh tính trên máy cá nhân

Mỗi người tự đăng nhập GitHub trên máy mình. Chọn đúng tên bên dưới. Thay EMAIL_SINH_VIEN bằng địa chỉ khớp danh sách lớp đã xác minh trong GitHub Settings → Emails. Email commit trên repo công khai có thể xem được. Nếu trường yêu cầu ẩn email, hỏi giảng viên về noreply trước khi dùng.

| Người | user.name |
| --- | --- |
| Bảo | 2280600227_PhanQuocBao |
| Duy | 2280600436_DoNguyenBaoDuy |
| Lâm | 2180604341_NguyenSonLam |
| Kiên | 2180607664_TranNgoTrungKien |

Mẫu của giảng viên dùng `--global` và ảnh hưởng mọi repo trên máy. Nếu dùng định danh riêng cho môn học, đặt `--local` trong repo này. Cấu hình local luôn ưu tiên hơn global. Ví dụ cho Duy, thay cả tên và email cho đúng người trước khi chạy:

```sh
git config --local user.name "2280600436_DoNguyenBaoDuy"
git config --local user.email "EMAIL_SINH_VIEN"
git var GIT_AUTHOR_IDENT
git var GIT_COMMITTER_IDENT
```

### 2. Chọn đúng Issue trước khi viết code

Xem [milestone](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/milestone/1). Nếu đã có Issue thì dùng luôn. Khi phát sinh việc mới, vào Issues → New issue, mô tả đầu ra và cách test, chỉ gán một người, chọn nhãn và milestone rồi mới bắt đầu. Không nhận phần đóng góp của người khác.

| Issue | Người | Đầu việc | Nhánh tương ứng |
| --- | --- | --- | --- |
| [#4](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/4) | Bảo | Chuẩn hóa quy trình Git và bảng đóng góp | `feature/2280600227-issue-4-quy-trinh-git` |
| [#5](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/5) | Lâm | Hoàn thiện StorageManager và xử lý trùng tên | `feature/2180604341-issue-5-storage` |
| [#6](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/6) | Lâm | Triển khai ServerLogger | `feature/2180604341-issue-6-server-log` |
| [#7](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/7) | Duy | Kiểm thử Swing khi mất mạng và kết nối lại | `feature/2280600436-issue-7-client-reconnect` |
| [#8](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/8) | Bảo | Kiểm thử tích hợp client và kho chính | `feature/2280600227-issue-8-integration` |
| [#9](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/9) | Lâm | [Kiểm thử ba máy khác mạng qua ZeroTier](ZEROTIER.md) | `feature/2180604341-issue-9-lan` |
| [#10](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/10) | Bảo | Hoàn thiện báo cáo Word và phiếu thuyết minh | `feature/2280600227-issue-10-bao-cao` |
| [#11](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/11) | Lâm điều phối | Cả nhóm cùng làm slide và demo | `feature/2180604341-issue-11-slide` |

### 3. Tạo nhánh từ main

Đảm bảo `git status` sạch. Nếu có thay đổi dở, sao lưu riêng trước khi đổi nhánh. Ví dụ dưới dành cho Lâm làm #5. Thay tên nhánh bằng dòng tương ứng ở bảng. Mỗi Issue mới bắt đầu lại từ main đã đồng bộ.

```sh
git status
git switch main
git pull --ff-only origin main
git switch -c feature/2180604341-issue-5-storage
```

Nếu đã tạo nhánh, dùng `git switch <tên-nhánh>` để quay lại. Nếu đã có công việc trước khi áp dụng quy trình, ghi rõ phần đã làm và phần tiếp tục, giữ nguyên lịch sử cũ.

### 4. Kiểm thử và commit từng thay đổi

Trong NetBeans dùng Clean and Build với JDK 22, hoặc chạy `mvn clean package`. Kiểm tra PASS: TCP và BUILD SUCCESS. Chạy thử phần mình làm, chụp màn hình kết quả, che dữ liệu riêng. Thêm riêng từng file liên quan và kiểm tra diff.

```sh
git add src/main/java/server/StorageManager.java
git diff --cached --check
git diff --cached
git commit -m "feat: quản lý tệp và xử lý trùng tên"
git push -u origin HEAD
```

Dùng đúng tiền tố `feat:`, `fix:`, `refactor:` hoặc `docs:`. Không đẩy tệp build, khóa, cấu hình riêng, JAR hay ZIP. Không gom toàn bộ công việc sát ngày nộp.

### 5. Mở PR và review chéo

1. Trên GitHub chọn Compare & pull request. Kiểm tra base là main, compare là nhánh của Issue. Điền mẫu, ví dụ `Closes #5`, phần đã làm, ảnh hưởng, cách chạy, kết quả và ảnh chụp thật.
2. Sau khi có số PR, cập nhật bảng đóng góp trong README trên chính nhánh đó rồi push trước khi xin duyệt. Không ghi việc dự kiến thành kết quả.
3. Người khác mở Files changed, đọc diff, chạy thử, chọn Review changes, ghi nhận xét và chọn Approve → Submit review khi đạt. Nếu cần sửa, chọn Request changes. Tác giả không tự duyệt.
4. Ví dụ Bảo review cho Lâm và Duy, Duy hoặc Lâm review cho Bảo. Commit mới làm mất hiệu lực duyệt cũ khi thay đổi diff. Nhờ kiểm tra lại trước khi merge.
5. Khi đạt yêu cầu, merge PR vào main, kiểm tra Issue đã tự đóng và đồng bộ lại main. Mỗi người chuẩn bị giải thích phần mình viết khi vấn đáp.
