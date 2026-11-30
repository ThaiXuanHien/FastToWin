# Bảng thiết kế A1 bổ sung (QA đợt 3, 5 và 6)

Hai file `.dc.html` theo đúng định dạng và class `a1.css` của bộ thiết kế A1 gốc (canvas Claude Design).
Có thể kéo vào canvas cạnh các bảng cũ. Ảnh PNG là bản render để xem nhanh.

| File | Bảng |
|---|---|
| `QaAdditions1.dc.html` | Sự kiện thưởng (danh sách) · Thông báo nhanh & popup quan trọng · Chi tiết thành tích · Chi tiết trận |
| `QaAdditions2.dc.html` | Hồ sơ người chơi · Thanh trạng thái kết nối · Menu bang (nút ⋮) · Kết quả luyện tập |
| `QaAdditions4.dc.html` | Bạn bè (nút xuống hàng dưới) · Lời mời đấu giải · Ô "Yêu cầu tham gia" + huy hiệu tab Bang · Hồ sơ thành viên (avatar nhô) · Đồng ý quy tắc nội dung |
| `QaAdditions3.dc.html` | Giải đang diễn ra: chờ vòng sau (ô "Thắng A – B") và đã bị loại · Kết quả trận giải (VÔ ĐỊCH!, "Đấu giải") · Nhận giải · Nhắc SẴN SÀNG |

Ghi chú lệch so với bảng gốc (đã chọn theo dữ liệu thật):
- Chỉnh sửa hồ sơ: dòng gợi ý dưới biệt danh là số ký tự (`10/32 ký tự.`), vì máy chủ không có quy định "đổi miễn phí 1 lần mỗi 30 ngày".
- Báo cáo: hiện đủ 7 lý do của máy chủ (bảng gốc vẽ 5) và giữ ô ghi chú tuỳ chọn.
- SẴN SÀNG (bảng gốc "Giải đang diễn ra"): từ vòng 2, trận đã ghép cặp chờ cả hai bấm SẴN SÀNG, tối đa 45 giây rồi tự
  bắt đầu. Vòng 1 bắt đầu ngay khi chủ giải bấm bắt đầu (hoặc giờ hẹn với giải có check-in) nên không có bước này.
  Bảng 3 thêm popup nhắc khi người chơi đang ở màn khác.
- Nhánh đấu chưa hiện điểm từng người như bảng gốc, vì dữ liệu nhánh đấu từ máy chủ chưa có điểm trận.
- Tạo bang hội: bảng gốc có "Chọn logo / Tải logo" ngay khi tạo, nhưng máy chủ chưa nhận logo lúc tạo bang;
  app cho đổi logo ngay sau khi tạo (menu ⋮ → Đổi logo bang). Phí tạo gồm cả Vàng và Gem nên nút ghi "TẠO · 10.000 [vàng] · 100 [gem]".
- Quyên góp: 3 mức góp mỗi loại (Vàng 500/1.000/5.000, Gem 5/10/50) theo bảng gốc 3 ô.
- "Chơi ngay" ở Trang chủ mở màn "Chọn chế độ" (tab Đấu thường), không còn hai bảng trượt chọn loại trận rồi chọn chế độ.
