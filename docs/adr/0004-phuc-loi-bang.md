# ADR 0004: Phúc lợi bang: vào bang thì lên cấp nhanh hơn và may mắn hơn

- **Trạng thái:** Cơ chế đã duyệt 10/12/2026 (chủ dự án) theo các đề xuất; buff "Ngày may mắn" để sau. Thiết kế đã duyệt 10/12/2026; đã code (server, migration V104, app).
- **Ngày:** 10/12/2026
- **Liên quan:** ADR 0003 (trận máy có thưởng), #189 (vòng quay may mắn), #173 (sự kiện thẻ), #193–#198 (nhiệm vụ)

## Tóm tắt cho chủ dự án

Hiện vào bang gần như không có lợi gì riêng: bang cấp 5 được +5% Vàng khi thắng, cấp 10 được +10%, chỉ vậy. Bang
lên cấp **chỉ nhờ quyên góp**: lên cấp 5 cần quyên tổng 70.000 Vàng, lên cấp 10 cần 270.000 Vàng. Với lượng người
chơi hiện tại, gần như không bang nào lên nổi cấp 5.

Đề xuất ba thay đổi:

1. **Bang lớn lên nhờ thành viên chơi game**, không chỉ nhờ quyên góp. Mỗi trận có thưởng của thành viên cộng
   kinh nghiệm cho bang (có giới hạn mỗi ngày).
2. **"Phúc lợi bang"**: thành viên nhận thêm XP, thêm Vàng khi thắng, thêm lượt quay may mắn và tăng cơ hội rơi
   thẻ sự kiện. Phúc lợi mở dần theo cấp bang và hiện rõ trong màn bang.
3. **"Rương bang" mỗi ngày**: khi đủ số thành viên chơi trong ngày, ai đã chơi đều mở được rương. Rương có Vàng,
   có cơ hội ra Gem. Đây là lý do để rủ nhau vào chơi mỗi ngày.

Công ước tính **3 ngày** (server, app, test), kèm một bảng thiết kế giao diện để duyệt trước. Đi cùng bản app sau
1.0.35. Nếu muốn có trong 1.0.35 thì 1.0.35 phải chờ thêm khoảng 3 ngày.

## Bối cảnh: hiện tại

- `ClanProgression`: cấp tối đa 50. Từ cấp L lên L+1 cần `1.000 + (L−1) × 500` kinh nghiệm bang. Tổng kinh nghiệm
  để tới cấp 2 / 3 / 5 / 7 / 10 / 15 / 20 lần lượt là 1.000 / 2.500 / 7.000 / 13.500 / 27.000 / 59.500 / 104.500.
- Kinh nghiệm bang chỉ đến từ quyên góp: 100 Vàng = 10 kinh nghiệm, 1 Gem = 10 kinh nghiệm.
- Phúc lợi hiện có: `RewardEconomy.clanBonus`, +5% Vàng thắng từ cấp 5, +10% từ cấp 10. Cấp bang được chốt lúc bắt
  đầu trận (`clanLevels`). Ngoài ra có logo bang mở theo cấp, nhiệm vụ bang và đua top bang hằng tuần.
- Vòng quay may mắn: 1 lượt miễn phí mỗi ngày (`LUCKY_WHEEL_FREE_SPINS_PER_DAY`), thêm 3 lượt xem quảng cáo.
- Thẻ sự kiện Noel: thắng 100%, hoà hoặc thua 50%.

## Quyết định

### 1. Kinh nghiệm bang từ trận đấu

Mỗi trận **có thưởng** của thành viên cộng kinh nghiệm cho bang của người đó:

| Trận | Kinh nghiệm bang |
| --- | ---: |
| Thắng (thường hoặc xếp hạng) | 10 |
| Hoà hoặc thua | 5 |
| Trận với máy (ADR 0003) | một nửa: 5 / 2 |
| Bỏ trận giữa chừng, trận hết lượt thưởng trong ngày, trận đấu giải | 0 |

- Mỗi thành viên góp tối đa **100 kinh nghiệm/ngày** từ trận đấu (giờ Việt Nam). Quyên góp không bị giới hạn này.
- Ví dụ: một bang 3 người, mỗi người chơi khoảng 10 trận/ngày, lên cấp 2 sau khoảng 3–4 ngày và cấp 5 sau khoảng 3
  tuần. Một bang 10 người tích cực lên cấp 5 sau khoảng 1 tuần.
- Chỉ tính khi đã vào bang **trước khi trận bắt đầu**: cấp bang và bang của người chơi được chốt lúc bắt đầu trận,
  như `clanLevels` hiện nay.
