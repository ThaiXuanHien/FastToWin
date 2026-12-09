# Ghi chú phát hành 1.0.33 (bản nháp)

Nội dung so với 1.0.32:
- #223: thẻ "Máy chủ đang đông người", đếm ngược và tự thử lại.
- #215 A: ảnh nhẹ hơn, app nhỏ hơn khoảng 10 MB, mở Home nhanh hơn.
- #212: chữ "Hết lượt hôm nay" ở vòng quay dễ đọc hơn.

Server của #223 đã lên prod ngày 09/12 (trần 800 người). Lần này **không cần deploy server trước** khi nộp store.

## App Store — Có gì mới (vi)

```
- App nhẹ hơn và mở màn hình chính nhanh hơn.
- Khi có quá nhiều người chơi cùng lúc, app báo "Máy chủ đang đông người", đếm ngược và tự vào lại, không cần bạn làm gì.
- Chữ "Hết lượt hôm nay" ở vòng quay may mắn dễ đọc hơn.
- Sửa lỗi và cải thiện độ ổn định.
```

## App Store — What's New (en)

```
- A lighter app that opens the home screen faster.
- When too many players are online at once, the app says the server is busy, counts down and gets you back in by itself.
- "No spins left today" on the Lucky Wheel is easier to read.
- Bug fixes and stability improvements.
```

## Google Play — Ghi chú phát hành (≤ 500 ký tự mỗi ngôn ngữ; thẻ ngôn ngữ là `<vi>`, không phải `<vi-VN>`)

`<vi>`
```
- App nhẹ hơn, mở màn hình chính nhanh hơn.
- Khi quá đông người chơi, app báo "Máy chủ đang đông người", đếm ngược và tự vào lại.
- Chữ "Hết lượt hôm nay" ở vòng quay dễ đọc hơn.
- Sửa lỗi, cải thiện ổn định.
```

`<en-US>`
```
- Lighter app, faster home screen.
- When too many players are online, the app shows the server is busy, counts down and reconnects by itself.
- "No spins left today" on the wheel is easier to read.
- Bug fixes and stability improvements.
```

## App Store — Ghi chú cho người duyệt (App Review notes)

Thay phần `Changes in this version (1.0.32)` … (đến trước dòng `- Rewarded ads (unchanged since 1.0.31)`) bằng:

```
Changes in this version (1.0.33)
- Performance: smaller bundled images, so the app is lighter and the home screen opens faster. No feature changes.
- Server busy notice: if the server is at capacity, the connection card at the bottom of the screen says "Máy chủ đang đông người" (the server is busy) with a countdown, and the app retries by itself. Players already in a match are never turned away. Reviewers will not normally see this notice.
- Readability fix for the "no spins left today" label on the Lucky Wheel.
```

Giữ nguyên các đoạn từ `- Rewarded ads (unchanged since 1.0.31)` trở xuống, và giữ dòng về Gem của tài khoản demo.

## App Store — Thông tin cửa hàng (chỉ đổi được khi nộp phiên bản mới)

Lấy từ `docs/marketing/store-listing-and-videos.md` mục 3:

- **Phụ đề:** `Tìm số 1-50, đấu online 1-1`
- **Từ khoá** (93 byte): `tim so,game tim so,phản xạ,tốc độ,đố vui,xếp hạng,giải đấu,puzzle,number`
- **Mô tả:** mô tả đầy đủ tiếng Việt ở mục 1 (giống Play).
- **Văn bản quảng cáo:** giữ bản ngày 08/12 (sự kiện Noel 20/12).

## Kiểm tra trước khi gửi

- [ ] #215 A đã merge, ảnh chụp giao diện không đổi khác thường.
- [ ] Bản build Android và iOS mở Home bình thường. Thử thẻ "Máy chủ đang đông" trên server local với `FASTTOWIN_ADMISSION_MAX_PLAYERS=1`.
- [ ] Tài khoản demo còn Gem cho người duyệt.
- [ ] Tổng độ dài ghi chú review < 4000 ký tự.
