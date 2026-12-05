# Nhiệm vụ & kết bạn – bản vẽ (#193–#198)

Theo design system A1 "Ngày nắng" (`a1.css` chép từ `lucky-wheel`). Màn điện thoại vẽ ở **360dp** (màn nhỏ nhất). Ảnh `.png` là bản render để xem nhanh.
Dựng lại: `node docs/design/missions-social/src/build.mjs`, chụp: `node docs/design/card-events/src/shot.mjs <jobs.json>` (trang `.dc.html#still`).

| File | Issue | Nội dung |
|---|---|---|
| `ThanTai.dc.html` / `.png` | #193 | Khung "Thần Tài" (to + cỡ nhỏ + biểu tượng thành tựu) · thẻ thành tựu đang tích luỹ · hộp thoại mở khoá "Đeo ngay" · hồ sơ và BXH khi đeo |
| `frame-than-tai.svg` | #193 | Khung gốc 512×512 để xuất PNG (≤ 256 KB, lỗ giữa giống khung Noel) |
| `Missions.dc.html` / `.png` | #194 #195 #196 | Tab Ngày có "Xem 1 quảng cáo" ghim · trạng thái nhận thưởng · tab Tuần · tab **Tân thủ** · nhiệm vụ bang; mọi thẻ có dòng mô tả ⓘ |
| `FriendsAfterMatch.dc.html` / `.png` | #197 | Nút "Kết bạn" trên thẻ đối thủ ở màn kết quả · 4 trạng thái + thông báo (mời chéo, giới hạn/ngày) · Chi tiết trận từ Lịch sử thi đấu · mục "Đối thủ gần đây" ở Bạn bè |
| `admin-missions.html`, `admin-missions-1440.png`, `admin-missions-390.png` | #198 | Tab Hằng ngày/Hằng tuần/Tân thủ · "Đang hiển thị trên app" + "Kỳ tới sẽ hiện" · nhãn Đang hiện/Trong kho/Nháp/Ngừng/Luôn hiện · cột mô tả người chơi thấy |
| `admin-missions-tanthu.html`, `admin-missions-tanthu-1440.png` | #195 #198 | Tab Tân thủ: danh sách cố định, chỉ sửa thưởng |
| `src/canvas.mjs` | — | Tách bảng thành từng artboard cho canvas dùng chung (trang **12 · Nhiệm vụ, Thần Tài, Kết bạn**): `Nv*`, `Tt*`, `Kb*`, `Adm*` |

## Quyết định thiết kế cần duyệt

1. **Thần Tài**: thành tựu Tinh anh, mốc 100.000 Vàng kiếm được; thưởng 1.000 Vàng + 3 Gem + 200 XP + danh hiệu + khung. Danh hiệu Thần Tài có chip vàng riêng.
2. **Khung**: vòng đỏ son viền vàng, đồng xu lỗ vuông, khuôn mặt ông Thần Tài (mũ đỏ cánh chuồn, không lông mày) toả sáng trên đỉnh, hai bao lì xì hai bên đỉnh, chồng thỏi vàng hai góc, ruy băng "THẦN TÀI". 
3. **Nhiệm vụ QC**: luôn đầu tab Ngày, nhãn tím "Mỗi ngày"; nút "Đi xem" mở lựa chọn Nhận lượt chơi / Vòng quay. Ẩn trên web.
4. **Tab Tân thủ**: thẻ tiến độ x/7 + danh sách gọn (icon, mô tả, thưởng, nút Nhận/Đi tới/✓). Thưởng đề xuất 100 Vàng + 20 XP; "Mời 1 bạn" 100 Vàng + 2 Gem.
5. **Mô tả**: dòng ⓘ luôn hiện dưới tiêu đề, chữ 13px; bang có thêm dòng phần đóng góp của bạn.
6. **Kết bạn**: màn kết quả dùng icon tròn ở mép avatar đối thủ (không chữ), nơi khác dùng nút có chữ; "Báo cáo / chặn" chỉ còn Báo cáo + Chặn. Đối thủ gần đây tối đa 10 người.
7. **Admin**: hai khung hiện tại/kỳ tới đặt trên bảng kho; trên điện thoại xếp dọc, bảng cuộn ngang.
