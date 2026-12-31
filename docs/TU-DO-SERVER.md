# Tự dò server trên ZeroTier · Kế hoạch 01/01/2027

**Chưa triển khai.** Bản hiện tại vẫn nhập IPv4 ZeroTier của Bảo và cổng TCP bằng tay. Mục tiêu là tìm đúng dịch vụ của nhóm mà không cần gõ lại IP khi mở Client. Tự dò là bước thuận tiện trước khi kết nối. GZIP, AES-GCM, SHA-256 và bốn lệnh TCP v1 giữ nguyên.

## Ai làm gì?

| Người | Phần việc và nhánh từ main | Bàn giao |
| --- | --- | --- |
| Bảo · [#18](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/18) | `feature/2280600227-issue-18-discovery-server` | Giao thức chung, xác thực, dịch vụ UDP và quản lý vòng đời cùng FileServer |
| Duy · [#19](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/19) | `feature/2280600436-issue-19-discovery-client` | Dò bất đồng bộ, hiển thị kết quả, lựa chọn và ghi nhớ server, kết nối qua FileClient |

### Bảo làm trước

1. Trong `common/DiscoveryProtocol`, thống nhất cấu trúc yêu cầu, phản hồi, kiểm tra phiên bản, mã lượt dò và xác thực. Bàn giao cho Duy API tạo yêu cầu và đọc phản hồi đã kiểm tra, kèm mẫu dữ liệu thử. Bảo quản lý phần chung để tránh hai bản định dạng.
2. Trong `server/DiscoveryServer`, chỉ phục vụ trên mạng ZeroTier của nhóm được chọn. Đợi FileServer mở TCP thành công rồi mới trả lời. Lấy cổng thực tế từ server, mặc định TCP 5050. UDP 5051 là cổng đề xuất riêng cho tự dò.
3. Khi dừng hoặc đổi mạng, giải phóng socket UDP và tác vụ nền. Nếu UDP không khả dụng, báo rõ và giữ TCP hoạt động. Hỗ trợ chạy bằng dòng lệnh trước, ServerGUI là đầu việc riêng.
4. Chạy thử hai client, dừng và mở lại server, đổi cổng TCP và thử khi thiếu khóa. Ghi lại kết quả thực tế trong PR vào main với Closes #18.

### Duy làm song song

1. Trong `ClientGUI`, làm nút Tìm server, lựa chọn mạng, danh sách tên/IP/cổng, trạng thái đang tìm và nút hủy. Dùng dữ liệu mẫu trước khi API chung sẵn sàng. Giữ ô IP và cổng hiện có.
2. Trong `client/DiscoveryClient`, dùng tác vụ nền, không chặn EDT. Chỉ dò khi người dùng yêu cầu hoặc đã bật tự tìm. Bỏ phản hồi cũ, gộp theo IP và cổng, hủy tác vụ cũ khi đổi mạng hoặc đóng cửa sổ.
3. Gọi FileClient hiện có để kết nối TCP. Lần đầu người dùng chọn server và xác nhận. Chỉ nhớ địa chỉ sau khi kết nối và LIST thành công. Không lưu khóa vào cấu hình giao diện. Nút Ngắt phải dừng tự kết nối lại cho đến khi người dùng chủ động bật lại.
4. Sau khi #18 được merge, đồng bộ main vào nhánh #19 và ghép API thật. Kiểm tra mất mạng theo #7, chụp ảnh giao diện và mở PR vào main với Closes #19.

## Quy ước hai bên cần chốt trước khi ghép

- Phạm vi chỉ gồm dịch vụ của nhóm trên mạng ZeroTier đã chọn. Một yêu cầu DISCOVER dạng broadcast cho một lượt tìm, server trả lời trực tiếp về địa chỉ nguồn của client bằng OFFER. Không quét dải IP, không gửi trên mọi card mạng.
- Yêu cầu mang dấu nhận diện ứng dụng, phiên bản và mã ngẫu nhiên mới cho mỗi lượt. Phản hồi chứa cùng mã, tên hiển thị và cổng TCP thực tế. Client lấy IP từ nguồn phản hồi. Không gửi khóa, danh sách tệp hay nội dung tệp qua UDP.
- Bảo và Duy thống nhất cách xác thực phản hồi bằng khóa dành riêng cho discovery trước khi bật tự kết nối. Mã lượt dò chỉ để đối chiếu yêu cầu. Không dùng riêng tên, IP hay mã lượt dò để coi server là đáng tin. Khóa dùng chung chỉ chứng minh bên trả lời có khóa, không định danh duy nhất máy Bảo.
- Mặc định tắt tự kết nối. Chỉ cho phép khi người dùng đã bật, có đúng một kết quả đã xác thực trùng máy từng chọn và không có thông tin mâu thuẫn. Nếu chưa xác thực được thì chỉ cho kết nối thủ công. Không tự upload hay download.
- Đề xuất chờ tối đa 3 giây mỗi lượt. Nếu không nhận được phản hồi, hiển thị lý do có thể xảy ra và cho thử lại, dùng địa chỉ đã nhớ hoặc nhập tay. Không mặc định ZeroTier hỗ trợ broadcast trong cấu hình thực tế. Không tự thay đổi thiết lập mạng.

## Nghiệm thu chung trước demo #9

- [ ] Ba máy dùng ba đường Internet riêng. Duy và Lâm tìm thấy đúng server và cổng TCP của Bảo, mỗi server chỉ xuất hiện một dòng.
- [ ] Thử không có server, nhiều kết quả, sai khóa, phản hồi trễ và đổi cổng. Không tự nối nhầm hoặc treo giao diện.
- [ ] Khi UDP không hoạt động, nhập tay vẫn kết nối được nếu TCP khả dụng. Khi TCP lỗi, báo kết nối thất bại dù đã tìm thấy server.
- [ ] Sau kết nối, thử LIST, Duy upload, Lâm download, so SHA-256 và QUIT. Kiểm tra Ngắt không khiến client tự nối lại.
- [ ] Ghi commit, ảnh đã che dữ liệu riêng và kết quả thật. Phân biệt kết quả dò UDP với kết quả truyền tệp TCP. Mỗi PR cần người khác nhận xét và Approve.

Xem [kịch bản ba máy](ZEROTIER.md). Nếu chưa hoàn thành tự dò thì vẫn chạy demo bằng IP nhập tay.
