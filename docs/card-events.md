# Sự kiện thu thập thẻ

Issue #173. PR 1: phần lõi server. PR 3: admin web. PR 4: giao diện app (mục "App" bên dưới). DTO nằm ở `protocol/.../CardEventProtocol.kt`.

## Luật

- Chỉ một sự kiện ở trạng thái `SCHEDULED` trong một khoảng `[startsAt, claimEndsAt)`. Database chặn trùng bằng ràng buộc `EXCLUDE`.
- **Giai đoạn**: `UPCOMING` trước `startsAt`; `ACTIVE` trong `[startsAt, endsAt)`, thẻ rơi trong giai đoạn này; `CLAIM_ONLY` trong `[endsAt, claimEndsAt)`, chỉ đổi thẻ và nhận quà; sau đó là `ENDED`, sự kiện không còn hiển thị.
- **Rơi thẻ khi chốt trận**: chạy trong giao dịch `PostgresMatchResultRepository.save`, chỉ cho trận thuộc `drops.matchTypes`, không phải trận đấu giải (`CompletedMatch.tournamentMatch`), người chơi không chủ động rời. Thắng, hòa, thua mỗi kết quả có tỉ lệ riêng. Trận bot và luyện tập không được ghi kết quả nên cũng không rơi thẻ.
- **Rơi thẻ khi điểm danh**: chạy trong giao dịch `claimDailyCheckIn`, tặng `drops.checkInCards` thẻ.
- **Chống trùng và tất định**: kết quả ngẫu nhiên lấy từ SHA-256 của `(nguồn, sự kiện, trận hoặc ngày, người chơi)`. Mỗi lần nhận thẻ có khóa duy nhất `(sự kiện, người chơi, nguồn, mã nguồn, ô)`, nên chạy lại khi lỗi mạng hay restart không cộng thêm thẻ.
- **Cô lập lỗi**: phần rơi thẻ chạy trong savepoint. Nếu nó lỗi thì chỉ bỏ qua thẻ, kết quả trận và quà điểm danh vẫn được lưu.
- **Đổi thẻ trùng**: tốn `exchange.cost` bản thừa. Người chơi chọn bản thừa trong `consume` (tổng đúng `cost`, mỗi thẻ vẫn giữ ít nhất 1 bản, mã không trùng; sai thì `CARD_EXCHANGE_NOT_ENOUGH`). `consume` rỗng (app cũ) thì server tự chọn: thẻ có nhiều bản nhất, rồi thẻ thường hơn. Đổi ra một thẻ còn thiếu theo tỉ lệ rơi, không bao giờ ra độ hiếm trong `exchange.excludedRarities` (mặc định là cực hiếm). Cùng `requestId` thì trả lại đúng kết quả cũ.
- **Chủ đề**: `themeVi`/`themeEn` (tùy chọn, tối đa 16 ký tự, ví dụ "Noel") là từ ngắn app chèn vào câu chữ ("Sự kiện Noel", "Nhận thẻ Noel!", "ĐỦ BỘ NOEL!"). Để trống thì app dùng câu chung ("Sự kiện thẻ", "Nhận thẻ mới!").
- **Nhận mốc**: điều kiện là số thẻ khác nhau ≥ `distinctCards`, mỗi mốc nhận một lần. Ví được cộng qua `wallet_transactions` với `source_type='CARD_EVENT'` (được tính vào bảng xếp hạng tài sản kiếm được). Khung và danh hiệu được ghi vào `player_cosmetics`.

## API người chơi (Bearer token)

| Method | Path | Ghi chú |
|---|---|---|
| GET | `/api/card-events/current` | `CardEventCurrentResponse`; `event` null khi không có sự kiện. `recentGrants` gồm tối đa 20 lần nhận thẻ gần nhất (nguồn `MATCH` có `sourceId` là mã trận) để app chạy hiệu ứng lật thẻ. |
| POST | `/api/card-events/{id}/exchange` | `{requestId, consume?: [{code, quantity}]}` → `CardEventExchangeResponse` |
| POST | `/api/card-events/{id}/milestones/{distinctCards}/claim` | `{requestId}` → `CardEventClaimResponse` |
| GET | `/api/card-events/{id}/images/{key}?v={version}` | PNG công khai (`key` là mã thẻ hoặc `banner`). Đúng `v` thì cache 1 năm, `immutable`. |

