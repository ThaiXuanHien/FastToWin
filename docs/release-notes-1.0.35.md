# Ghi chú phát hành 1.0.35

Nhánh `release/1.0.35` = master `c89033bd` + nâng version Android 1.0.35 (36). Server và web cùng bản
đã lên prod tối 10/12/2026 (server `746ccdf0`, V104; web `0863199a`), nên nộp store được ngay.

Nội dung so với 1.0.34:
- #239 (ADR 0003): trận với máy có thưởng (một nửa thưởng trận thường), màn kết quả hiện thưởng,
  ví và hồ sơ được làm mới sau trận máy. Việc chờ 15 giây rồi gặp máy nằm ở server.
- #241 (ADR 0004): Phúc lợi bang (thẻ phúc lợi, màn các cấp), Rương bang mỗi ngày từ cấp 7,
  dòng thưởng bang và KN ở màn kết quả, lượt quay miễn phí theo cấp bang, "Tổng Elo", hộp quyên góp ghi KN.
- #237 (chỉ Android): Baseline Profile, Home mở nhanh hơn; âm thanh vòng quay chỉ tạo khi mở vòng quay.

Quảng cáo: iOS AdMob LIVE (như 1.0.31+), Android tắt quảng cáo.

AAB: `.artifacts/release-1.0.35/FastToWin-1.0.35-36.aab`, ký bằng khoá upload (SHA-256 68:CB:46…, như các bản trước).
Ảnh store mới: `.artifacts/release-1.0.35/store/{iphone,ipad,play}/store6Clan.png` (thay ảnh "Bang hội" cũ).

## App Store — Có gì mới (vi)

```
- Phúc lợi bang: bang lên cấp mở thêm thưởng XP, thưởng Vàng khi thắng, lượt quay miễn phí và thẻ sự kiện. Bang nhận kinh nghiệm (KN) từ các trận của thành viên.
- Rương bang mỗi ngày từ cấp 7: khi đủ thành viên chơi trong ngày, mỗi người mở rương nhận Vàng và có cơ hội nhận Gem.
- Đấu với máy giờ có thưởng: nhận một nửa Vàng và XP của trận thường. Nếu chưa tìm được đối thủ, bạn sẽ được ghép với máy sớm hơn.
- Màn kết quả hiện thưởng từ bang và số KN đã góp.
- Sửa lỗi và cải thiện độ ổn định.
```

## App Store — What's New (en)

```
- Clan perks: as your clan levels up it unlocks bonus XP, bonus Gold on wins, free wheel spins and event cards. Clans earn clan XP from members' matches.
- Daily clan chest from level 7: once enough clanmates play that day, each of them opens the chest for Gold and a chance at Gems.
- Bot matches now pay rewards: half the Gold and XP of a casual match. If no opponent is found, you are matched with a bot sooner.
- The result screen shows your clan bonus and the clan XP you contributed.
- Bug fixes and stability improvements.
```

## Google Play — Ghi chú phát hành (≤ 500 ký tự mỗi ngôn ngữ)

```
<vi-VN>
- Phúc lợi bang: bang lên cấp mở thêm XP, Vàng khi thắng, lượt quay miễn phí, thẻ sự kiện.
- Rương bang mỗi ngày từ cấp 7: đủ thành viên chơi thì mở rương nhận Vàng, có cơ hội nhận Gem.
- Đấu với máy có thưởng (một nửa trận thường), ghép với máy sớm hơn khi chưa có đối thủ.
- Màn kết quả hiện thưởng bang và KN đã góp.
- App mở nhanh hơn. Sửa lỗi, cải thiện ổn định.
</vi-VN>
<en-US>
- Clan perks: clan levels unlock bonus XP, bonus Gold on wins, free wheel spins and event cards.
- Daily clan chest from level 7: when enough clanmates play, open it for Gold and a chance at Gems.
- Bot matches now pay half a casual match, and you meet a bot sooner when no opponent is found.
- The result screen shows your clan bonus and clan XP.
- Faster startup. Bug fixes and stability improvements.
</en-US>
```

## App Store — Ghi chú cho người duyệt

Thay phần `Changes in this version (1.0.33)` … (đến trước dòng `- Rewarded ads (unchanged since 1.0.31)`) bằng:

```
Changes in this version (1.0.35)
- Clan perks: clans now level up from their members' matches (clan XP, shown as "KN" in Vietnamese; capped at 100 per member per day). Each clan level unlocks fixed perks shown in the clan screen ("Phúc lợi bang" card and "Tất cả" list): bonus match XP, bonus Gold on wins, extra free Lucky Wheel spins and a higher event-card chance. No purchase is involved.
- Daily clan chest (clan level 7+): when enough members have played that day, each of them can open the chest once for Gold and a random chance of a few Gems. It is free, cannot be bought, and the prizes are virtual only with no real-money value.
- Bot matches: if no human opponent is found within about 15 seconds, the player is matched with a bot that is clearly labelled as a bot ("Đấu với bot"). Bot matches give no Elo and pay half the reward of a casual match.

Unchanged since 1.0.32
- Online plays (20 per day) are spent only on ranked matches; casual matches and private rooms are free.
- Lucky Wheel spins can be bought with Gems (5 Gems per spin). As required by Guideline 3.1.1, the odds of every slot are disclosed before purchase ("See odds" link in the purchase confirmation and Shop > Wheel, and the Odds button on the wheel). Prizes are virtual only, have no real-money value, and cannot be cashed out or transferred.
```
