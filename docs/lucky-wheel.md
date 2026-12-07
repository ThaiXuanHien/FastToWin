# Vòng quay may mắn (#189)

Thiết kế: `docs/design/lucky-wheel/` (PR #190). Tài liệu này mô tả phía server (PR server của #189).

## Luật

- Mỗi ngày (00:00 giờ Việt Nam, cùng mốc điểm danh) mỗi người chơi có **1 lượt miễn phí** và tối đa **`adSpinsPerDay` lượt xem quảng cáo** (mặc định 3, admin chỉnh 0–10). Hạn mức quảng cáo vòng quay **tách riêng** với quảng cáo nhận lượt đấu online.
- Kết quả do **máy chủ quyết định** (`SecureRandom`, theo trọng số); app chỉ chạy hiệu ứng dừng đúng ô trả về.
- Gửi lại cùng `requestId` trả lại đúng kết quả cũ, không phát thưởng lần hai.
- Lượt quảng cáo đã xem nhưng chưa quay **hết hạn lúc 00:00** của ngày nhận.
- Ô khung/danh hiệu: món chưa có thì nhận món đó; mỗi món **đã có** đổi thành `duplicateGems` Gem (đề xuất 10). Khung/danh hiệu bị xoá khỏi danh mục cũng đổi sang Gem (có log).
- Vàng, Gem, XP, lượt chơi ghi sổ `wallet_transactions` với nguồn `LUCKY_WHEEL` và tính vào thu nhập kiếm được (`update_lifetime_earned_assets`).
- Không có bảo hiểm (pity): mỗi lượt độc lập, tỉ lệ hiển thị đúng tỉ lệ thật.

## Cấu hình

`LuckyWheelDefinition`: đúng 8 ô theo chiều kim đồng hồ từ đỉnh; `weight` tính theo phần vạn, tổng đúng 10 000.
Mỗi lần admin **xuất bản** tạo một phiên bản mới không sửa được (`lucky_wheel_configs`), có thể hẹn giờ áp dụng (tối đa 90 ngày tới).
Cấu hình đang chạy là phiên bản mới nhất đã tới giờ áp dụng. Chưa xuất bản phiên bản nào, hoặc phiên bản đang chạy có `enabled=false`, thì app ẩn vòng quay.

Bảng đề xuất (chủ dự án duyệt 04/12/2026):

| Ô | Loại | Số lượng | Trọng số |
|---|---|---|---|
| 1 | GOLD | 100 | 3600 |
| 2 | XP | 25 | 2000 |
| 3 | GEMS | 1 | 500 |
| 4 | PLAYS | 2 | 1500 |
| 5 | XP | 50 | 1200 |
| 6 | GOLD | 500 | 900 |
| 7 | GEMS | 5 | 150 |
| 8 | COSMETIC | khung + danh hiệu "May Mắn", trùng → 10 Gem/món | 150 |

Khung và danh hiệu "May Mắn" cần được tạo trong admin (đề xuất id `frame_lucky_wheel`, `title_lucky_wheel`) trước khi xuất bản.

## API người chơi (Bearer token, cả khách)

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/api/lucky-wheel` | `LuckyWheelStateResponse`: ô, lượt còn lại, lượt QC đã xem chưa quay, giờ reset, 20 lượt gần nhất |
| POST | `/api/lucky-wheel/spins` | `{requestId, source: FREE\|AD}` → `LuckyWheelSpinResponse`. Lỗi 409: `LUCKY_WHEEL_UNAVAILABLE`, `LUCKY_WHEEL_NO_FREE_SPIN`, `LUCKY_WHEEL_NO_AD_SPIN`, `CONFLICT` |

Quảng cáo: `POST /api/rewarded-ads/sessions` thêm `purpose: LUCKY_WHEEL` (mặc định `PLAY_QUOTA` cho app cũ). Cùng ad unit, không cần sửa AdMob console.
Hết lượt quảng cáo hôm nay hoặc vòng quay đang tắt → 409 `LUCKY_WHEEL_AD_LIMIT`. SSV hợp lệ của phiên `LUCKY_WHEEL` cộng 1 lượt quay (`lucky_wheel_ad_credits`),
không cộng lượt đấu và không dùng được làm bằng chứng nhận lượt đấu.

## API admin (cookie + Origin + `X-Admin-CSRF` khi ghi)

| Method | Đường dẫn | Quyền |
|---|---|---|
| GET | `/admin/api/lucky-wheel` | Owner, Operator: cấu hình đang chạy, đã hẹn giờ, lịch sử 20 phiên bản, danh mục khung/danh hiệu |
| POST | `/admin/api/lucky-wheel/validate` | Owner, Operator: kiểm tra cấu hình nháp, trả danh sách lỗi |
| POST | `/admin/api/lucky-wheel/publish` | **Owner**: `{definition, effectiveFromEpochMillis?, expectedLatestVersion, reason}`; ghi audit `LUCKY_WHEEL_PUBLISH` |
| GET | `/admin/api/lucky-wheel/stats?days=14` | Owner, Operator: theo ngày — người chơi, lượt miễn phí/QC, lượt QC đã xem, tổng thưởng, số lần trúng ô khung, đếm theo ô |

## Trang admin web

Menu **Vòng quay may mắn** (Owner, Operator; Support không thấy) — `server/src/main/resources/admin/admin-lucky-wheel.js`:
- **Đang áp dụng**: phiên bản, bật/tắt, số lượt QC/ngày, người xuất bản, lý do và bảng 8 ô với tỉ lệ. Khung/danh hiệu không còn trong danh mục được cảnh báo.
- **Đã hẹn giờ**, **Thống kê 14 ngày** (tổng + bảng theo ngày), **Lịch sử phiên bản**.
- **Sửa và xuất bản** (chỉ Owner): điền sẵn cấu hình đang chạy, hoặc bảng đã duyệt nếu chưa có; tỉ lệ nhập theo %, hiện tổng ngay khi gõ;
  nút Kiểm tra gọi `/validate`; hẹn giờ tuỳ chọn; bắt buộc lý do. Người khác vừa xuất bản → báo và cho tải lại.

Ảnh: `docs/design/lucky-wheel/admin/` (390 và 1440 px).

## Migration

`V97__lucky_wheel.sql` (V96 đã dùng ở nhánh mời bạn bè #187). Nhánh nào merge sau phải đổi số cho tăng dần, vì Flyway không cho chạy migration số nhỏ hơn bản đã áp dụng.
