# Mời bạn bè có thưởng – bản vẽ (#187)

Theo design system A1 "Ngày nắng" (`a1.css` chép kèm để board mở độc lập), cùng định dạng `docs/design/a1-additions`.
`ReferralInvites.png` là bản render để xem nhanh (dựng lại: `node docs/design/card-events/src/shot.mjs <jobs.json>`).

| Bảng | Nội dung |
|---|---|
| 1 | Màn Bạn bè của người mời: thẻ "Mời bạn, cùng nhận quà" (quà hai bên theo cấu hình admin, mã mời + sao chép, nút **Chia sẻ link mời**, "Quà mời tháng này: x/5 lần" + "Tối đa 5 lần mỗi tháng · làm mới ngày 01/MM"; đủ giới hạn thì dòng dưới thành "Đã đủ 5 lần tháng này · bạn mới vẫn nhận quà") và danh sách "Bạn đã mời" với 3 trạng thái: đang chơi x/3 · +quà · "Không có quà" (người mời đã đủ lượt của tháng người bạn hoàn thành) |
| 2 | Người mới trong 7 ngày đầu: ô **Nhập mã mời** (link mời điền sẵn), số ngày còn lại; thẻ mời của chính họ ở dưới |
| 3 | Người mới đã nhập mã: 3 ô tiến độ trận + "Chơi ngay"; đủ 3 trận là nhận quà ngay → thẻ thu gọn, ẩn sau 7 ngày |
| 4 | Popup sau khi nhập mã: hai avatar, "Bạn và Khoa đã là bạn bè!", quà người mới và 0/3 trận |
| 6 | Lối vào: tab **Tôi** › mục **Bạn bè** có chấm đỏ và dòng phụ ("Nhập mã mời · còn N ngày", "Mời bạn: x/3 trận") |
| 5 | Trang web `fasttowin.xyz/invite/{code}` khi chưa cài app: mã + chép, Google Play, App Store, chơi trên web |

Vị trí: thẻ nằm đầu màn Bạn bè, trên ô "Nhập mã · Kết bạn" hiện có. Khi ô "Nhập mã mời" còn hiện (7 ngày đầu, chưa nhập), ô "Nhập mã · Kết bạn" ẩn để không có hai ô cùng nhận mã người chơi. Khi admin tắt tính năng, thẻ mời và ô nhập mã ẩn;
danh sách "Bạn đã mời" vẫn hiện nếu có người đang chơi dở.

Không còn tài khoản khách và app bắt xác minh email ngay khi đăng ký, nên không có trạng thái "chờ xác minh email". Server vẫn kiểm tra email đã xác minh làm lớp chặn phụ.

Chữ hiển thị số Vàng/Gem lấy từ cấu hình admin; khi có Gem thì hiện cả hai biểu tượng.
