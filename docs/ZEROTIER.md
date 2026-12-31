# Demo ba máy qua ZeroTier

**Kế hoạch, chưa triển khai** — [Tự dò server qua UDP và phân công Bảo #18, Duy #19](TU-DO-SERVER.md). Hiện tại vẫn nhập IP ZeroTier và cổng TCP bằng tay.

[Theo dõi kết quả tại Issue #9](https://github.com/qiboww/26-27-1B-T5-CA34-23DTHE2_NHOM03/issues/9) · [Phân công](PHAN-CONG.md)

**Ba máy dùng ba đường Internet khác nhau** (ví dụ một Wi-Fi và hai hotspot di động độc lập). Cả ba cùng tham gia mạng riêng ZeroTier của nhóm. ZeroTier cung cấp kết nối IP giữa ba máy. Ứng dụng Java vẫn dùng TCP, giao thức v1, GZIP, AES-256-GCM và SHA-256.

**Trạng thái:** Nhóm đã kết nối ZeroTier. Chưa xác nhận truyền tệp giữa ba máy. Trên main đã có FileServer, ClientGUI, kho thử DemoStorage và log console. ServerGUI chưa có. Có thể thử trước bằng dòng lệnh. Sau khi ghép #5, #6 cần chạy lại với kho và logger chính.

| Người | Việc cần chuẩn bị |
| --- | --- |
| Bảo · Server | Chạy server trên IPv4 ZeroTier của đúng mạng nhóm, gửi IP và khóa qua kênh riêng. Kiểm thử tích hợp #8, viết Word #10. |
| Duy · Client 1 | Kiểm tra kết nối lại #7, chuẩn bị tệp mẫu và SHA-256 gốc, thao tác upload và chụp giao diện. |
| Lâm · Client 2 | Hoàn thiện #5, #6. Tải tệp về, đối chiếu SHA-256, tổng hợp log và minh chứng cho #9. |
| Cả nhóm | Cùng làm slide và demo #11. Lâm điều phối. |

## Cách chạy

1. Cả ba dùng cùng commit từ main, JDK 22 và NetBeans → Clean and Build. Ghi lại `git rev-parse --short HEAD`. Mỗi người kiểm tra đúng mạng ZeroTier, tránh nhầm IP Wi-Fi hoặc IP mạng ảo khác.
2. Nếu chưa có khóa, chỉ Bảo chạy lệnh dưới **một lần**. Duy và Lâm nhận cùng tệp `transfer.key` qua kênh riêng và đặt ở `~/.nhom03-ltm/transfer.key` hoặc `%USERPROFILE%\.nhom03-ltm\transfer.key` trên Windows. Không tạo ba khóa khác nhau.

```sh
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar --init-key
```

3. Tại thư mục có pom.xml, Bảo thay `IP_ZT_BAO` bằng IPv4 ZeroTier thực tế của máy mình, bỏ phần /24 nếu có. Run Project và chay-server.bat mặc định chỉ nghe trên 127.0.0.1, máy khác sẽ không kết nối được.

```sh
java -jar target/Nhom3_CK_LTM-1.0-SNAPSHOT.jar IP_ZT_BAO 5050 server_storage
```

4. Duy và Lâm thay cùng IP đó trong PowerShell và chạy `Test-NetConnection IP_ZT_BAO -Port 5050`. Nếu False, kiểm tra server đã chạy đúng IP, cả ba đang online đúng mạng và tường lửa cho phép TCP 5050 trên mạng ảo. Không cần mở cổng Internet công cộng.
5. Trên từng client dùng Run File → ClientGUI.java hoặc chay-client.bat. Nhập IP ZeroTier của **Bảo**, cổng 5050. LIST thành công chưa chứng minh hai bên dùng đúng khóa.

## Checklist nghiệm thu

- [ ] Bảo thấy hai kết nối đồng thời. Ghi nhận mỗi máy đang dùng đường Internet riêng.
- [ ] Duy tải lên, Lâm bấm Làm mới rồi tải xuống. Dùng `Get-FileHash .\ten-tep -Algorithm SHA256` trên Windows hoặc `shasum -a 256 ten-tep` trên macOS. So sánh hai mã băm.
- [ ] Đổi vai trò, thử truyền đồng thời hai tệp khác tên. Ghi dung lượng gốc và sau nén.
- [ ] Ngắt một client giữa lượt gửi, kiểm tra client còn lại vẫn hoạt động, kho không công bố tệp dở. Kết nối lại và thử Làm mới sau hơn 60 giây.
- [ ] Ghi commit, kết quả thực tế, ảnh client và log server. Chỉ kết luận download thành công khi máy nhận lưu tệp và hash khớp. Che thông tin mạng, tài khoản, khóa và dữ liệu riêng trước khi đăng.

Lâm dùng nhánh `feature/2180604341-issue-9-lan` từ main cho **kết quả kiểm thử**. PR vào main ghi `Closes #9`, mô tả tác động, kèm ảnh và nhờ thành viên khác nhận xét, Approve. Chưa đóng #9 chỉ vì đã kết nối ZeroTier.
