# Sự kiện thu thập thẻ (server)

Issue #173, PR 1: phần lõi server. Admin web (PR 3) và giao diện app (PR 4) làm sau. DTO nằm ở `protocol/.../CardEventProtocol.kt`.

## Luật

- Chỉ một sự kiện ở trạng thái `SCHEDULED` trong một khoảng `[startsAt, claimEndsAt)`. Database chặn trùng bằng ràng buộc `EXCLUDE`.
- **Giai đoạn**: `UPCOMING` trước `startsAt`; `ACTIVE` trong `[startsAt, endsAt)`, thẻ rơi trong giai đoạn này; `CLAIM_ONLY` trong `[endsAt, claimEndsAt)`, chỉ đổi thẻ và nhận quà; sau đó là `ENDED`, sự kiện không còn hiển thị.
- **Rơi thẻ khi chốt trận**: chạy trong giao dịch `PostgresMatchResultRepository.save`, chỉ cho trận thuộc `drops.matchTypes`, không phải trận đấu giải (`CompletedMatch.tournamentMatch`), người chơi không chủ động rời. Thắng, hòa, thua mỗi kết quả có tỉ lệ riêng. Trận bot và luyện tập không được ghi kết quả nên cũng không rơi thẻ.
- **Rơi thẻ khi điểm danh**: chạy trong giao dịch `claimDailyCheckIn`, tặng `drops.checkInCards` thẻ.
- **Chống trùng và tất định**: kết quả ngẫu nhiên lấy từ SHA-256 của `(nguồn, sự kiện, trận hoặc ngày, người chơi)`. Mỗi lần nhận thẻ có khóa duy nhất `(sự kiện, người chơi, nguồn, mã nguồn, ô)`, nên chạy lại khi lỗi mạng hay restart không cộng thêm thẻ.
- **Cô lập lỗi**: phần rơi thẻ chạy trong savepoint. Nếu nó lỗi thì chỉ bỏ qua thẻ, kết quả trận và quà điểm danh vẫn được lưu.
- **Đổi thẻ trùng**: tốn `exchange.cost` bản thừa, ưu tiên thẻ có nhiều bản nhất, rồi thẻ thường hơn. Đổi ra một thẻ còn thiếu theo tỉ lệ rơi, không bao giờ ra độ hiếm trong `exchange.excludedRarities` (mặc định là cực hiếm). Cùng `requestId` thì trả lại đúng kết quả cũ.
- **Nhận mốc**: điều kiện là số thẻ khác nhau ≥ `distinctCards`, mỗi mốc nhận một lần. Ví được cộng qua `wallet_transactions` với `source_type='CARD_EVENT'` (được tính vào bảng xếp hạng tài sản kiếm được). Khung và danh hiệu được ghi vào `player_cosmetics`.

## API người chơi (Bearer token)

| Method | Path | Ghi chú |
|---|---|---|
| GET | `/api/card-events/current` | `CardEventCurrentResponse`; `event` null khi không có sự kiện. `recentGrants` gồm tối đa 20 lần nhận thẻ gần nhất (nguồn `MATCH` có `sourceId` là mã trận) để app chạy hiệu ứng lật thẻ. |
| POST | `/api/card-events/{id}/exchange` | `{requestId}` → `CardEventExchangeResponse` |
| POST | `/api/card-events/{id}/milestones/{distinctCards}/claim` | `{requestId}` → `CardEventClaimResponse` |
| GET | `/api/card-events/{id}/images/{key}?v={version}` | PNG công khai (`key` là mã thẻ hoặc `banner`). Đúng `v` thì cache 1 năm, `immutable`. |

Mã lỗi (`CardEventApiError`): `UNAUTHORIZED`, `INVALID_REQUEST`, `NOT_FOUND`, `CARD_EVENT_CLOSED`, `CARD_EXCHANGE_NOTHING_MISSING`, `CARD_EXCHANGE_NOT_ENOUGH`, `CARD_MILESTONE_LOCKED`, `CONFLICT` (một `requestId` dùng cho mốc khác), `BALANCE_OVERFLOW`, `STORAGE_UNAVAILABLE`.

## Còn lại

- PR 2: danh hiệu do admin tạo. Mốc có `titleId` mới chỉ hiển thị đúng tên khi app có catalog danh hiệu từ server.
- PR 3: admin tạo nháp, tải hình, xem trước, phát hành hoặc hủy, thống kê. Hiện chỉ có `PostgresCardEventRepository.schedule` dùng cho test và nạp dữ liệu.
- PR 4: app hiển thị nhãn lịch sử ví cho `CARD_EVENT`; bản app cũ hiện nguồn này theo dạng mặc định.