Mã lỗi (`CardEventApiError`): `UNAUTHORIZED`, `INVALID_REQUEST`, `NOT_FOUND`, `CARD_EVENT_CLOSED`, `CARD_EXCHANGE_NOTHING_MISSING`, `CARD_EXCHANGE_NOT_ENOUGH`, `CARD_MILESTONE_LOCKED`, `CONFLICT` (một `requestId` dùng cho mốc khác), `BALANCE_OVERFLOW`, `STORAGE_UNAVAILABLE`.

## App (PR 4)

- `CardEventApiClient` + `CardEventController` (shared). Chỉ tài khoản đăng nhập (không phải khách) mới đọc sự kiện. App chỉ hiện sự kiện ở giai đoạn `ACTIVE` và `CLAIM_ONLY` (`UPCOMING` bị ẩn).
- **Trang chủ**: banner thay bong bóng của Tia khi có sự kiện; nút "Sự kiện" có dấu "!" đỏ khi có mốc chờ nhận. Chạm banner mở `/card-event`.
- **Màn sự kiện** (`/card-event`): banner + đếm ngược theo giờ server, bộ sưu tập với thanh mốc, lưới 2/3/4 cột, đổi thẻ trùng (người chơi chọn bản thừa, gửi `consume`), quà mốc, luật chơi và tỉ lệ rơi.
- **Lật thẻ** chỉ chạy ngay sau sự kiện tương ứng: kết thúc trận thường/hạng (không phải đấu giải, bot hay bỏ trận), vừa điểm danh, vừa đổi thẻ. App đọc `/current` (thử lại sau 1,2 s và 2,5 s vì server ghi thẻ khi lưu trận) và lọc `recentGrants` theo nguồn và mã nguồn. Khóa đã lật (`tài khoản|sự kiện|nguồn|mã nguồn|thẻ`, giữ 80 khóa gần nhất) lưu trong `AppPreferences.seenCardGrants` nên mở lại app không lật lại.
- **Điểm danh**: khi sự kiện `ACTIVE` có `checkInCards > 0`, sheet điểm danh có dòng "Sự kiện Noel · +1 thẻ" và "+1 [thẻ]" trên nút; sau khi nhận, lớp lật thẻ "Quà điểm danh" (kèm vàng/XP/gem) thay hộp quà điểm danh thường.
- **Kết quả trận**: ô "Thẻ Noel · bộ sưu tập" dưới phần thưởng; trận không rơi thẻ thì ô báo nhẹ.
- **Lịch sử ví**: nguồn `CARD_EVENT` hiện "Sự kiện thẻ".
- **Ngôn ngữ**: app hiện chỉ có tiếng Việt và tiếng Anh (`AppLanguage`), mọi chuỗi mới có đủ hai bản.
- **Tên khung/danh hiệu**: đến khi app đọc catalog danh hiệu của #175, tên được suy từ mã (`title_noel_2026` → "Noel 2026").

### Thông báo đẩy khi sự kiện bắt đầu/kết thúc (chưa làm)

Cần thêm ở server, không làm trong PR 4:

1. Một tác vụ định kỳ (hoặc hẹn giờ theo `startsAt`, `endsAt - 24h`, `claimEndsAt - 24h`) gửi push qua kênh FCM/APNs hiện có, ghi lại đã gửi để không gửi trùng khi restart.
2. Loại thông báo mới (ví dụ `CARD_EVENT_STARTED`, `CARD_EVENT_ENDING`) trong danh mục cài đặt thông báo để người chơi tắt được; nội dung vi/en lấy từ `nameVi/nameEn` + `themeVi/themeEn`.
3. Payload mở route `/card-event` (app đã có route này, chạm thông báo là vào màn sự kiện).
4. Admin (PR 3) có ô bật/tắt push cho từng sự kiện nếu chủ dự án muốn.

## Còn lại

- PR 2: danh hiệu do admin tạo. Mốc có `titleId` mới chỉ hiển thị đúng tên khi app có catalog danh hiệu từ server.
- PR 3: admin tạo nháp, tải hình, xem trước, phát hành hoặc hủy, thống kê. Hiện chỉ có `PostgresCardEventRepository.schedule` dùng cho test và nạp dữ liệu.
- Admin (PR 3) cần thêm ô nhập `themeVi`/`themeEn` vào form sự kiện.
- Khi #175 merge: app đọc tên danh hiệu từ `/api/titles` thay cho tên suy từ mã.
