# Vòng quay may mắn – bản vẽ (PR 0 của #189)

Theo design system A1 "Ngày nắng". `a1.css` và `card-events.css` được chép kèm để board mở được độc lập; `lucky-wheel.css` là phần riêng.
Board `.dc.html` cùng định dạng với `docs/design/card-events`; ảnh `.png` cạnh mỗi board là bản render để xem nhanh.

| File | Nội dung |
|---|---|
| `LuckyWheelSpin.dc.html` / `.png` | Trang chủ có nút Vòng quay · Còn lượt miễn phí · Đang quay · Hết miễn phí còn QC · Đã xem QC có 1 lượt · Hết lượt hôm nay |
| `LuckyWheelResult.dc.html` / `.png` | Vòng 8 ô + chú thích · Khung/danh hiệu "Vận May" · Trúng thưởng thường · Trúng Vận May · Vận May đã có (đổi vàng) · Tỉ lệ · Lịch sử · Web không có QC |
| `screenshots/` | Điện thoại 360dp (nhỏ nhất) và 430dp, tablet 768, desktop web 1280 |
| `preview-*.html` | Trang co giãn dùng để chụp `screenshots/` |
| `src/` | `wheel-art.mjs` (hình vector vòng quay, khung), `lucky-wheel.css`, `build.mjs` |

Dựng lại: `node docs/design/lucky-wheel/src/build.mjs`. Chụp ảnh: dùng `docs/design/card-events/src/shot.mjs` với các `preview-*.html#still`.

## Bảng phần thưởng (đề xuất trong #189, admin đổi được)

| Ô | Phần thưởng | Tỉ lệ | Màu ô |
|---|---|---|---|
| 1 | 100 Vàng | 36% | vàng |
| 2 | 25 XP | 20% | xanh dương |
| 3 | 1 Gem | 5% | xanh lá |
| 4 | 2 lượt chơi | 15% | hồng |
| 5 | 50 XP | 12% | trắng |
| 6 | 500 Vàng | 9% | cam |
| 7 | 5 Gem | 1,5% | ngọc |
| 8 | Khung + danh hiệu "Vận May" (mỗi món đã có → 10 Gem) | 1,5% | tím |

Trung bình mỗi lượt ≈ 81 vàng, 11 XP, 0,3 lượt chơi, 0,13 Gem (chưa tính Gem đổi từ đồ trùng).

## Quyết định thiết kế cần chủ dự án duyệt

1. **Trang chủ**: nút "Vòng quay" (bánh xe nhỏ nhiều màu) ở cột trái dưới "Hộp quà", hai cột đều 3 nút. Chấm đỏ khi còn lượt miễn phí hoặc lượt QC chưa dùng.
2. **Màn vòng quay**: vòng lớn ở trên (292dp ở 360, 316dp ở 390, 400dp desktop), thẻ dưới gồm 2 ô đếm lượt (Miễn phí x/1, Xem quảng cáo x/3), nút vàng chính, nút phụ, Tỉ lệ / Lịch sử.
3. **Nút chính theo trạng thái**: QUAY MIỄN PHÍ → XEM QC · QUAY (n/3) → QUAY (1 lượt QC) → HẾT LƯỢT HÔM NAY (khoá + đếm ngược). Lúc còn miễn phí thì xem QC là nút xanh phụ.
4. **Quay**: máy chủ quyết định kết quả trước, vòng quay 3 giây chậm dần dừng đúng ô, đèn viền nhấp nháy nhanh, rung nhẹ khi kim qua vạch. Tắt hiệu ứng → dừng ngay.
5. **Kết quả thường** dùng lại hộp thoại "Nhận thưởng!" hiện có. **Vận May** có hộp thoại riêng (ribbon tím, pháo giấy, xem trước khung trên avatar, "Đeo khung ngay").
6. **Đồ trùng**: mỗi món đã có (khung hoặc danh hiệu) đổi thành 10 Gem, có cả hai → 20 Gem; món còn thiếu vẫn nhận. Hộp thoại ghi rõ lý do; lịch sử ghi "Đổi từ Vận May".
7. **Tỉ lệ** hiện ngay trong app (bảng trượt), lấy từ cấu hình đang hiệu lực.
8. **Web**: ô QC hiện "–" + dòng giải thích, không có nút xem QC.
9. **Khung "Vận May"**: vòng vàng, 4 cỏ bốn lá, đá tím ở đỉnh, ruy băng "VẬN MAY"; PNG 512×512 ≤ 256 KB, lỗ giữa cho avatar 78% như khung Noel.

## Đối chiếu với A1

Màu, viền navy 3px, bóng đáy, bo góc, font Baloo 2 / Be Vietnam Pro, icon Material Symbols Rounded, nút 3D (vàng chỉ cho hành động chính),
tag, sheet, dialog, ribbon, tia sáng, pháo giấy lấy từ `a1.css`/`card-events.css`. Nút ≥ 40dp, nút icon 44dp. Ô thưởng phân biệt bằng icon + số, không chỉ màu.
Hiệu ứng tắt theo `prefers-reduced-motion` (`#still` khi chụp).
