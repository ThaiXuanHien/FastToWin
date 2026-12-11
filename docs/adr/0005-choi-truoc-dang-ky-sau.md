# ADR 0005: Chơi trước, đăng ký sau, và đăng nhập một chạm

- **Trạng thái:** Chủ dự án đã chọn 11/12/2026 theo các đề xuất (xem "Quyết định của chủ dự án"); bỏ hẳn câu hỏi giới tính. Bảng thiết kế đợt A (và xem trước đợt B): `docs/design/choi-truoc/`, duyệt 11/12/2026. Đợt A đã code (PR #248, merge 11/12/2026), bỏ phần đo phễu.
- **Ngày:** 11/12/2026
- **Liên quan:** #180 (bỏ chế độ khách, 03/12/2026), ADR 0003 (trận máy), nhiệm vụ tân thủ (#193–#198), App Store
  Review Guidelines 5.1.1 và 4.8

## Tóm tắt cho chủ dự án

Góp ý QA: người mới **ngại đăng ký ngay từ đầu**, vì sợ lộ thông tin và mất thời gian. Hiện app đúng là bắt đăng ký
trước mọi thứ, kể cả luyện tập một mình. Từ #180, cả nút "Chơi với tư cách khách" lẫn lối "Luyện tập offline" khi
chưa đăng nhập đều đã bị bỏ. Đăng ký phải điền tên hiển thị, chọn avatar nam/nữ, email, mật khẩu, rồi chờ mã xác
minh qua email. Người mới chưa biết game có vui không đã phải làm 5–6 bước.

Đề xuất làm hai đợt:

1. **Đợt A: Chơi trước, đăng ký sau** (chủ yếu sửa app):
   - Mở app có nút **CHƠI NGAY**: vào thẳng hướng dẫn và luyện tập offline, không cần tài khoản, không tạo gì trên server.
   - Chỉ hỏi đăng ký khi người chơi muốn làm việc thật sự cần tài khoản, như đấu online, nhận thưởng, mua Gem, vào
     bang, kết bạn. Lời mời đăng ký hiện ngay sau ván luyện tập đầu tiên, nói rõ được gì.
   - Màn đăng ký nói rõ thu thập gì, và gọn hơn (bớt ô "nhập lại mật khẩu", chọn avatar để sau).
2. **Đợt B: Đăng nhập một chạm bằng Google và Apple** (server + app):
   - Không phải nhớ mật khẩu, không phải chờ mã email.
   - Đăng nhập Apple cho phép **ẩn email thật**.

Công ước tính: đợt A khoảng **2 ngày** cùng một bảng thiết kế để duyệt; đợt B khoảng **3–4 ngày** cùng phần cài đặt
trên Google Cloud và Apple Developer (chủ dự án làm, vì cần đăng nhập). Hai đợt có thể đi hai bản app liên tiếp.

## Bối cảnh: hiện tại

- **Màn đầu tiên** (`AuthScreen`) chỉ có Đăng nhập và Tạo tài khoản. Mở link phòng hoặc `/rooms` khi chưa đăng nhập
  cũng chỉ dẫn tới màn đăng nhập (#180).
- **Đăng ký** (`AuthController.register`): email, mật khẩu (tối thiểu 8 ký tự, có ô nhập lại), tên hiển thị, avatar
  nam/nữ, đồng ý điều khoản; sau đó **xác minh email bằng mã 6 số** (Resend, trần 100 email/ngày ở gói miễn phí).
- **Chỉ có email + mật khẩu.** Chưa có đăng nhập Google hay Apple.
- **Luyện tập** (`PracticeScreen`) chạy hoàn toàn trên máy, không cần server. Link thử thách luyện tập
  (`buildChallengeDeepLink`) cũng chỉ cần bảng số.
- **Server** vẫn còn đường khách cũ: `connect_guest` (đã khóa trên prod bằng `FASTTOWIN_GUEST_SIGNUP`, trả
  `GUEST_SIGNUP_CLOSED`) và `/auth/upgrade-guest`. Admin không tính khách vào thống kê (#180).
- **Đo lường:** app chỉ có Firebase Messaging và Crashlytics, không có Analytics. Hiện không biết bao nhiêu người mở
  app rồi bỏ ở màn đăng ký.
- Apple 5.1.1(v): app không nên bắt tạo tài khoản để dùng các phần không cần tài khoản. Luyện tập offline là phần
  như vậy. Apple đã duyệt các bản hiện tại, nên đây không phải lỗi gấp, nhưng đợt A làm app đúng tinh thần đó hơn.

## Quyết định

### Đợt A. Chơi trước, đăng ký sau

**A1. Màn chào mới cho người chưa đăng nhập**

- Nút chính **CHƠI NGAY**, nút phụ **Đã có tài khoản? Đăng nhập**.
- CHƠI NGAY lần đầu mở hướng dẫn (`TutorialScreen`), sau đó vào **sảnh khách**: chỉ có Luyện tập (các chế độ có sẵn)
  và thẻ "Đấu với người thật" (bị khóa, bấm vào thì mời đăng ký).
- **Không tạo tài khoản khách trên server.** Mọi thứ của người chưa đăng nhập nằm trên máy: kỷ lục luyện tập, đã xem
  hướng dẫn chưa. Như vậy không gặp lại các vấn đề của chế độ khách cũ: tài khoản rác trên server, thống kê admin bị
  nhiễu, khách không xoá được tài khoản. Server và admin không phải sửa gì.
- Link thử thách luyện tập mở được khi chưa đăng nhập: người nhận chơi được ngay. Đây là vòng lan truyền miễn phí.
  Link phòng online vẫn cần đăng nhập.

**A2. Mời đăng ký đúng lúc**

- **Sau ván luyện tập đầu tiên** (và nhắc lại sau ván thứ 3, không nhắc quá 2 lần mỗi ngày), hiện tấm thẻ:
  *"Lưu kỷ lục và đấu với người thật? Đăng ký 1 phút, nhận quà tân thủ."* Có nút "Để sau".
- **Khi bấm vào chức năng cần tài khoản** (đấu online, vòng quay, cửa hàng, bang, bạn bè, nhiệm vụ): hiện sheet
  "Cần tài khoản để …", liệt kê lợi ích, kèm các nút đăng nhập.
- Quà tân thủ dùng **nhiệm vụ tân thủ đang có**, không thêm phần thưởng mới. Thẻ mời chỉ nói rõ người chơi sẽ được gì.
- Sau khi đăng ký, kỷ lục luyện tập trên máy vẫn giữ, vì nó vốn nằm trên máy.

**A3. Màn đăng ký gọn và rõ ràng hơn**

- Bỏ ô "Nhập lại mật khẩu" (đã có nút hiện/ẩn mật khẩu).
- **Bỏ câu hỏi giới tính.** Giới tính hiện chỉ dùng để chọn avatar mặc định nam hoặc nữ (`PostgresAuthRepository`),
  không dùng vào việc gì khác. Tài khoản mới có avatar mặc định là **mascot Tia** (mã avatar mới `mascot`, vẽ từ
  `TiaMascot`); người chơi đổi sang avatar nam/nữ hoặc ảnh riêng trong hồ sơ. App cũ không biết mã `mascot` sẽ hiện
  avatar xanh mặc định (`PlayerAvatar` có sẵn đường dự phòng), nên không lỗi. Trường `gender` trong API đăng ký vẫn
  nhận để app cũ đăng ký được; app mới không gửi nữa.
- Tên hiển thị gợi ý sẵn (ví dụ "Người chơi 4821"), đổi được ngay hoặc sau. Tên vẫn qua bộ lọc như hiện tại.
- **Thẻ "Chúng tôi chỉ cần…"** ngay trên form:
  - chỉ cần email để lưu tiến độ và lấy lại tài khoản;
  - không cần số điện thoại hay tên thật;
  - không đăng gì lên mạng xã hội của bạn;
  - xoá tài khoản bất cứ lúc nào trong mục Tài khoản.
  Kèm link chính sách quyền riêng tư (đã có `AuthPrivacyLink`).
- Xác minh email giữ như cũ.

**A4. Đo phễu**

Đề xuất đếm **ẩn danh theo ngày** trên server, không gửi mã thiết bị hay ID người dùng. Các bước: mở màn chào, bấm
CHƠI NGAY, xong ván luyện tập đầu, mở màn đăng ký, đăng ký xong. Admin hiện số đếm theo ngày. Mục đích là biết mỗi
thay đổi giúp được bao nhiêu. Chủ dự án chọn có làm hay không ở câu 5.

### Đợt B. Đăng nhập một chạm bằng Google và Apple

**B1. Server**

- Route mới `POST /auth/oauth` nhận `provider` (`GOOGLE` | `APPLE`), `idToken`, `nonce`, và `authorizationCode`
  (chỉ Apple).
- Xác minh token bằng khóa công khai (JWKS) của Google hoặc Apple: chữ ký, `iss`, `aud` (client ID Android, iOS và
  web; với Apple là bundle ID hoặc Services ID), hạn dùng, `nonce`. Không cần gọi Google mỗi lần.
- Bảng mới `user_identities (provider, subject, user_id, email, created_at)`, khoá chính `(provider, subject)`.
- **Người mới:** tạo tài khoản với tên gợi ý "Người chơi ####". **Không** tự lấy tên thật từ Google hay Apple làm tên
  hiển thị công khai, vì người chơi đang lo lộ thông tin. Email từ nhà cung cấp coi như đã xác minh, nên không cần mã
  email.
- **Đã có tài khoản email trùng:** chỉ tự liên kết khi Google báo `email_verified=true` và email đó đã xác minh trong
  hệ thống. Email ẩn của Apple (`privaterelay.appleid.com`) không bao giờ trùng, nên sẽ tạo tài khoản mới; trong mục
  Tài khoản có chỗ liên kết thêm cách đăng nhập.
- **Xoá tài khoản:** Apple yêu cầu thu hồi token khi người dùng đăng nhập Apple xoá tài khoản. Lúc đăng nhập, server
  đổi `authorizationCode` lấy refresh token, lưu mã hoá; khi xoá tài khoản thì gọi API thu hồi của Apple.
- Giới hạn tần suất và chống lạm dụng dùng chung các bucket đăng ký hiện có. Không trừ vào trần email Resend.

**B2. App**

- **iOS:** Đăng nhập với Apple (AuthenticationServices) và Google. Apple 4.8: đã có Google thì bắt buộc có Apple.
- **Android:** Google qua Credential Manager. Đăng nhập Apple trên Android không bắt buộc, nên để sau.
- **Web:** Google Identity Services và Sign in with Apple JS.
- Nút một chạm nằm trên cùng màn đăng ký/đăng nhập và trong sheet mời đăng ký; email và mật khẩu nằm dưới, vẫn giữ.

**B3. Việc của chủ dự án** (cần đăng nhập, agent không nhập mật khẩu)

- Google Cloud: tạo OAuth client cho Android (SHA-1 của khoá ký Play App Signing và khoá upload), iOS và web.
- Apple Developer: bật Sign in with Apple cho App ID, tạo Services ID cho web và một khoá Sign in with Apple. CI phải
  dùng provisioning profile có entitlement mới.
- Cập nhật App Privacy (App Store) và Data safety (Play), cùng chính sách quyền riêng tư (thêm Google/Apple là cách
  đăng nhập).

## Quyết định của chủ dự án (11/12/2026)

1. **Vì sao đã bỏ chế độ khách:** cả bốn lý do: tài khoản khách rác làm nhiễu thống kê, muốn ai cũng có tài khoản
   (giữ tiến độ, gửi thông báo, chống gian lận), lo duyệt store và lạm dụng, và bỏ cho gọn. Thiết kế giữ đúng các
   điểm đó: không có tài khoản khách trên server, mọi thứ online vẫn cần tài khoản, người chưa đăng ký chỉ chơi offline.
2. **Người chưa đăng ký:** hướng dẫn, luyện tập offline và link thử thách. Không có trận với máy offline, không bật
   lại khách online.
3. **Lúc mời đăng ký:** sau ván luyện tập đầu tiên, nhắc lại sau ván thứ 3, tối đa 2 lần mỗi ngày; kèm lời mời khi bấm
   vào chức năng cần tài khoản.
4. **Đợt B:** Google và Apple trên cả ba nền tảng như mục B2.
5. **Đo phễu:** ban đầu chọn đếm ẩn danh theo ngày; ngày 11/12/2026 chủ dự án **bỏ phần này**, không làm.
6. **Form đăng ký:** bỏ ô nhập lại mật khẩu, bỏ câu hỏi giới tính (avatar mặc định là mascot), tên hiển thị gợi ý sẵn.

## Các phương án đã cân nhắc

- **Bật lại khách trên server như trước #180:** người mới vào đấu online ngay, nhưng lại có tài khoản rác, thống kê
  nhiễu và phải xử lý xoá tài khoản khách. Để thành lựa chọn (c) ở câu 2.
- **Chỉ đăng nhập bằng mã email, bỏ mật khẩu:** gọn hơn nhưng mỗi lần đăng nhập tốn một email, trong khi trần Resend
  miễn phí là 100 email/ngày. Đăng nhập một chạm giải được cả hai vấn đề.
- **Đăng nhập bằng số điện thoại (OTP SMS):** tốn tiền mỗi tin nhắn và người chơi càng lo lộ thông tin hơn. Không làm.
- **Thêm Facebook/Zalo:** nhiều người Việt dùng, nhưng mỗi nhà cung cấp thêm việc xét duyệt và khai báo dữ liệu.
  Xem lại sau khi có số đo phễu.

## Kiểm thử và nghiệm thu

- **Đợt A:**
  - Test UI: lần đầu mở app thấy CHƠI NGAY; luyện tập chạy được khi chưa đăng nhập, không gọi API cần token.
  - Thẻ mời hiện sau ván đầu, "Để sau" hoạt động, không hiện quá 2 lần mỗi ngày.
  - Mọi lối vào chức năng cần tài khoản đều mở sheet mời đăng ký.
  - Link thử thách mở được khi chưa đăng nhập; link phòng vẫn dẫn tới đăng nhập.
  - Đăng ký thành công với form mới; tên gợi ý qua được bộ lọc.
  - Ảnh screenshot ở 360 dp cho màn chào, sảnh khách, thẻ mời và form đăng ký, đúng design system A1.
- **Đợt B:**
  - Test server: token hợp lệ tạo hoặc tìm đúng tài khoản; sai `aud`, sai `nonce`, token hết hạn hay chữ ký sai đều bị
    từ chối; tự liên kết email chỉ khi cả hai phía đã xác minh; xoá tài khoản Apple gọi thu hồi token.
  - Chạy thử trên iPhone, Android và web thật với tài khoản thử.
- Toàn bộ `:server:test` xanh, CI đầy đủ.

## Hệ quả

- Người mới thử được game trong vài giây. Đăng ký trở thành bước họ chủ động chọn khi đã thấy vui.
- Đợt A không đổi server và admin, nên rủi ro thấp; chỉ cần một bản app.
- Đợt B thêm phụ thuộc vào Google và Apple, thêm việc khai báo quyền riêng tư và một bảng mới trên server.
- Người không bao giờ đăng ký chỉ chơi offline, nên không làm tăng tải server.
- Sau khi có số đo phễu, có thể quyết định tiếp có nên bật khách online có giới hạn hay thêm cách đăng nhập khác.