- Ghi vào cùng giao dịch lưu kết quả trận. Có bảng `clan_match_experience (clan_id, user_id, day, amount)` để giới
  hạn theo ngày và chống cộng hai lần khi chốt lại.

### 2. Bảng phúc lợi bang

| Cấp bang | XP mỗi trận | Vàng khi thắng | Vòng quay miễn phí/ngày | Thẻ sự kiện (hoà/thua) |
| ---: | ---: | ---: | ---: | ---: |
| 1 | — | — | 1 | 50% |
| **2** | **+5%** | — | 1 | 50% |
| **3** | +5% | — | **2** | 50% |
| **5** | **+10%** | **+5%** (như cũ) | 2 | 50% |
| **7** | +10% | +5% | 2 | 50% · **mở Rương bang** |
| **10** | **+15%** | **+10%** (như cũ) | 2 | **60%** |
| **15** | +15% | +10% | **3** | 60% |
| **20** | **+20%** | **+15%** | 3 | **70%** |

- Phúc lợi chỉ áp cho trận có thưởng. Trận máy chỉ hưởng phần XP; trận máy không có thưởng bang Vàng (ADR 0003).
- Thẻ sự kiện: chỉ tăng tỉ lệ khi **hoà hoặc thua** (thắng vốn đã 100%), và chỉ cho trận người thật. Trận máy vẫn
  dùng tỉ lệ trận thua gốc. Tỉ lệ được chốt lúc bắt đầu trận.
- Vòng quay: số lượt miễn phí tính theo cấp bang **lúc bấm quay**. Rời bang thì mất lượt thêm ngay hôm đó.
- Màn kết quả trận hiện dòng "Thưởng bang +X XP / +Y Vàng" (đã có sẵn dòng `RewardResultClanBonus` cho Vàng, thêm
  phần XP).

### 3. Rương bang (từ cấp 7)

- **Điều kiện mở trong ngày:** có ít nhất **max(2, 30% số thành viên)** người đã chơi ít nhất 1 trận có thưởng hôm
  nay. Ví dụ bang 5 người cần 2 người; bang 20 người cần 6 người.
- **Ai nhận được:** thành viên đã chơi ít nhất 1 trận có thưởng hôm nay **và** đã ở trong bang từ trước 00:00 hôm
  đó. Điều kiện sau để tránh nhảy bang chỉ để nhận rương.
- **Mở trước 24:00 cùng ngày**, mỗi người một lần. Không mở thì mất.
- **Phần thưởng mỗi người:** 150 Vàng chắc chắn; 25% ra thêm 1 Gem; 5% ra thêm 5 Gem. Từ cấp 15: 250 Vàng; 30% ra
  1 Gem; 8% ra 5 Gem. Kết quả ngẫu nhiên được tính theo hạt giống (người chơi, bang, ngày), giống cách rơi thẻ, nên
  mở lại cũng ra cùng kết quả.
- Mở rương ghi giao dịch ví `CLAN_CHEST` với khoá (người chơi, ngày), đảm bảo không nhận hai lần.
- Nếu bang có thông báo đẩy: khi rương vừa đủ điều kiện mở, gửi một thông báo cho các thành viên có thể nhận
  ("Rương bang đã mở, vào nhận nhé!"), tôn trọng giờ yên lặng 22:00–08:00.

### 4. Hiển thị trong app

- **Màn bang › trang chính:** thẻ "Phúc lợi bang" liệt kê phúc lợi đang có, và phúc lợi cấp kế tiếp kèm thanh kinh
  nghiệm. Thẻ "Rương bang": tiến độ "2/3 người đã chơi hôm nay", nút **MỞ RƯƠNG** khi đủ điều kiện, hoặc khoá kèm
  "Bang cấp 7 mở rương".
- **Danh sách bang và trang bang khác:** hiện cấp và 1–2 phúc lợi chính, để người chưa có bang muốn xin vào.
- **Vòng quay:** dòng nhỏ "Thêm 1 lượt nhờ bang cấp 3".
- **Màn kết quả:** dòng thưởng bang (XP, Vàng) trong khung thưởng đã có.
- Bảng thiết kế A1 cho các phần trên làm sau khi cơ chế được duyệt (trang "12 · Phúc lợi bang" trên canvas thiết kế).

### 5. Phạm vi kỹ thuật

