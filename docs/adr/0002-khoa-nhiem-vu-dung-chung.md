# ADR 0002: Cổng nhiệm vụ và đua clan dùng chung, chỉ độc quyền khi cần

- **Trạng thái:** Đã duyệt 09/12/2026 (chủ dự án). Đã làm (nhánh `perf/225-shared-gate`), xem "Kết quả" cuối trang.
- **Ngày:** 09/12/2026
- **Issue:** #225 (thuộc #15). Thay cho "Bước tiếp theo" (hướng A–D) ở cuối ADR 0001.
- **Liên quan:** ADR 0001, #219 (chốt trận đúng một lần), #221 (trần tiếp nhận)

## Tóm tắt cho chủ dự án

Sau ADR 0001, server vẫn chậm khi có từ 500 người trở lên. Lần đo tối 09/12 tìm ra nguyên nhân thật:
**mọi giao dịch có đụng tới nhiệm vụ hoặc đua clan đều phải chạy lần lượt trên toàn server.** Các giao dịch
này gồm lưu kết quả mỗi trận, mở màn hình chính, điểm danh, xem quảng cáo, quyên góp clan và nhận thưởng
nhiệm vụ. Lý do là chúng cùng lấy một khóa độc quyền trong Postgres (`pg_advisory_xact_lock(7421092187355)`).
Khi có 1.000 người, gần như mọi kết nối DB chỉ đứng chờ khóa này. Việc ghi lượt chọn số không còn kết nối để
dùng, nên độ trễ tăng vọt.

Ý định ban đầu là khóa **dùng chung**. Chú thích trong code quà tặng ghi "Shared race/mission gate", nhưng
mọi nơi đều gọi bản độc quyền.

Đề xuất: **khóa dùng chung cho thao tác của người chơi; khóa độc quyền chỉ cho các việc hiếm cần "đóng băng"
cả hệ thống** (admin sửa danh mục, chốt đua clan hằng tuần, đổi thành viên clan, xóa tài khoản). Đồng thời sửa
các chỗ trước đây an toàn chỉ nhờ chạy lần lượt.

Bản thử nhanh (chỉ đổi khóa, chưa sửa các chỗ kia) ở 4 vCPU:

| Người chơi | Hiện tại: độ trễ chọn số p95 | Bản thử: p95 | Lượt chọn/giây (hiện tại → thử) |
| ---: | ---: | ---: | ---: |
| 500 | 393 ms | **7,5 ms** | 206 → 217 |
| 1.000 | 978 ms | **21 ms** | 352 → 427 |
| 1.500 | 2.160 ms | **178 ms** | 358 → 626 |
| 2.000 | 3.274 ms | 573 ms | 455 → 729 |

Ngưỡng khỏe từ **chưa tới 500 lên 1.500 người**, vượt mục tiêu 1.000 của ADR 0001, và không có lỗi nào tới
2.000 người. Đổi lại phải làm cẩn thận: công **1–2 ngày**, chỉ sửa server, cần một migration nhỏ, không phải
cập nhật app.

## Bối cảnh

### Số đo đã loại trừ giả thuyết cũ

ADR 0001 đoán nút thắt tiếp theo là việc ghi trạng thái phòng (`jsonb`) mỗi lượt chọn. Mình đã chạy một bản
**không ghi trạng thái phòng**: CPU Postgres giảm một nửa nhưng độ trễ gần như không đổi (1.000 người: p95
998 ms). Vậy các hướng A–D trong ADR 0001 sẽ không giúp được.

Mình lấy mẫu `pg_stat_activity` ở 1.000 người: **965/1.123** mẫu là kết nối đang chạy
`SELECT pg_advisory_xact_lock(7421092187355)`.

### Ai đang lấy khóa này

| Nơi lấy | Tần suất | Ghi chú |
| --- | --- | --- |
| `PostgresMatchResultRepository.save` | Mỗi trận kết thúc | Giữ khóa suốt giao dịch lớn: trận, người chơi, sự kiện, ELO, thống kê, thành tích, nhiệm vụ, cúp clan, sự kiện thẻ, giới thiệu bạn. |
| `PostgresPlayerProfileRepository` (đọc hồ sơ) | Mỗi lần mở Home | Đọc định nghĩa nhiệm vụ, có thể tạo bản nhiệm vụ của kỳ mới. |
| `MissionService` (danh sách, nhận thưởng, admin) | Màn nhiệm vụ | `PostgresMissionRepository.transaction` |
| Điểm danh hằng ngày, quảng cáo có thưởng, quyên góp clan | Thường xuyên | |
| `PostgresGiftRepository.transaction` | Nhận quà | Chú thích ghi "Shared … gate". |
| Clan: tạo, xin vào, duyệt, rời, đổi logo | Hiếm | `JdbcClanRaceStore.lock()` + `setTime` |
| Xóa tài khoản, seed dev, nhập dữ liệu cũ lúc khởi động | Rất hiếm | |
| Chốt đua clan hằng tuần, phát thưởng | 5 giây/lần (chủ yếu chỉ đọc) | `ClanRaceSettlement`, `ClanRaceDelivery` |
| **Trigger DB** `clan_race_gate()` (V67) | Mọi câu lệnh ghi vào `clans`, `clan_members`, mọi lệnh xóa `users` | Ví dụ mỗi trận xếp hạng cập nhật cúp clan. |

