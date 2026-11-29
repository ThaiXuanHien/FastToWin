# Bảng thiết kế A1 bổ sung (QA đợt 3 và 5)

Hai file `.dc.html` theo đúng định dạng và class `a1.css` của bộ thiết kế A1 gốc (canvas Claude Design).
Có thể kéo vào canvas cạnh các bảng cũ. Ảnh PNG là bản render để xem nhanh.

| File | Bảng |
|---|---|
| `QaAdditions1.dc.html` | Sự kiện thưởng (danh sách) · Thông báo nhanh & popup quan trọng · Chi tiết thành tích · Chi tiết trận |
| `QaAdditions2.dc.html` | Hồ sơ người chơi · Thanh trạng thái kết nối · Menu bang (nút ⋮) · Kết quả luyện tập |
| `QaAdditions3.dc.html` | Giải đang diễn ra: chờ vòng sau (ô "Thắng A – B") và đã bị loại · Kết quả trận giải (VÔ ĐỊCH!, "Đấu giải") · Nhận giải |

Ghi chú lệch so với bảng gốc (đã chọn theo dữ liệu thật):
- Chỉnh sửa hồ sơ: dòng gợi ý dưới biệt danh là số ký tự (`10/32 ký tự.`), vì máy chủ không có quy định "đổi miễn phí 1 lần mỗi 30 ngày".
- Báo cáo: hiện đủ 7 lý do của máy chủ (bảng gốc vẽ 5) và giữ ô ghi chú tuỳ chọn.
- Giải đang diễn ra: bảng gốc có "Bắt đầu sau 0:45" và nút SẴN SÀNG, nhưng máy chủ hiện tự tạo trận ngay khi đủ người,
  không có bước sẵn sàng hay đếm ngược. Bảng 3 vẽ đúng hành vi hiện tại; muốn có SẴN SÀNG cần sửa máy chủ (việc riêng).
- Nhánh đấu chưa hiện điểm từng người như bảng gốc, vì dữ liệu nhánh đấu từ máy chủ chưa có điểm trận.
