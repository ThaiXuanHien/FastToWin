# ADR 0006: Nhiệm vụ thời gian chơi mỗi ngày (10 / 30 / 60 phút)

- **Trạng thái:** Đề xuất, chờ chủ dự án chọn các mục ở phần "Các quyết định cần chủ dự án chọn".
- **Ngày:** 11/12/2026
- **Liên quan:** nhiệm vụ #193–#198 (`MissionAction`, `MissionProgress.kt`), vòng quay may mắn #189, quyết định
  ngày 11/12/2026 trong `future-roadmap` (chỉ tính thời gian chơi thật, mốc cuối tặng thêm lượt quay)

## Tóm tắt cho chủ dự án

Thêm nhiệm vụ ngày theo **thời gian chơi**: chơi đủ 10 phút, 30 phút, 60 phút trong ngày thì nhận thưởng tăng dần.
Mốc cuối tặng thêm **1 lượt quay may mắn**. Mục tiêu: cho người chơi lý do quay lại và chơi lâu hơn mỗi ngày, và
thưởng cả người chơi thua nhiều (nhiệm vụ "thắng" chỉ thưởng người thắng).

- **Chỉ tính thời gian thật sự chơi**, server tự đo từ các trận đã lưu, app không tự báo. Treo máy hay mở app
  không chơi thì không được tính.
- Ba mốc hiện thành **một thẻ** ghim đầu tab Nhiệm vụ ngày, có thanh tiến độ và 3 điểm mốc. Mỗi mốc có nút Nhận riêng.
- App cũ không thấy nhiệm vụ này (server chỉ gửi cho app khai báo hiểu được loại nhiệm vụ mới), nên không lỗi.

Công ước tính **khoảng 2 ngày** (server, admin, app, test) cùng một bảng thiết kế để duyệt trước khi code.
Có thể đi cùng 1.0.36 nếu duyệt sớm.

## Bối cảnh: hiện tại

- Nhiệm vụ có các loại `PLAY, WIN, CORRECT, ACCURACY, PERFECT_WIN, WIN_STREAK, CHECK_IN, DONATE_GOLD, DONATE_GEMS,
  WATCH_AD`. Tiến độ chỉ đến từ sự kiện server đã ghi (`MissionProgressEvent`), không bao giờ từ yêu cầu của app.
- Nhiệm vụ ngày được xoay theo độ khó (1 dễ, 2 thường, 1 khó); nhiệm vụ **ghim** (`pinned`) luôn hiện, ví dụ
  "Xem 1 quảng cáo". Ngày tính theo giờ Việt Nam, làm mới lúc 00:00.
- Thưởng nhiệm vụ (`MissionReward`) gồm XP, Vàng, Gem, điểm cống hiến. **Chưa có loại "lượt quay".**
- Trận đã lưu (`CompletedMatch`) có `startedAtMillis` và `endedAtMillis`, số lần chọn đúng/sai, cờ rời trận cố ý.
  Luyện tập chạy hoàn toàn trên máy, server không biết.
- Header `X-FTW-Mission-Actions`: app khai báo loại nhiệm vụ nó hiểu; server chỉ gửi nhiệm vụ xem quảng cáo cho
  app khai báo `WATCH_AD`. App cũ gặp loại nhiệm vụ lạ sẽ không đọc được cả danh sách.

## Quyết định

### 1. Loại nhiệm vụ mới `PLAY_MINUTES`

- Đơn vị mục tiêu là **phút**. Mỗi trận cộng `min(endedAt − startedAt, 5 phút)`, làm tròn xuống theo giây rồi cộng
  dồn, hiển thị theo phút đã đủ (ví dụ 12 phút 40 giây hiện "12/30 phút").
- **Trận được tính:** đấu thường, xếp hạng, trận với máy, phòng riêng, giải đấu; kể cả trận thua.
- **Không tính:**
  - rời trận cố ý;
  - trận người chơi chọn đúng dưới 10 số (chống treo máy chờ hết giờ);
  - phần vượt 5 phút của một trận (chống trận bị kẹt).
- Luyện tập: xem câu hỏi 1.
- Không có trần thưởng ngày riêng: trận vượt 20 trận có thưởng vẫn cộng thời gian, vì nhiệm vụ này thưởng thời
  gian chơi, không thưởng Vàng/XP của trận.

### 2. Ba mốc mỗi ngày

Ba nhiệm vụ ghim, cùng nhóm `DAILY_PLAY_MINUTES`, tiến độ dùng chung:

| Mốc | Thưởng đề xuất |
|---|---|
| 10 phút | 100 Vàng, 20 XP |
| 30 phút | 200 Vàng, 40 XP |
| 60 phút | 300 Vàng, 60 XP, **1 lượt quay** |

Ước tính: một trận thường dài khoảng 1 phút đến 1 phút 30 giây, nên 10 phút ≈ 8–10 trận, 30 phút ≈ 25 trận,
60 phút ≈ 45–55 trận. Mốc và thưởng chỉnh được trong admin như các nhiệm vụ khác.

### 3. Thưởng lượt quay

- `MissionReward` thêm `wheelSpins` (mặc định 0). App cũ bỏ qua trường lạ.
- Lượt quay nhận từ nhiệm vụ vào **số dư lượt thưởng** của vòng quay (cột mới `bonus_spins`, không hết hạn), dùng
  sau lượt miễn phí và lượt quảng cáo trong ngày, trước lượt đã mua. Vòng quay hiện ô thứ 3 "Lượt thưởng" khi có.
- Lịch sử vòng quay ghi nguồn mới `MISSION`.

### 4. Hiển thị trong app

- Tab Nhiệm vụ › Ngày: **một thẻ ghim trên cùng** "Thời gian chơi hôm nay", thanh tiến độ chạy tới 60 phút, 3 điểm
  mốc (10/30/60) có biểu tượng thưởng; mốc đạt thì nút Nhận; mốc đã nhận có dấu tích.