### Khóa này đang bảo vệ điều gì

1. **Mốc cắt đua clan:** khi chốt tuần, không được có giao dịch nào còn đang ghi điểm hoặc đổi thành viên với
   thời điểm trước mốc cắt. Thời điểm lịch sử clan lấy từ `fasttowin.race_now`, đặt sau khi đã lấy khóa.
2. **Thứ tự khóa:** cổng được lấy trước mọi khóa dòng (ví, người chơi, clan), nên không thể có deadlock.
3. **Những chỗ "đọc rồi ghi" chỉ đúng khi chạy lần lượt.** Đã rà và thấy các chỗ sau:
   - `plan()` chèn `mission_periods` không có `ON CONFLICT`. Hai người mở nhiệm vụ đầu kỳ cùng lúc thì một
     giao dịch lỗi khóa chính.
   - `projectPersonal()` ghi `user_missions.progress` bằng giá trị đọc từ trước. Nếu trận, quảng cáo và điểm
     danh của cùng một người chạy song song, tiến độ có thể bị ghi lùi. (Khi làm, test cho thấy đường `record()`
     hiện tại vẫn an toàn: `ensure()` chèn bản nhiệm vụ bằng `ON CONFLICT` trước khi đọc, nên giao dịch sau
     phải chờ giao dịch trước. Vẫn sửa để không phụ thuộc vào thứ tự ngầm này.)
   - `migrateClan()` ghi đè tiến độ nhiệm vụ clan cũ bằng `quest_progress` đã đọc trước. Nếu có người cộng
     tiến độ xen giữa thì mất phần cộng đó (chỉ với dữ liệu clan quest cũ).
   - `legacyDefinition()` tạo định nghĩa nhiệm vụ cũ khi chưa có. Hai giao dịch cùng lúc có thể tạo trùng.
   - `recordScore()` kiểm tra trùng bằng `SELECT` rồi mới `INSERT`. Gặp trùng đồng thời thì lỗi `UNIQUE`
     thay vì bỏ qua êm.
   - Cúp clan và nhiệm vụ clan cập nhật **nhiều clan trong một trận** theo thứ tự người chơi. Hai trận có
     người cùng hai clan X, Y theo thứ tự ngược nhau có thể deadlock.

## Quyết định

### 1. Hai chế độ của cùng một cổng

Giữ nguyên khóa `7421092187355`, đổi cách lấy:

- **Dùng chung** (`pg_advisory_xact_lock_shared`) cho: lưu kết quả trận, đọc hồ sơ, danh sách và nhận thưởng
  nhiệm vụ, điểm danh, quảng cáo, quyên góp, đổi logo, quà tặng, phát thưởng đua clan, và đọc danh sách tuần
  cần chốt.
- **Độc quyền** (giữ như cũ) cho: admin sửa danh mục nhiệm vụ, đua clan và quà (`admin = true`), chốt một tuần
  đua clan (`settle`), đổi thành viên clan (tạo, duyệt vào, rời, đuổi, giải tán), xóa tài khoản, seed dev,
  nhập dữ liệu cũ lúc khởi động.

`JdbcMissionStore.lock()` và `JdbcClanRaceStore.lock()` nhận tham số `exclusive: Boolean`. Mặc định là
**dùng chung**, và nơi nào cần độc quyền phải ghi rõ. Hằng số khóa và hai hàm lấy khóa chuyển về một chỗ
(`RaceMissionGate`) để không còn chuỗi SQL rải rác.

**Quy tắc bắt buộc:** đường độc quyền phải lấy khóa độc quyền **trước** câu lệnh đầu tiên chạm `clans` hoặc
`clan_members`. Nếu không, trigger sẽ lấy bản dùng chung trước, rồi việc nâng lên độc quyền có thể deadlock
giữa hai phiên. Các đường hiện tại đều đã gọi `lock()` đầu tiên; test sẽ khóa điều này lại.

