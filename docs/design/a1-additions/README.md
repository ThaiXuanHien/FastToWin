# Bảng thiết kế A1 bổ sung (QA đợt 3 và 5)

Hai file `.dc.html` theo đúng định dạng và class `a1.css` của bộ thiết kế A1 gốc (canvas Claude Design).
Có thể kéo vào canvas cạnh các bảng cũ. Ảnh PNG là bản render để xem nhanh.

| File | Bảng |
|---|---|
| `QaAdditions1.dc.html` | Sự kiện thưởng (danh sách) · Thông báo nhanh & popup quan trọng · Chi tiết thành tích · Chi tiết trận |
| `QaAdditions2.dc.html` | Hồ sơ người chơi · Thanh trạng thái kết nối · Menu bang (nút ⋮) · Kết quả luyện tập |
| `QaAdditions3.dc.html` | Giải đang diễn ra: chờ vòng sau (ô "Thắng A – B") và đã bị loại · Kết quả trận giải (VÔ ĐỊCH!, "Đấu giải") · Nhận giải · Nhắc SẴN SÀNG |

Ghi chú lệch so với bảng gốc (đã chọn theo dữ liệu thật):
- Chỉnh sửa hồ sơ: dòng gợi ý dưới biệt danh là số ký tự (`10/32 ký tự.`), vì máy chủ không có quy định "đổi miễn phí 1 lần mỗi 30 ngày".
- Báo cáo: hiện đủ 7 lý do của máy chủ (bảng gốc vẽ 5) và giữ ô ghi chú tuỳ chọn.
- SẴN SÀNG (bảng gốc "Giải đang diễn ra"): từ vòng 2, trận đã ghép cặp chờ cả hai bấm SẴN SÀNG, tối đa 45 giây rồi tự
  bắt đầu. Vòng 1 bắt đầu ngay khi chủ giải bấm bắt đầu (hoặc giờ hẹn với giải có check-in) nên không có bước này.
  Bảng 3 thêm popup nhắc khi người chơi đang ở màn khác.
- Nhánh đấu chưa hiện điểm từng người như bảng gốc, vì dữ liệu nhánh đấu từ máy chủ chưa có điểm trận.
