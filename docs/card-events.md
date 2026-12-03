# Sự kiện thu thập thẻ (server)

Issue #173. PR 1: phần lõi server. PR 3: API và trang admin. Giao diện app là PR 4. DTO nằm ở `protocol/.../CardEventProtocol.kt`.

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

## Admin (PR 3)

Trang **Sự kiện thẻ** trong `/admin/` (`admin-card-events.js`). API dưới `/admin/api/card-events`, dùng cookie phiên admin; mọi thao tác ghi cần đúng `Origin` và `X-Admin-CSRF`, giống các trang admin khác. Lỗi trả `AdminError {code, message}`.

**Quyền**: Owner và Operator xem, tạo/sửa nháp, tải ảnh, xem trước, nhân bản, xem thống kê. Chỉ Owner phát hành và hủy. Support không vào được. Mỗi thay đổi ghi `admin_audit` (`CARD_EVENT_CREATE`, `_UPDATE`, `_IMAGE`, `_PUBLISH`, `_CANCEL`, `_CLONE`) kèm lý do và tóm tắt trước/sau (≤ 500 ký tự).

| Method | Path | Body → kết quả |
|---|---|---|
| GET | `/admin/api/card-events` | `CardEventAdminList` (mọi sự kiện, mới nhất trước) |
| POST | `/admin/api/card-events` | `CardEventDraftRequest{expectedVersion=0, reason, definition}` → `CardEventAdminView` (DRAFT, version 1) |
| GET | `/rewards` | `CardEventRewardCatalog{frames, titles}`: khung avatar và danh hiệu (có sẵn + do admin tạo) cho ô chọn của mốc |
| GET | `/{id}` | `CardEventAdminView` (có `editScope`, `images` theo khóa) |
| PUT | `/{id}` | `CardEventDraftRequest` → view |
| PUT | `/{id}/images/{key}` | `CardEventImageRequest{expectedVersion, reason, pngBase64}`; `key` là mã thẻ hoặc `banner` |
| GET | `/{id}/images/{key}` | PNG (kể cả nháp, chỉ admin) |
| GET | `/{id}/preview` | `CardEventPreview{problems, overlaps, dropPercent}` |
| POST | `/{id}/publish` · `/{id}/cancel` · `/{id}/clone` | `CardEventMutationRequest{expectedVersion, reason}` |
| GET | `/{id}/stats` | `CardEventStats` |

- **Phiên bản**: mọi thay đổi (kể cả thay ảnh) tăng `version`; gửi `expectedVersion` cũ → 409 `STALE_VERSION`. Phiên bản ảnh = version sự kiện sau khi tải, nên chỉ tăng và app luôn lấy ảnh mới qua `?v=`. `imageVersion`/`bannerVersion` trong definition do server ghi, giá trị client gửi bị bỏ qua.
- **Ảnh**: PNG ≤ 256 KiB, lưu nguyên tệp. Thẻ vuông 256–1024 px; banner tỉ lệ ~2:1, rộng 720–2160 px. Sai → 400 `CARD_EVENT_IMAGE_INVALID`. Bỏ thẻ khỏi nháp thì ảnh của thẻ đó bị xóa. Trang admin tải nhiều tệp một lần, khớp theo tên tệp (`noel26_snowman.png`, tệp đuôi `_banner` là banner).
- **Phạm vi sửa** (`editScope`): `FULL` với nháp và sự kiện đã lên lịch nhưng chưa bắt đầu; `SAFE` khi đang diễn ra hoặc chỉ nhận quà: chỉ đổi tên/mô tả sự kiện, tên thẻ, màu nhấn, ảnh và **kéo dài** kết thúc/hết hạn nhận quà; đổi gì khác → 409 `CARD_EVENT_LOCKED`. `NONE` khi đã kết thúc hoặc đã hủy.
- **Phát hành** (DRAFT → SCHEDULED): cần `CardEventRules.validate` sạch, đủ ảnh mọi thẻ + banner, khung trong mốc có trong danh mục khung avatar, danh hiệu có trong danh mục (danh hiệu có sẵn hoặc do admin tạo, bảng `managed_titles`), thời gian kết thúc chưa qua, và không trùng khoảng `[startsAt, claimEndsAt)` của sự kiện SCHEDULED khác. Thiếu → 409 `CARD_EVENT_NOT_READY` với từng lý do (tiếng Việt, ví dụ “Trùng thời gian với sự kiện đã lên lịch "Noel 2026" (20/12/2026 00:00 – 07/01/2027 00:00).”). Ràng buộc `EXCLUDE` của database vẫn là lớp chặn cuối (409 `CARD_EVENT_OVERLAP`). Sự kiện đã lên lịch khi sửa cũng phải luôn đạt các điều kiện này.
- **Hủy**: nháp hoặc sự kiện chưa kết thúc → CANCELLED; sự kiện biến mất khỏi app ngay, người chơi không đổi thẻ/nhận quà được nữa, quà đã nhận giữ nguyên.
- **Nhân bản**: chép definition và ảnh của bất kỳ sự kiện nào thành nháp mới (ví dụ dùng Noel năm nay làm mẫu năm sau).
- **Thống kê**: số người tham gia (đã nhận ít nhất 1 thẻ), phân bố số thẻ khác nhau, số lượt nhận mỗi mốc, số lần đổi, số lượt nhận thẻ theo nguồn, số người sở hữu và tổng số bản mỗi thẻ.
- Khung và danh hiệu của mốc chọn từ danh sách `/rewards` (“Không” = không thưởng). Mã đã lưu nhưng không còn trong danh sách vẫn được giữ và hiện “(không còn trong danh sách)”, kiểm tra phát hành sẽ báo lỗi.
- Form “Tạo sự kiện thẻ” điền sẵn mẫu Noel 2026 đã duyệt (20/12/2026 00:00 – 04/01/2027 00:00 giờ VN, thêm 3 ngày nhận quà, 8 thẻ, mốc 3/6/8). Thời gian nhập theo giờ Việt Nam (UTC+7).
- Test: `CardEventAdminPostgresTest` (Postgres), `e2e/tests/admin-card-events.spec.mjs` (`pnpm test:admin`). Ảnh chụp: `docs/design/card-events/admin/` (1440 px và 360 px).
- `PostgresCardEventRepository.schedule` đã bỏ; test dùng helper `schedule` trong `CardEventTestSupport.kt`.

## Còn lại

- Khung avatar do admin tạo đang được chuyển sang chỉ mở khóa khi người chơi sở hữu (phiên riêng, migration V94, hàm `grantAvatarFrame`). Trang admin chỉ kiểm tra khung tồn tại, không giả định khung mở khóa cho mọi người.
- PR 4: app hiển thị nhãn lịch sử ví cho `CARD_EVENT`; bản app cũ hiện nguồn này theo dạng mặc định.