### 2. Trigger DB dùng bản dùng chung

Migration mới thay thân hàm `clan_race_gate()` bằng `pg_advisory_xact_lock_shared(7421092187355)`.

Trigger vẫn chặn được mọi SQL trực tiếp trong lúc đang chốt tuần, vì việc chốt giữ bản độc quyền. Trong cùng
một phiên đã giữ độc quyền, lấy thêm bản dùng chung không bị chặn.

### 3. Vì sao mốc cắt đua clan vẫn đúng

Việc chốt tuần lấy khóa độc quyền, nên phải chờ mọi giao dịch đang giữ bản dùng chung kết thúc. Giao dịch
đến sau thì lấy giờ sau khi có khóa, tức là đã ở sau mốc cắt. Đổi thành viên vẫn độc quyền, nên lịch sử
tenure vẫn tuần tự như hiện nay. Riêng việc ghi điểm có thể chạy song song với việc ghi điểm khác, nhưng mỗi
dòng điểm là một dòng riêng, không cộng dồn vào một ô chung.

### 4. Sửa các chỗ trước đây dựa vào việc chạy lần lượt

| Chỗ | Cách sửa |
| --- | --- |
| `plan()` | `INSERT … ON CONFLICT DO NOTHING`, rồi đọc lại lựa chọn đã lưu. Lựa chọn vốn tất định theo ngày, nên ai thắng cũng ra cùng kết quả. |
| `projectPersonal()` | Lấy tiến độ từ `UPDATE mission_instances … RETURNING progress` (giá trị mới nhất trong DB), không dùng giá trị đọc trước. |
| `migrateClan()` | Chỉ đồng bộ tiến độ khi bản nhiệm vụ cũ **vừa được tạo** trong giao dịch này. Sau đó `applyProgress` tự giữ đồng bộ. |
| `legacyDefinition()` | Lấy khóa tư vấn riêng theo mã nhiệm vụ (`hashtext('mission-legacy:' + code)`), rồi kiểm tra lại trước khi tạo. |
| `recordScore()` | `INSERT … ON CONFLICT (source_kind, source_id, user_id) DO NOTHING`. |
| Cúp clan và nhiệm vụ clan trong một trận | Gom theo clan, cập nhật theo thứ tự `clan_id` tăng dần, nên mọi giao dịch lấy khóa dòng clan theo cùng một thứ tự. |
| Lưới an toàn | Một hàm bọc giao dịch thử lại tối đa 3 lần khi gặp deadlock (`40P01`) hoặc xung đột tuần tự (`40001`). Áp cho lưu kết quả trận và các giao dịch nhiệm vụ. Lưu trận vốn đã tránh lưu trùng (`insertMatch` dùng `ON CONFLICT`), nên thử lại không cộng thưởng hai lần. |

### 5. Những gì không đổi

- Không đổi bảng hay dữ liệu. Migration chỉ thay thân một hàm trigger.
- Không đổi giao thức hay app.
- Khóa admin `7421092187349` và khóa sự kiện thưởng `7421092187350` giữ nguyên.
- Thứ tự "cổng trước, khóa dòng sau" giữ nguyên.

## Các phương án đã cân nhắc

| Phương án | Lý do không chọn |
| --- | --- |
| Hướng A–D của ADR 0001 (thu gọn snapshot, chỉ ghi phần thay đổi, ghi trễ, Postgres mạnh hơn) | Số đo cho thấy bỏ hẳn việc ghi snapshot cũng không giảm độ trễ. Nút thắt là khóa, không phải dung lượng ghi. |
| Bỏ hẳn cổng | Mất bảo đảm mốc cắt đua clan và thứ tự khóa. Rủi ro sai thưởng. |
| Mỗi người chơi một khóa thay cho cổng chung | Một trận đụng nhiều người và nhiều clan, phải lấy nhiều khóa theo thứ tự. Phức tạp hơn mà lợi tương đương với khóa dùng chung kèm sửa các chỗ ở mục 4. |
| Tách nhiệm vụ ra khỏi giao dịch lưu trận (ghi sau) | Đổi bảo đảm "trận và tiến độ nhiệm vụ cùng thành công hoặc cùng thất bại". Không cần cho mục tiêu này. |
| Thêm kết nối DB | Kết nối thêm cũng chỉ đứng chờ cùng một khóa. |

## Các bảo đảm phải giữ nguyên

