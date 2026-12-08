# Kế hoạch đưa lên prod: lượt xếp hạng, gói Gem mới, mua lượt vòng quay (#214)

PR thiết kế #213, PR code #214, migration V101. **Chưa deploy.** Mọi bước đụng prod cần chủ dự án duyệt.

## Thay đổi so với prod

| Phần | Trước | Sau |
|---|---|---|
| Lượt chơi/ngày | 10, mọi trận online trừ lượt | 20, chỉ đấu **xếp hạng** trừ lượt; đấu thường và phòng miễn phí |
| Thưởng đấu thường | Mọi trận | 20 trận đầu mỗi ngày (giờ VN) có Vàng/XP; sau đó +0 nhưng vẫn tính nhiệm vụ, thành tích |
| Gói Gem → lượt | `plays_5` 20 Gem, `plays_15` 50 Gem | `plays_5_g10` 10, `plays_15_g30` 30, `plays_30_g60` 60. Server vẫn nhận 2 mã cũ cho app 1.0.30/1.0.31 |
| Vòng quay | Không mua được lượt | Mua lượt 5 Gem/lượt, không giới hạn; thứ tự dùng: miễn phí → quảng cáo → đã mua |

Server và web deploy cùng lúc; web có giao diện mới ngay. App Android/iOS cần bản 1.0.32.

## Migration V101 (cộng thêm, không xoá dữ liệu)

- Bảng mới `lucky_wheel_spin_balances` (số lượt đã mua theo người chơi).
- Đổi CHECK `lucky_wheel_spins.source` thêm `BOUGHT`. Postgres kiểm lại toàn bộ dòng cũ; bảng mới có từ 07/12 nên nhỏ.
- Index `wallet_transactions (user_id, created_at) WHERE source_type = 'MATCH'` để đếm trận có thưởng. Flyway chạy trong transaction nên **không** dùng `CONCURRENTLY`: bảng bị khoá ghi trong lúc tạo index.
  - Trước khi deploy, đếm số dòng MATCH (chỉ đọc): `SELECT count(*) FROM wallet_transactions WHERE source_type = 'MATCH';`
  - Dưới vài trăm nghìn dòng: vài giây, deploy bình thường. Lớn hơn nhiều: cân nhắc bật bảo trì ngắn.

## Tương thích với app cũ (1.0.31 trên store)

`ProtocolJson` có `ignoreUnknownKeys`, nên các trường mới (`casualRewardedMatches`, `boughtSpins`, `lastDailyReward`, …) không làm app cũ lỗi.

| Tình huống trên app cũ | Kết quả |
|---|---|
| Xem lượt | Thấy x/20 (server gửi). Chữ vẫn nói đấu thường tốn lượt — chỉ sai chữ, server không trừ |
| Hết 20 lượt xếp hạng | App cũ tự chặn cả đấu thường/tạo phòng (kiểm tra ở máy). Phải cập nhật 1.0.32 mới chơi thường tiếp. Chấp nhận được vì lượt đã tăng gấp đôi |
| Đổi Gem lấy lượt | Dùng mã cũ, giá cũ (20/50 Gem) — server vẫn nhận |
| Vòng quay | Không mua được; lượt đã mua (từ web/app mới) không dùng được trên app cũ; lịch sử hiện như lượt quảng cáo |
| Trận thường thứ 21+ | Ô thưởng hiện +0, không có thẻ giải thích |

**App mới cần server mới** (mã gói mới, `POST /api/lucky-wheel/purchases`). Vì vậy: deploy server trước, rồi mới gửi 1.0.32 lên store.

## Thứ tự thực hiện

1. Chủ dự án merge #213 (design) rồi #214 vào `master`, CI master xanh.
2. Kiểm tra mốc rollback hiện tại trên Railway và đếm dòng MATCH như trên. Đã kiểm 08/12: server `1eea9eaf` (07/12 19:57), web `6d84d1ec` (07/12 21:18, trang quyền riêng tư #211); Flyway đang ở V100; `wallet_transactions` có 72 dòng (20 dòng MATCH, 88 kB), `lucky_wheel_spins` 3 dòng → V101 chạy tức thì, không cần bảo trì.
3. Đóng gói từ worktree tách riêng ở commit master đã merge:
   `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\prepare-railway.ps1`
   (chạy đủ `:server:test` với Postgres test local; reset DB test trước).
4. **Chủ dự án duyệt deploy.** Rồi:
   `railway up .artifacts/railway/<release>/server --service server --path-as-root --no-gitignore`
   `railway up .artifacts/railway/<release>/web --service web --path-as-root --no-gitignore`
5. Kiểm tra sau deploy:
   - Log server: Flyway áp V101 không lỗi; thời gian tạo index.
   - `/health`, `/status`, `/`, `/lucky-wheel` trả 200; `/api/lucky-wheel` trả 401 khi chưa đăng nhập; `POST /api/lucky-wheel/purchases` không token trả 401.
   - Trên web bằng tài khoản test nội bộ: Home hiện "Miễn phí" ở đấu thường và "1 lượt · còn x/20" ở xếp hạng; Cửa hàng › Lượt có 3 gói mới; Cửa hàng › Vòng quay mua 1 lượt trừ 5 Gem và số lượt đã mua tăng; quay dùng đúng thứ tự.
   - Một trận đấu thường không trừ lượt; một trận xếp hạng trừ 1.
6. Build 1.0.32 (Android + iOS) từ master, gửi store. Ghi chú cho người duyệt: **bỏ câu "spins cannot be bought"**, thêm: lượt quay mua bằng Gem (tiền tệ trong game), tỉ lệ hiện ở "Xem tỉ lệ" trước khi mua.

## Rollback

- Redeploy server và web về mốc ở bước 2. V101 chỉ thêm nên server cũ vẫn chạy với DB mới.
- Sau rollback, lượt quay đã mua vẫn nằm trong `lucky_wheel_spin_balances` (Gem đã trừ) nhưng server cũ không dùng được; deploy lại bản mới thì lượt quay quay về. Nếu không deploy lại, cần bồi Gem: `bought_spins × 5` cho từng người.
- Gói Gem mới đã mua: lượt nằm trong lượt tích luỹ như cũ, không mất.
- Không có backfill dữ liệu nào cần hoàn tác.
