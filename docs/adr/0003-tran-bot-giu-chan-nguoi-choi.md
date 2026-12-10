# ADR 0003: Gặp đối thủ máy sớm hơn và trận với máy có thưởng

- **Trạng thái:** Đã duyệt 10/12/2026 (chủ dự án): 15 giây, thưởng 50%, thẻ theo tỉ lệ trận thua.
- **Ngày:** 10/12/2026
- **Liên quan:** #221 (trần tiếp nhận), #173 (sự kiện thẻ Noel), #213/#214 (giới hạn 20 trận có thưởng mỗi ngày)

## Tóm tắt cho chủ dự án

Game đang ít người chơi. Người mới bấm tìm trận thường không gặp ai, phải chờ **2 phút** mới được ghép với đối
thủ máy, và đánh xong ván đó **không được gì**: không Vàng, không XP, không tiến độ nhiệm vụ, từ 20/12 cũng không có
thẻ Noel. Nhiều người bỏ game ngay ở bước này.

Đề xuất hai thay đổi. Phần chính nằm ở server; app cần sửa nhỏ để hiện đúng thưởng:

- **A.** Chờ đối thủ máy **15 giây** thay vì 120 giây. Con số này đổi được bằng biến môi trường, nên khi game đông
  người thì tăng lại mà không phải sửa code.
- **B.** Trận với máy **có thưởng một nửa trận thường**, tính vào giới hạn 20 trận có thưởng mỗi ngày, **có tiến
  độ nhiệm vụ** và **có cơ hội rơi thẻ sự kiện**. Trận với máy **không** tính Elo, bảng xếp hạng, thành tích thắng,
  đua top bang, cúp bang và tiến độ mời bạn, để không ai cày được thứ hạng bằng cách đánh máy.

Trận với máy vẫn hiện nhãn **"Đấu với bot"** như hiện nay, không giả làm người thật.