| Bảo đảm | Cách giữ |
| --- | --- |
| Chốt trận đúng một lần (#219) | Giao dịch lưu trận không đổi nội dung. Thử lại khi deadlock là an toàn nhờ `ON CONFLICT` ở `insertMatch`. Test #219 phải xanh. |
| Thưởng nhiệm vụ không trùng | Nhận thưởng vẫn `FOR UPDATE` trên bản nhiệm vụ, `wallet_transactions` vẫn `ON CONFLICT`. |
| Điểm đua clan đúng mốc cắt | Chốt tuần độc quyền, đổi thành viên độc quyền, trigger dùng chung. Có test chốt tuần chạy xen với việc ghi điểm. |
| Tài khoản thử nghiệm không có điểm đua clan | Không đổi. |
| Không deadlock | Thứ tự cổng trước, khóa dòng sau. Clan cập nhật theo `clan_id`. Có thử lại khi deadlock. Có stress test. |

## Kiểm thử và nghiệm thu

- Toàn bộ `:server:test` xanh.
- Test Postgres mới, chạy song song thật (`Dispatchers.IO`, nhiều kết nối):
  - 20 giao dịch cùng mở nhiệm vụ đầu kỳ: không lỗi, chỉ một dòng `mission_periods`.
  - Trận, quảng cáo và điểm danh của cùng một người chạy xen nhau: `user_missions.progress` không lùi và
    bằng `mission_instances.progress`.
  - Nhiều trận xếp hạng cùng lúc, người chơi thuộc các clan chồng chéo: không lỗi, tổng cúp và tiến độ nhiệm
    vụ clan đúng bằng chạy tuần tự.
  - Chốt tuần chạy xen với ghi điểm và đổi thành viên: kết quả chốt khớp với tổng điểm có `occurred_at`
    trước mốc cắt.
  - Khóa: trong lúc một giao dịch người chơi đang mở, giao dịch người chơi thứ hai không phải chờ. Đường
    độc quyền thì phải chờ.
  - Đường độc quyền lấy khóa trước mọi câu lệnh chạm clan (kiểm tra qua `pg_locks`).
- Load test (`scripts/load-test-scale.mjs`), ghi vào `docs/load-testing.md`:
  - **Đạt khi:** ở 4 vCPU ngưỡng khỏe ≥ 1.000 người (bản thử đạt 1.500).
  - Đo thêm cấu hình giống prod (2 vCPU, pool 4) để cập nhật đề xuất `FASTTOWIN_ADMISSION_MAX_PLAYERS`.
    Đổi giá trị trên prod là việc riêng, cần chủ dự án duyệt.
- Trước khi deploy: chạy thử trên máy thật các luồng chơi trận xếp hạng, nhận thưởng nhiệm vụ, điểm danh,
  quyên góp, xin vào clan và rời clan.

## Hệ quả

- **Tốt:** sức chịu mỗi server tăng khoảng 3 lần mà không tốn thêm tiền. Lùi xa thời điểm phải chạy nhiều máy
  (#222). Hướng A–D của ADR 0001 không cần làm nữa.
- **Xấu:** người viết code sau phải chọn đúng chế độ khóa. Quy tắc được ghi ở `RaceMissionGate` và kiểm tra
  bằng test. Có thể xuất hiện deadlock hiếm giữa các giao dịch người chơi; khi đó hàm bọc sẽ thử lại, và số
  lần thử lại được đưa lên `/internal/metrics`.
- **Rollback:** deploy lại server cũ. Hàm trigger dùng chung vẫn tương thích với code cũ, vì code cũ lấy bản
  độc quyền và hai chế độ vẫn chặn nhau đúng cách. Không cần đảo migration.

## Kết quả (09/12/2026 tối)

Số đo đầy đủ ở `docs/load-testing.md`, mục "cổng nhiệm vụ/đua clan dùng chung".

- **4 vCPU:** ngưỡng khỏe **1.000 người** (p95 28 ms; trước đây 978 ms). Ở 1.500 người, p95 275 ms, sát ngưỡng
  250 ms. Số trận xong mỗi phút ở 1.000 người tăng gấp đôi (300 → 600).
- **2 vCPU giống prod:** lần đầu khỏe ở 500 người (p95 52 ms; trước đây 378 ms). Giới hạn tiếp theo là pool 4 kết nối.
- Không lỗi chọn số hay bắt đầu trận tới 2.000 người.
- `:server:test` xanh. Có 5 test Postgres chạy song song mới (`RaceMissionGatePostgresTest`). Một test cũ đổi
  blocker sang khóa độc quyền, vì tình huống nó mô phỏng là việc chốt tuần.
- Phát hiện khi làm: đường `record()` vốn không bị "ghi lùi tiến độ", vì `ensure()` chèn bằng `ON CONFLICT` trước khi
  đọc. Bản sửa `RETURNING` vẫn giữ để không phụ thuộc vào điều này.
