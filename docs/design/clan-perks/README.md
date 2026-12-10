# Phúc lợi bang – bản vẽ (ADR 0004)

Theo design system A1 "Ngày nắng" (`a1.css` chép kèm để board mở độc lập). Dựng lại: `node docs/design/clan-perks/src/build.mjs`,
chụp: `node docs/design/card-events/src/shot.mjs <jobs.json>` (URL thêm `#still` để tắt chuyển động).

| Ô | Nội dung |
|---|---|
| 1 | Bang › Tổng quan, bang cấp 8: thẻ **Rương bang** đang chờ đủ người (chấm người đã chơi, nút xám "Cần thêm 2 người", đếm ngược tới 00:00), thẻ **Phúc lợi bang** (phúc lợi đang có + mốc cấp 10), **Tiến trình bang** thêm dòng "hôm nay bạn đã góp x/100 KN" |
| 2 | Rương đủ người: thẻ nền vàng, nút **MỞ RƯƠNG** |
| 3 | Rương đã mở nhưng bạn chưa chơi (nút CHƠI NGAY) / đã nhận hôm nay |
| 4 | Bang cấp 4: rương khoá "Cấp 7", phúc lợi chưa mở xám + "Mở ở cấp N" |
| 5 | Bảng phúc lợi đầy đủ (từ "Tất cả"): mốc 2/3/5/7/10/15/20, mốc đã đạt tím + tích, chưa đạt xám + khoá |
| 6 | Tìm bang: tối đa 2 nhãn phúc lợi nổi bật mỗi bang, bang cấp 1 ghi "Bang mới" |
| 7 | Màn kết quả: dòng tím "Thưởng bang cấp 8: +4 Vàng · +2 XP · bang +10 KN" |
| 8 | Vòng quay: "Miễn phí 2/2" + dòng "+1 lượt miễn phí nhờ bang cấp 3" |
| 9 | Popup mở rương: nắp bật, ô Vàng/Gem, nút NHẬN |
| 10 | Bản rộng 720dp: Rương và Phúc lợi đặt cạnh nhau |

Thứ tự thẻ ở Tổng quan: Rương bang → Phúc lợi bang → Tiến trình bang → Thành viên (rương là việc cần làm trong ngày nên ở trên cùng).
Mọi icon là Material Symbols Rounded có `aria-hidden`; trạng thái khoá luôn có chữ ("Mở ở cấp 7", "Cần thêm 2 người"), không chỉ dựa vào màu.
