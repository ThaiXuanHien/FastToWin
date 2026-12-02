# Sự kiện thu thập thẻ – bản vẽ Noel 2026 (PR 0 của #173)

Theo design system A1 "Ngày nắng" (`a1.css` gốc của canvas, chép kèm để board mở được độc lập).
Board `.dc.html` cùng định dạng với `docs/design/a1-additions`; ảnh `.png` cạnh mỗi board là bản render để xem nhanh.

| File | Nội dung |
|---|---|
| `NoelCards.dc.html` / `.png` | 8 thẻ (tên Việt + Anh, độ hiếm, tỉ lệ), trạng thái thẻ (chưa có, trùng, vừa nhận, mặt sau), khung "Noel 2026" trên avatar 148/96/66/44dp, danh hiệu, banner |
| `NoelEvent.dc.html` / `.png` | Màn sự kiện (5/8 thẻ, mốc 3 chờ nhận) · Đổi thẻ trùng · Nhận quà mốc 8 · Chi tiết thẻ · Cuối sự kiện (7/8, hết rơi thẻ, chỉ thiếu cực hiếm) |
| `NoelPlay.dc.html` / `.png` | Trang chủ có banner · Kết quả trận: lớp phủ lật thẻ, ô thẻ sau khi đóng, thua không rơi thẻ · Điểm danh có thẻ + lật thẻ quà · Khung hình hiệu ứng lật |
| `screenshots/` | Ảnh theo thiết bị: điện thoại 360dp (nhỏ nhất) và 430dp, tablet 768, desktop web 1280; lưới 4/6/12 thẻ |
| `preview-*.html` | Trang co giãn dùng để chụp `screenshots/` |
| `src/` | Nguồn: `noel-art.mjs` (hình vector), `card-events.css`, `build.mjs` (dựng board), `export-assets.mjs` + `shot.mjs` (xuất PNG bằng Chrome headless) |

Dựng lại: `node docs/design/card-events/src/build.mjs`, xuất PNG tải lên: `node docs/design/card-events/src/export-assets.mjs`.

## Bộ thẻ Noel 2026

| Id | Tiếng Việt | English | Độ hiếm | Tỉ lệ |
|---|---|---|---|---|
| `noel26_snowman` | Người tuyết tí hon | Tiny Snowman | Thường ★ | 16,3% |
| `noel26_candy_cane` | Kẹo gậy sọc | Candy Cane | Thường ★ | 16,3% |
| `noel26_jingle_bell` | Chuông leng keng | Jingle Bell | Thường ★ | 16,3% |
| `noel26_gingerbread` | Bánh gừng vui vẻ | Gingerbread Pal | Thường ★ | 16,3% |
| `noel26_stocking` | Tất quà đỏ | Gift Stocking | Thường ★ | 16,3% |
| `noel26_twinkle_tree` | Cây thông lấp lánh | Twinkle Tree | Hiếm ★★ | 8,5% |
| `noel26_reindeer` | Tuần lộc Tia Chớp | Lightning Reindeer | Hiếm ★★ | 8,5% |
| `noel26_santa_tia` | Tia Chớp Noel | Santa Lightning | Cực hiếm ★★★ | 1,5% |

## Asset tải lên (admin)

| File | Quy cách |
|---|---|
| `artwork/card-events/noel-2026/noel26_*.png` (8 file) | Hình thẻ 512×512, nền trong suốt, 26–61 KB. **Chỉ có hình**, app tự vẽ khung độ hiếm, sao, tên, số lượng |
| `artwork/card-events/noel-2026/noel26_banner.png` | Banner 1080×540 (2:1), không chữ, chủ thể ở nửa phải, 225 KB. App vẽ tên sự kiện, đếm ngược, tiến độ và cắt theo khung (màn sự kiện 2:1, tối đa cao 250dp; Trang chủ 2,2:1) |
| `artwork/avatar-frames/arcade_frame_noel_2026.png` | Khung avatar 512×512 RGBA (vòng lá nhựa ruồi, xe trượt tuyết đỏ "NOEL 2026" giữa hai chuông ở đáy), 155 KB (≤ 256 KB của `avatar_frames`), id đề xuất `frame_noel_2026` |

Đề xuất quy cách chung cho mọi sự kiện sau: PNG ≤ 256 KB; thẻ vuông 512px trong suốt; banner 2:1 (1080×540) không chữ.

Khung Noel có **lỗ tròn chính giữa** (mép trong ~178/512): khung do admin tải lên chưa có số đo lỗ trong
`AvatarFrameHoles.kt`, nên app đặt avatar tròn 78% ở giữa (bán kính 200/512) và khung phủ lên mép. Không cần sửa app
để khung hiển thị đúng; PR 4 có thể thêm số đo vào bảng nếu muốn khít hơn.

## Quyết định thiết kế cần chủ dự án duyệt

1. **Độ hiếm** thể hiện bằng số sao + màu viền (navy / tím / vàng), cực hiếm có nền tia sáng, vệt sáng chạy và lấp lánh. Không chỉ dựa vào màu.
2. **Thẻ chưa có**: hình bóng mờ + ổ khoá, vẫn hiện tên và viền độ hiếm để người chơi biết cần săn thẻ nào.
3. **Lưới co giãn 4–12 thẻ**: điện thoại 2 cột khi ≤4 thẻ, 3 cột khi nhiều hơn; tablet/desktop 4 cột; hàng cuối căn giữa. Desktop dùng cùng thiết kế mobile (cột giữa tối đa 720dp), theo quyết định 25/11.
4. **Trang chủ**: banner thay chỗ bong bóng "Kỷ lục" khi có sự kiện, để CHƠI NGAY không bị đẩy xuống ở 360dp. Nút "Sự kiện" có chấm đỏ khi có mốc chờ nhận.
5. **Kết quả trận**: lớp phủ lật thẻ ngay khi vào màn (chạm để lật nhanh, tự đóng sau 4 giây, tắt hiệu ứng thì hiện thẳng mặt trước), sau đó ô "Thẻ Noel" ở dưới phần thưởng. Hòa/thua không rơi thẻ: ô báo nhẹ, không có lớp phủ.
6. **Điểm danh**: không thêm nút; thêm dòng "Sự kiện Noel · +1 thẻ" và "+1 [thẻ]" trên nút điểm danh, sau đó lật thẻ quà.
7. **Đổi thẻ trùng**: người chơi tự chọn 3 thẻ trùng (−/+), kết quả lật thẻ; tắt nút khi chỉ còn thiếu thẻ cực hiếm, có lý do dưới nút.
8. **Mốc 8**: hộp thoại "ĐỦ BỘ NOEL!" xem trước khung trên avatar + danh hiệu, nút "Đeo khung ngay".
9. Mặt sau thẻ là vector trong app (dùng chung, đổi màu nhấn theo sự kiện), không cần admin tải lên.

## Đối chiếu với A1

Màu, viền navy 3px, bóng đáy 4–6px, bo góc 16–22, font Baloo 2 / Be Vietnam Pro, icon Material Symbols Rounded,
nút 3D (vàng chỉ cho hành động thưởng mạnh nhất: Nhận, Đổi, Tiếp tục), tag, thanh tiến độ, sheet, dialog, ribbon,
tia sáng, confetti đều lấy từ `a1.css`. Nút bấm cao ≥ 40–52dp, nút icon 44dp. Hiệu ứng tắt theo `prefers-reduced-motion`.
Trang chủ, kết quả trận và điểm danh dựng lại theo ảnh screenshot hiện tại của app (`app/src/screenshotTestDevDebug/reference`).