- **Server:**
  - Bảng phúc lợi (`ClanPerks`) là hằng số trong code, dùng chung cho thưởng trận, vòng quay, thẻ và rương.
  - Migration: `clan_match_experience`, `clan_chest_claims`, nguồn ví `CLAN_CHEST`.
  - API: `GET /api/clans/me/perks` (phúc lợi + tiến độ rương), `POST /api/clans/me/chest/claim`.
  - Thưởng trận tính thêm phần XP bang; cấp bang chốt lúc bắt đầu như cũ.
  - Vòng quay đọc cấp bang lúc quay.
  - Rơi thẻ nhận thêm cấp bang đã chốt.
- **App:** các thẻ ở mục 4 và chuỗi chữ vi/en.
- **Admin:** không cần thay đổi. Bảng phúc lợi muốn đổi thì sửa code (đơn giản, ít rủi ro). Có thể chuyển sang cấu
  hình trong admin sau nếu cần chỉnh thường xuyên.

## Các quyết định cần chủ dự án chọn

1. **Kinh nghiệm bang từ trận đấu:** 10/5 mỗi trận, tối đa 100/người/ngày (đề xuất), hay khác?
2. **Bảng phúc lợi:** theo bảng mục 2 (đề xuất), hay muốn mạnh/nhẹ hơn?
3. **Rương bang:** mở từ cấp 7, điều kiện max(2, 30% thành viên), 150 Vàng + cơ hội Gem (đề xuất)?
4. **Buff "Ngày may mắn" do trưởng bang bật** (mỗi tuần một lần, 24 giờ +20% Vàng cho cả bang): **để sau** (đề
   xuất, để giữ phạm vi gọn), hay làm luôn?

## Các phương án đã cân nhắc

| Phương án | Lý do chưa chọn |
| --- | --- |
| Hạ đường cong kinh nghiệm bang để lên cấp nhanh bằng quyên góp | Bang vẫn chỉ lớn nhờ người nhiều Vàng; không tạo lý do chơi cùng nhau. |
| Thưởng bang chỉ bằng Vàng | Vàng dư làm lạm phát. XP và lượt quay hấp dẫn mà ít ảnh hưởng tới kinh tế. |
| Rương bang cho mọi thành viên không cần chơi | Không khuyến khích chơi; dễ bị lạm dụng bằng tài khoản treo. |
| Cấu hình phúc lợi trong admin ngay từ đầu | Thêm nhiều công (màn admin, kiểm tra, nhật ký) cho thứ ít khi đổi. |

## Kinh tế và chống lạm dụng

- XP không quy ra tiền, nên thưởng XP chỉ làm lên cấp nhanh hơn. Vàng thêm khi thắng tối đa +15% ở cấp 20, chỉ cho
  trận có thưởng; trần 20 trận thường mỗi ngày vẫn giữ.
- Rương: tối đa khoảng 150–250 Vàng và trung bình dưới 1 Gem mỗi người mỗi ngày.
- Lượt quay thêm: tối đa +2 lượt/ngày ở cấp 15.
- Nhảy bang: cấp bang chốt lúc bắt đầu trận; rương yêu cầu ở trong bang từ đầu ngày; kinh nghiệm bang có trần theo
  người và theo ngày.
- Tài khoản test nội bộ không góp kinh nghiệm bang và không mở rương (giống quy tắc đua top bang).

## Kiểm thử và nghiệm thu

- Unit:
  - bảng phúc lợi theo cấp;
  - tính thưởng trận có phần XP bang;
  - xác suất thẻ theo cấp;
  - kết quả rương tất định theo hạt giống.
- Postgres:
  - kinh nghiệm bang từ trận, có trần theo ngày, chốt lại không cộng hai lần;
  - vòng quay đủ lượt theo cấp;
  - rương: đủ hay chưa đủ điều kiện, mở một lần, người mới vào bang trong ngày không nhận;
  - nhảy bang giữa trận không đổi phúc lợi của trận đó.
- App: screenshot test các thẻ "Phúc lợi bang" và "Rương bang" (khoá, đang tiến độ, mở được, đã mở), ở 360dp và
  tablet.
- `:server:test`, test app và CI đầy đủ xanh. Thử trên máy thật với bang dev.

## Hệ quả

- **Tốt:** có lý do rõ ràng để vào bang và rủ bạn chơi mỗi ngày; bang lớn lên tự nhiên theo hoạt động.
- **Xấu:** thêm hai bảng và một nguồn ví, và thêm điều kiện ở vòng quay và rơi thẻ. Cần theo dõi lượng Vàng và Gem
  phát ra sau khi bật.
- **Rollback:** deploy lại server cũ. Bảng mới để lại không ảnh hưởng; app cũ không thấy phúc lợi mới.