- Trang chủ: chấm đỏ của Nhiệm vụ tính cả mốc có thể nhận.
- Màn kết quả trận: dòng nhỏ "+1 phút chơi hôm nay · 12/30 phút" chỉ khi trận được tính (đề xuất, xem câu hỏi 4).
- Ba nhiệm vụ trên server là ba dòng riêng; app gộp thành một thẻ khi cùng nhóm.

### 5. Phạm vi kỹ thuật

- **Protocol:** `MissionAction.PLAY_MINUTES`, `MissionReward.wheelSpins`, nhóm hiển thị.
- **Server:**
  - `MissionProgressEvent` thêm `playedMillis`; tính khi lưu trận (cùng giao dịch như các nhiệm vụ khác, chốt
    đúng một lần nhờ #219);
  - chỉ gửi nhiệm vụ `PLAY_MINUTES` cho app khai báo nó trong `X-FTW-Mission-Actions`;
  - nhận thưởng lượt quay: cộng `bonus_spins` trong cùng giao dịch nhận thưởng;
  - migration thêm cột `bonus_spins`, nguồn `MISSION` cho lịch sử vòng quay, và 3 nhiệm vụ mặc định (bản nháp
    để chủ dự án phát hành trong admin, hoặc phát hành sẵn, xem câu hỏi 5).
- **Admin:** chọn loại "Thời gian chơi (phút)", ô "Lượt quay" trong phần thưởng.
- **App:** thẻ gộp 3 mốc, ô "Lượt thưởng" ở vòng quay, chuỗi vi/en, khai báo `PLAY_MINUTES` trong header.

## Các quyết định cần chủ dự án chọn

1. **Luyện tập có tính không?**
   - (a) Chỉ tính trận online, server tự đo, không gian lận được. **Đề xuất.**
   - (b) Tính cả luyện tập do app báo lên, tối đa 15 phút mỗi ngày (có thể bị gian lận nhưng có trần).
2. **Ba mốc:** (a) 10 / 30 / 60 phút như đã nói. **Đề xuất giữ.** (b) 10 / 20 / 40 phút cho dễ đạt hơn.
3. **Thưởng:** (a) như bảng ở mục 2. **Đề xuất.** (b) Cao hơn: 150 / 300 / 500 Vàng.
4. **Dòng "+x phút" ở màn kết quả:** (a) Có, để người chơi thấy tiến độ. **Đề xuất.** (b) Không, chỉ xem trong tab Nhiệm vụ.
5. **Bật thế nào:** (a) Migration tạo sẵn 3 nhiệm vụ ở trạng thái **đã phát hành**, có hiệu lực ngay khi deploy.
   **Đề xuất.** (b) Tạo bản nháp, chủ dự án tự phát hành trong admin.

## Các phương án đã cân nhắc

- **Đếm thời gian mở app (online):** dễ làm nhưng treo máy là đạt, đúng điều chủ dự án đã loại.
- **App báo thời gian chơi:** gian lận được (sửa app, giả request). Chỉ cân nhắc cho luyện tập, có trần (câu 1b).
- **Một nhiệm vụ nhiều mốc trong một dòng dữ liệu:** gọn hơn nhưng phải đổi cách nhận thưởng của cả hệ thống
  nhiệm vụ. Ba nhiệm vụ ghim dùng chung tiến độ tận dụng được toàn bộ phần nhận thưởng, admin, chống nhận trùng
  đang có.
- **Thưởng lượt quay bằng cách cộng vào lượt đã mua:** không cần cột mới nhưng hiện sai nhãn "Đã mua". Không làm.

## Kinh tế và chống lạm dụng

- Tối đa mỗi ngày từ nhiệm vụ này: 600 Vàng, 120 XP, 1 lượt quay (theo đề xuất). So với thưởng 20 trận thường
  (khoảng 1.600 Vàng nếu thắng hết) thì vừa phải.
- Chống treo máy: không tính trận chọn đúng dưới 10 số, rời trận cố ý, phần vượt 5 phút. Trận với máy vẫn tính
  vì người chơi phải thật sự chơi.
- Nhận thưởng dùng cơ chế chống nhận trùng đang có của nhiệm vụ.

## Kiểm thử và nghiệm thu

- **Server:**
  - tiến độ cộng đúng theo thời gian trận;
  - không tính trận rời cố ý, dưới 10 số đúng, phần vượt 5 phút;
  - chốt trận lại (#219) không cộng hai lần;
  - qua 00:00 giờ Việt Nam thì bắt đầu lại;
  - nhận mốc 60 phút cộng 1 lượt thưởng đúng một lần;
  - app không khai báo `PLAY_MINUTES` không nhận được các nhiệm vụ này.
- **Vòng quay:** thứ tự dùng lượt miễn phí → quảng cáo → thưởng → đã mua; ô "Lượt thưởng" chỉ hiện khi có.
- **App:** ảnh screenshot ở 360 dp cho thẻ 3 mốc (chưa đạt, đạt mốc 1, nhận hết), vòng quay có lượt thưởng, dòng
  "+x phút" ở màn kết quả; đúng design system A1.
- Toàn bộ `:server:test` xanh, CI đầy đủ.

## Hệ quả

- Người chơi có mục tiêu hằng ngày không phụ thuộc thắng thua, thưởng cả người mới đang thua nhiều.
- Thêm một loại thưởng (lượt quay) dùng lại được cho nhiệm vụ, sự kiện, thẻ mùa sau này.
- Thêm cột `bonus_spins` và nguồn `MISSION` cho vòng quay.
- App cũ không thấy nhiệm vụ này cho tới khi cập nhật.
