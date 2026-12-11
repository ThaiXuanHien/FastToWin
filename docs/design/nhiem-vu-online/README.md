# Nhiệm vụ thời gian chơi – bản vẽ (ADR 0006)

Theo design system A1 "Ngày nắng" (`a1.css` chép từ `missions-social`). Màn điện thoại vẽ ở **360dp**. Dựng lại:
`node docs/design/nhiem-vu-online/src/build.mjs`, chụp: `node docs/design/card-events/src/shot.mjs <jobs.json>` (trang `.dc.html#still`).

| Ô | Nội dung |
|---|---|
| 1 | Tab Nhiệm vụ › Ngày: thẻ ghim "Thời gian chơi hôm nay" ở đầu, thanh tới 60 phút với 3 điểm mốc, 3 dòng mốc (thưởng + "Còn x phút") |
| 2 | Đạt mốc 10 phút: viền xanh lá, nhãn "Có quà", nút Nhận ở dòng mốc |
| 3 | Đã nhận mốc 10, 30; mốc 60 có lượt quay chờ nhận |
| 4 | Hộp thoại "Đạt mốc 60 phút!" (Vàng, XP, 1 lượt quay): QUAY NGAY / Để sau |
| 5 | Nhận đủ 3 mốc: thẻ thu gọn, một dòng tổng kết |
| 6 | Vòng quay có lượt thưởng: 3 ô đếm giữ nguyên, thêm dòng xanh lá và nhãn "1 lượt thưởng" trên nút QUAY |

`admin-play-minutes.html` (`-1440.png`, `-390.png`): sửa nhiệm vụ loại "Thời gian chơi (phút)", nhóm hiển thị, ô thưởng "Lượt quay"; danh sách nhóm 3 mốc; thống kê lượt thưởng ở Vòng quay.

Mọi icon là Material Symbols Rounded có `aria-hidden`; trạng thái mốc luôn có chữ ("Còn x phút", dấu tích "Đã nhận"), không chỉ dựa vào màu.
