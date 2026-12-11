# Ghi chú phát hành 1.0.36

Nhánh `release/1.0.36` = master `a0b9d276` + nâng version Android 1.0.36 (37). Server và web cùng bản
đã lên prod chiều 11/12/2026 (server `40da1ad0`, V106; web `f44e2667`), nên nộp store được ngay.

Nội dung so với 1.0.35:
- #245/#247: đấu xếp hạng không giới hạn. Vàng và XP chỉ cho 20 trận xếp hạng đầu mỗi ngày, Elo tính mọi trận.
  Bỏ mua lượt chơi và quảng cáo +2 lượt; tab Lượt chơi trong Cửa hàng được ẩn.
- #248 (ADR 0005): chơi trước, đăng ký sau. Màn chào có CHƠI NGAY → hướng dẫn → sảnh khách (luyện tập offline);
  đấu online, quà, bang cần tài khoản. Form đăng ký gọn hơn, avatar linh vật mặc định.
- #250 (ADR 0006): nhiệm vụ "Thời gian chơi hôm nay" 10/30/60 phút; mốc 60 phút tặng 1 lượt quay (lượt thưởng
  của Vòng quay, không hết hạn).
- #246: nút xem quảng cáo ở Vòng quay hiện trạng thái đang tải.

Quảng cáo: iOS AdMob LIVE (như 1.0.31+), Android tắt quảng cáo.

AAB: `.artifacts/release-1.0.36/FastToWin-1.0.36-37.aab`, ký bằng khoá upload (SHA-256 68:CB:46…, như các bản trước).
Ảnh store: giữ nguyên.

## App Store — Có gì mới (vi)

```
- Chơi thử ngay không cần tài khoản: luyện tập và làm quen trước, chỉ đăng ký khi muốn đấu online.
- Đấu xếp hạng không giới hạn số trận. Vàng và XP nhận ở 20 trận xếp hạng đầu mỗi ngày, Elo tính mọi trận.
- Nhiệm vụ mới "Thời gian chơi hôm nay": chơi online 10, 30, 60 phút để nhận Vàng, XP và lượt quay Vòng quay.
- Sửa lỗi và cải thiện độ ổn định.
```

## App Store — What's New (en)

```
- Try the game right away without an account: practice first and sign up only when you want to play online.
- Unlimited ranked matches. Gold and XP are paid for the first 20 ranked matches each day; Elo counts every match.
- New "Play time today" mission: play online for 10, 30 and 60 minutes to earn Gold, XP and a Lucky Wheel spin.
- Bug fixes and stability improvements.
```

## Google Play — Ghi chú phát hành (≤ 500 ký tự mỗi ngôn ngữ)

```
<vi-VN>
- Chơi thử ngay không cần tài khoản, đăng ký khi muốn đấu online.
- Đấu xếp hạng không giới hạn; Vàng và XP cho 20 trận xếp hạng đầu mỗi ngày.
- Nhiệm vụ "Thời gian chơi hôm nay" 10/30/60 phút, mốc 60 phút tặng lượt quay.
- Sửa lỗi, cải thiện ổn định.
</vi-VN>
<en-US>
- Try the game without an account; sign up when you want to play online.
- Unlimited ranked matches; Gold and XP for the first 20 ranked matches each day.
- New "Play time today" mission: 10/30/60 minutes, with a wheel spin at 60.
- Bug fixes and stability improvements.
</en-US>
```

## App Store — Ghi chú cho người duyệt

Thay phần `Changes in this version (1.0.35)` … (đến trước dòng `- Rewarded ads (unchanged since 1.0.31)`) bằng:

```
Changes in this version (1.0.36)
- Play first: the app opens on a welcome screen with Play Now (tutorial, then offline practice without an account). Online matches, gifts and clans need an account; "Have an account? Log in" is on the same screen.
- Ranked matches are now unlimited. Gold and XP are paid for the first 20 ranked matches per day; Elo counts every match. Extra plays are no longer sold.
- Daily "Play time" mission: 10/30/60 minutes of online matches give Gold and XP; the 60-minute mark also gives one free Lucky Wheel spin. Free, cannot be bought.

Unchanged since 1.0.35
- Clan perks, daily clan chest and labelled bot matches ("Đấu với bot") work as in 1.0.35. No purchase involved.
- Lucky Wheel spins can be bought with Gems (5 Gems per spin). As required by Guideline 3.1.1, the odds of every slot are disclosed before purchase ("See odds" link in the purchase confirmation and Shop > Wheel, and the Odds button on the wheel). Prizes are virtual only, have no real-money value, and cannot be cashed out or transferred.
```

Và thay thêm các câu sau (script `scripts/asc/prepare-version.mjs` đọc khối dưới, mỗi dòng `CŨ ||| MỚI`):

## App Store — Thay thế thêm trong ghi chú

```
extra wheel spin, extra ranked plays, or the daily "Watch 1 ad" mission ||| extra wheel spin or the daily "Watch 1 ad" mission
- Guest play was removed in 1.0.28; sign in with the demo account below. ||| - Practice works without an account; sign in with the demo account below for online features.
On the welcome screen, choose Log In and use ||| On the welcome screen, choose "Have an account? Log in" and use
```