App hiện ghi trận với máy là "không có thưởng" và ẩn phần thưởng ở màn kết quả. Vì vậy cần sửa câu chữ và hiện
thưởng trong bản app kế tiếp (1.0.35, đi cùng Baseline Profile #237). Server bật trước cũng được: người chơi vẫn nhận
thưởng, chỉ là app cũ chưa hiện ra ở màn kết quả.

Công khoảng **1 ngày** cho server và test, cộng khoảng nửa ngày cho app. Có thể lên trước Noel.

## Bối cảnh: hiện tại server làm gì

- `GameEngine.startBotMatch` ghép đối thủ máy khi người chơi đã chờ `BOT_MATCH_WAIT_MILLIS = 120_000` và không có
  ai phù hợp để đấu. Phòng có tiền tố `bot-room-` và chỉ nằm trong bộ nhớ. Trận luôn là trận thường, kể cả khi
  người chơi đang tìm trận xếp hạng, nên không trừ lượt xếp hạng.
- `Room.takeCompletedMatch()` trả `null` cho mọi phòng có bot, nên trận không được lưu và không có thưởng.
  `snapshot()` cũng bỏ `rewardBreakdowns` và `eventRewards` khi có bot.
- App đã có nhãn riêng cho trận với máy (`TextKey.BotMatch`, `BotMatchRules`). Sau trận máy, app bỏ qua bước tải lại
  hồ sơ (`GameController`, dòng có `!message.game.isBotMatch`).
- Lưu trận thường (`PostgresMatchResultRepository.save`) ghi `matches`, `match_players`, `match_events`, Elo,
  `player_stats` (thắng, số trận, Vàng, XP), thành tích, nhiệm vụ, cúp bang, thẻ sự kiện, tiến độ mời bạn.
- Giới hạn 20 trận thường có thưởng mỗi ngày được đếm bằng số dòng `wallet_transactions` nguồn `MATCH` trong ngày
  (`PlayQuota`).

## Quyết định

### A. Thời gian chờ đối thủ máy

- `BOT_MATCH_WAIT_MILLIS` thành cấu hình `FASTTOWIN_BOT_MATCH_WAIT_SECONDS`, mặc định **15**, giới hạn 5–300.
  Đọc lúc server khởi động. Muốn đổi thì sửa biến trên Railway; Railway tự khởi động lại server.
- Giữ nguyên quy tắc đang có: nếu trong lúc chờ có người phù hợp thì ghép người trước, kể cả khi đã quá 15 giây.
- Ảnh hưởng phụ: hai người bấm tìm trận cách nhau hơn 15 giây sẽ mỗi người gặp máy, chứ không gặp nhau. Khi còn ít
  người thì chấp nhận được; khi đông thì tăng con số này lên.

### B. Trận với máy có thưởng

**Thưởng:** bằng **50%** thưởng trận thường, làm tròn xuống:

| Kết quả | Trận thường | Trận với máy |
| --- | --- | --- |
| Thắng | 80 Vàng, 24 XP | 40 Vàng, 12 XP |
| Hoà | 40 Vàng, 16 XP | 20 Vàng, 8 XP |
| Thua | 20 Vàng, 8 XP | 10 Vàng, 4 XP |

- **Không** nhân sự kiện thưởng (x2 Vàng/XP) và **không** cộng thưởng bang. Chủ ý để trận người thật luôn đáng chơi
  hơn.
- Bỏ trận giữa chừng thì không có thưởng, như trận thường.
- **Tính vào giới hạn 20 trận có thưởng mỗi ngày.** Từ trận thứ 21, trận với máy vẫn chơi được nhưng không có thưởng,
  như trận thường.

**Được tính:** tiến độ nhiệm vụ (chơi, thắng, số đúng, như trận thường), XP để lên cấp, thành tích theo cấp hoặc
Vàng tích luỹ (mở theo tổng XP và Vàng), và **thẻ sự kiện**.

**Thẻ sự kiện:** trận với máy luôn dùng tỉ lệ rơi của **trận thua** (Noel: 50%), kể cả khi thắng. Trận người thật
vẫn là cách nhanh nhất để săn thẻ.

**Không được tính:** Elo, `player_stats.wins`/số trận (nguồn của bảng xếp hạng và thành tích thắng), lịch sử trận,
cúp bang, điểm đua top bang, tiến độ mời bạn (`player_referrals` cần trận với người thật), và thống kê admin.

**Cách lưu:**

- `CompletedMatch` thêm trường `botMatch: Boolean`. `takeCompletedMatch()` không bỏ qua phòng có bot nữa. Danh sách
  người chơi vốn đã chỉ gồm người có phiên đăng nhập (bot không có phiên), nên bot tự bị loại.
- Migration **V103**: `matches.bot_match BOOLEAN NOT NULL DEFAULT FALSE`.
- `save()` với trận máy: ghi `matches` (`bot_match = true`, chống ghi trùng bằng `ON CONFLICT` như cũ), giao dịch ví
  `MATCH` của người chơi (nên giới hạn ngày đếm đúng), cộng Vàng và XP vào `player_stats` (không đụng thắng/số trận),
  thành tích theo cấp, nhiệm vụ, thẻ sự kiện. Bỏ qua `match_players`, `match_events`, Elo, thống kê thắng, cúp bang,
  mời bạn.
- Thưởng, quyết định hết hạn mức trong ngày và tỉ lệ thẻ được chốt **lúc bắt đầu trận**, giống trận thường. Trận máy
  giờ đọc số trận có thưởng hôm nay khi bắt đầu.
- `snapshot()` trả `rewardBreakdowns` cho trận máy, để màn kết quả hiện số Vàng/XP nhận được.
- Bảo đảm "chốt đúng một lần" (#219) giữ nguyên: dùng cùng `settleCompletedMatch`. Riêng phòng máy chỉ nằm trong bộ
  nhớ, nên nếu server khởi động lại giữa trận máy thì trận đó mất, như hiện nay.

### Phần app (bản 1.0.35)

- Câu `TextKey.BotMatchRules`:
  - vi: "Trận luyện tập với máy: không tính Elo, nhận một nửa thưởng trận thường."
  - en: "Practice match against a bot: no Elo, half the casual reward."
- `ResultScreen`: hiện phần thưởng cho trận máy (bỏ điều kiện `!state.isBotMatch` ở `showRewards`, ở dòng báo hết
  lượt thưởng trong ngày và ở dòng báo đây là trận cuối có thưởng).
- `GameController`: tải lại hồ sơ sau trận máy như trận thường, để số Vàng ở góc màn hình cập nhật ngay.
- Vẫn ẩn "Đấu lại" và "Kết bạn" với máy, như hiện nay.
- Cập nhật screenshot test của màn kết quả trận máy.

**App cũ (1.0.34 trở về trước):** server chạy được với mọi bản app đang có. Người chơi vẫn được cộng thưởng, nhưng màn
kết quả vẫn ghi "không có thưởng" và không hiện số Vàng. Số Vàng ở góc màn hình chỉ cập nhật ở lần tải hồ sơ sau. Vì
vậy nên bật server cùng lúc hoặc ngay sau khi 1.0.35 được duyệt; hoặc bật trước cũng được, coi như món quà bất ngờ.

## Các phương án đã cân nhắc

| Phương án | Lý do chưa chọn |
| --- | --- |
| Giả bot thành người thật (tên, avatar ngẫu nhiên) | Dễ bị lộ (phản xạ đều, không chat), mất lòng tin; rủi ro với chính sách store. |
| Trận máy thưởng 100% và tính Elo | Cày Elo và bảng xếp hạng bằng cách đánh máy; trận người thật mất ý nghĩa. |
| Đấu với bản ghi ván thật của người khác ("bóng ma") | Tốt nhất về lâu dài nhưng công lớn (ghi và phát lại ván, cần app mới). Để sau. |
| Hiện "X người đang online" và cho luyện tập trong lúc chờ | Cần app mới; nên làm ở bản app sau, bổ sung cho A + B. |
| Chỉ rút thời gian chờ, không cho thưởng | Ván máy vẫn "vô ích", người chơi vẫn bỏ sau vài ván. |

## Các quyết định cần chủ dự án chọn

1. **Thời gian chờ mặc định:** 15 giây (đề xuất), hay 10 / 20 / 30 giây?
2. **Mức thưởng trận máy:** 50% (đề xuất), hay 100% / 30%?
3. **Thẻ sự kiện ở trận máy:** luôn theo tỉ lệ trận thua 50% (đề xuất), hay như trận thường (thắng 100%), hay không
   có thẻ?

## Kiểm thử và nghiệm thu

- Test engine: người chơi chờ đúng thời gian cấu hình thì gặp máy. Có người phù hợp thì ghép người trước. Biến môi
  trường ngoài 5–300 thì server không khởi động.
- Test Postgres:
  - trận máy cộng đúng 50% Vàng/XP;
  - trận máy tính vào giới hạn 20 trận, trận thứ 21 không có thưởng;
  - nhiệm vụ "chơi trận thường" tăng;
  - thẻ rơi theo tỉ lệ trận thua;
  - không đổi Elo, số trận thắng, `match_players`, cúp bang, tiến độ mời bạn;
  - lưu lại cùng trận (chốt lại) không cộng hai lần.
- `:server:test` toàn bộ xanh.
- Trên máy thật: tìm trận một mình thì sau khoảng 15 giây gặp máy. Với app mới: đánh xong thấy Vàng/XP ở màn kết
  quả, số Vàng ở góc màn hình cập nhật ngay. Với app cũ: thưởng vẫn được cộng, hiện ra khi tải lại hồ sơ.

## Hệ quả

- **Tốt:** người mới có ván đầu tiên trong khoảng 15 giây, và ván đó có thưởng, nhiệm vụ, thẻ Noel. Không tốn thêm
  tiền. Phần A không cần cập nhật app.
- **Xấu:** cần theo dõi phân phối Vàng sau khi bật. Trần 20 trận có thưởng mỗi ngày đã giới hạn tổng. Có thêm một
  loại trận để nhớ khi viết code thống kê sau này (cột `bot_match`).
- **Rollback:** deploy lại server cũ; cột `bot_match` để lại không ảnh hưởng.
