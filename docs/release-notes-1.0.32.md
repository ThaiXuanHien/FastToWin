# Ghi chú phát hành 1.0.32 (bản nháp)

Nội dung: #214 (lượt chơi chỉ cho xếp hạng, gói Gem mới, mua lượt vòng quay). Chỉ gửi store **sau khi** server #214 đã lên prod (xem `docs/quota-shop-rollout.md`).

## App Store — Có gì mới (vi)

```
- Lượt chơi giờ chỉ dùng cho đấu xếp hạng và tăng lên 20 lượt mỗi ngày. Đấu thường và phòng riêng chơi miễn phí; 20 trận đấu thường đầu tiên mỗi ngày được cộng Vàng và XP.
- Gói lượt chơi mới rẻ hơn: 10 Gem được 5 lượt, 30 Gem được 15 lượt, 60 Gem được 30 lượt.
- Cửa hàng có thêm mục Vòng quay: mua lượt quay may mắn bằng Gem (5 Gem mỗi lượt). Tỉ lệ trúng hiện ngay trước khi mua.
- Màn kết quả báo khi đó là trận đấu thường có thưởng cuối cùng trong ngày.
- Sửa lỗi và cải thiện độ ổn định.
```

## App Store — What's New (en, nếu có bản tiếng Anh)

```
- Plays are now only used for ranked matches, and you get 20 per day. Casual matches and private rooms are free; your first 20 casual matches each day earn Gold and XP.
- Cheaper play packs: 10 Gems for 5 plays, 30 Gems for 15, 60 Gems for 30.
- New Wheel tab in the Shop: buy Lucky Wheel spins with Gems (5 Gems per spin). The odds are shown before you buy.
- The result screen tells you when it was your last rewarded casual match of the day.
- Bug fixes and stability improvements.
```

## Google Play — Ghi chú phát hành (≤ 500 ký tự mỗi ngôn ngữ)

`<vi-VN>`
```
- Lượt chơi chỉ dùng cho đấu xếp hạng, 20 lượt/ngày. Đấu thường và phòng riêng miễn phí; 20 trận thường đầu mỗi ngày có Vàng/XP.
- Gói lượt rẻ hơn: 10 Gem = 5 lượt, 30 Gem = 15, 60 Gem = 30.
- Cửa hàng có mục Vòng quay: mua lượt quay bằng Gem (5 Gem/lượt), xem tỉ lệ trước khi mua.
- Báo trận thường có thưởng cuối cùng trong ngày.
- Sửa lỗi, cải thiện ổn định.
```

`<en-US>`
```
- Plays are only used for ranked matches, 20 per day. Casual matches and private rooms are free; the first 20 casual matches each day earn Gold/XP.
- Cheaper play packs: 10 Gems = 5 plays, 30 = 15, 60 = 30.
- New Wheel tab in the Shop: buy spins with Gems (5 Gems each); odds shown before buying.
- Shows your last rewarded casual match of the day.
- Bug fixes and stability improvements.
```

## App Store — Ghi chú cho người duyệt (App Review notes)

Thay phần `Changes in this version (1.0.31)` … (đến trước dòng `- Guest play was removed in 1.0.28`) bằng:

```
Changes in this version (1.0.32)
- Play quota: online plays (20 per day, reset at 00:00 Vietnam time) are now spent only on ranked matches. Casual matches and private rooms are free. Only the first 20 casual matches per day pay Gold/XP; later casual matches pay nothing but still count for missions and achievements.
- Play packs (Shop > Plays) now cost 10, 30 or 60 Gems for 5, 15 or 30 ranked plays.
- Lucky Wheel spins can now be bought with Gems (Shop > Wheel, or the Buy button on the wheel screen): 5 Gems per spin, no daily limit; bought spins are used after the daily free spin and ad spins. As required by Guideline 3.1.1, the odds of every slot are disclosed before purchase: the purchase confirmation and the Shop > Wheel tab both have a "See odds" link, and the wheel has an Odds button. Prizes are virtual only (Gold, Gems, XP, play credits, an avatar frame and a title), have no real-money value, and cannot be cashed out or transferred. Gems are bought only through the existing consumable in-app purchases listed below.
- Rewarded ads (unchanged since 1.0.31): Google AdMob rewarded video ads on iOS play only when the player taps a button to watch one (extra wheel spin, extra ranked plays, or the daily "Watch 1 ad" mission). Ads are non-personalized; the app does not request App Tracking Transparency permission. Google's consent form is shown where required, and rewards are granted only after Google's server-side verification.
```

Câu cũ **"Spins cannot be bought with money"** bị bỏ cùng phần 1.0.31.

Thêm vào cuối đoạn *External services* (bản 1.0.31 thiếu câu này):

```
Google AdMob serves opt-in rewarded video ads (non-personalized), and our server verifies each reward through AdMob server-side verification.
```

## Kiểm tra trước khi gửi

- [ ] Server #214 đã lên prod và kiểm tra xong (mua lượt quay, gói Gem mới).
- [ ] Tài khoản demo trong Sign-In Information có đủ Gem để người duyệt thử mua 1 lượt quay (5 Gem) và 1 gói lượt (10 Gem).
- [ ] Tổng độ dài ghi chú review < 4000 ký tự.
