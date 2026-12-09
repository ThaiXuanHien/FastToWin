# ADR 0001: Tách khóa của GameEngine để server dùng được nhiều lõi CPU

- **Trạng thái:** Đã duyệt 09/12/2026 (chủ dự án). Bước 0–1 xong (PR #232, đã lên prod); bước 3 không cần. Hướng A–D ở cuối được thay bằng ADR 0002 sau khi đo ra nút thắt thật.
- **Ngày:** 09/12/2026
- **Issue:** #225 (thuộc #15, giai đoạn 1)
- **Liên quan:** #219 (chốt trận đúng một lần), #221 (trần tiếp nhận, số đo), #222 (chạy nhiều máy)

## Tóm tắt cho chủ dự án

Server hiện chịu khỏe khoảng **500 người** cùng lúc. Gói 2, 4 hay 8 vCPU cho kết quả như nhau, vì gần như mọi
thao tác phải xếp hàng qua hai "cửa" dùng chung. Có thêm lõi CPU thì chúng cũng chỉ đứng chờ.

Đề xuất làm theo **3 bước nhỏ**, bước sau chỉ làm khi số đo của bước trước cho thấy còn cần:

| Bước | Việc | Rủi ro | Công (ước) | Kỳ vọng |
| --- | --- | --- | --- | --- |
| 0 | Đo chính xác thời gian chờ ở từng khóa | Rất thấp | ½ ngày | Biết cửa nào nghẽn nhất |
| 1 | Bỏ việc "chặn cả server" mỗi khi một trận bắt đầu hoặc kết thúc | Thấp | 1–2 ngày | Có thể là phần lớn mức tăng |
| 2 | Rút ngắn thời gian giữ khóa chung trên đường chọn số | Thấp–vừa | 2–3 ngày | Tăng thêm, nhất là ở 4 vCPU |
| 3 | Mỗi phòng một khóa riêng | Vừa–cao | 1–2 tuần | Chỉ làm nếu bước 1–2 chưa đủ |

Cả 3 bước **chỉ sửa server**: không đổi giao thức, không cần cập nhật app, không tốn thêm tiền. Mỗi bước được
deploy riêng (vẫn hỏi chủ dự án trước khi deploy) và có thể quay lại bản trước như mọi lần.

**Cần chủ dự án quyết:**
1. Duyệt hướng "làm từng bước, đo rồi mới làm tiếp" thay vì viết lại toàn bộ theo khóa từng phòng ngay.
2. Mục tiêu: ở **4 vCPU** đạt ngưỡng khỏe **≥ 1.000 người** (gấp đôi hiện tại), theo cùng tiêu chí khỏe đang
   dùng: lỗi ≤ 1%, p95 chọn số ≤ 250 ms, ≥ 99% người kết nối được.
3. Thời điểm: issue ghi "không gấp" (hiện dưới 10 người chơi). Đề xuất làm bước 0–1 ngay vì nhỏ và an toàn,
   bước 2–3 để khi số người cùng lúc thật tiến gần 300 hoặc cảnh báo "server đầy" (#221) bắt đầu bắn.

## Bối cảnh

Số đo #221 (`docs/load-testing.md`, 09/12/2026): thông lượng chọn số dừng ở **260–300 lượt/giây** với 2, 4 và
8 vCPU. Server 8 vCPU chỉ dùng trung bình 1,2–2,7 lõi. Bộ nhớ không phải nút thắt.

Toàn bộ trạng thái trận nằm trong bộ nhớ của `GameEngine` (`server/.../GameEngine.kt`, khoảng 6.000 dòng),
được bảo vệ bởi hai khóa:

### Khóa 1: `GameEngine.mutex` (khóa toàn cục bộ nhớ)

- Khoảng **105** chỗ `mutex.withLock`. Mọi map dùng chung (`sessionsByPlayerId`, `rooms`, `matchmakingEntries`,
  `tournaments`, `preparedStarts`, `pendingCompletedMatches`, lời mời…) và **mọi trường của mọi `Room`** đều
  chỉ được đọc/ghi khi giữ khóa này.
- Một lượt **chọn số** hiện lấy khóa này **7 lần** liên tiếp:
  1. kiểm tra phiên còn kết nối;
  2. kiểm tra bảo trì;
  3. kiểm tra có `preparedStart` của người chơi không (duyệt mọi trận đang chuẩn bị);
  4. kiểm tra người chơi có ở phòng xếp hạng không, qua `roomFor()` **duyệt tuyến tính mọi phòng**;
  5. xử lý chính (`selectNumber`, dựng `room.snapshot()`);
  6. và 7. trong `persistRoom()`: kiểm tra `preparedStarts`, rồi dựng `toStoredRoom()` (bản ghi snapshot đầy đủ).
- Vòng hẹn giờ `advanceTimedGames()` chạy **mỗi 250 ms**, giữ khóa trong lúc **duyệt mọi phòng** để xét
  hết giờ, bot, rematch hết hạn.

### Khóa 2: `persistenceMutex` (`PersistenceLock`, khóa ghi DB)

Từ SCL-06 khóa này đã có hai chế độ:

- `withRoom(roomId)`: chia sẻ, chỉ tuần tự trong cùng một phòng (64 sọc). `persistRoom()` dùng chế độ này, nên
  việc ghi snapshot sau mỗi lượt chọn **đã chạy song song giữa các phòng**.
- `withLock`: **độc quyền**. Phải chờ *mọi* lần ghi đang chạy của *mọi* phòng xong, và chặn mọi lần ghi mới
  cho tới khi xong.

Có **14** chỗ dùng chế độ độc quyền. Ngoài bảo trì và giải đấu (vốn chạm nhiều phòng, chạy hiếm), có ba chỗ
nằm trên **đường đi của mọi trận thường**:

| Chỗ | Khi nào | Làm gì trong lúc chặn cả server |
| --- | --- | --- |
| `performPreparedStart` | Mỗi trận bắt đầu (kể cả rematch, ghép trận) | Đọc clan, đọc quota trận thường trong ngày, mở catalog sự kiện (có vòng thử lại tới 20 lần × 10 ms khi engine bận), ghi snapshot phòng, chốt quota |
| `settleCompletedMatch` (đoạn cuối) | Mỗi trận kết thúc | Ghi lại hoặc xóa snapshot phòng |
| `advanceTournamentAfterMatch` | Mỗi trận kết thúc | Lấy khóa độc quyền **trước**, rồi mới biết trận không thuộc giải đấu và thoát |

Với kịch bản đo (60% người chơi đánh theo cặp, chọn mỗi 500 ms), 500 người là khoảng 150 trận song song.
Mỗi giây có cỡ vài chục lần bắt đầu và kết thúc trận, mỗi lần chặn toàn bộ việc ghi của server trong vài
lượt truy vấn DB. **Giả thuyết:** đây là nút thắt lớn nhất, lớn hơn khóa bộ nhớ. Bước 0 dùng để xác nhận hoặc
bác bỏ giả thuyết này trước khi sửa.

## Quyết định

Tách khóa **từng bước, có đo**, theo thứ tự rủi ro tăng dần. Sau mỗi bước chạy lại
`scripts/load-test-scale.mjs` ở 2 và 4 vCPU (8 vCPU ở bước cuối), ghi số vào `docs/load-testing.md`, và
dừng khi đạt mục tiêu.

### Bước 0: Đo thời gian chờ khóa

- Bọc `mutex` và `PersistenceLock` bằng bộ đếm: tổng thời gian chờ, tổng thời gian giữ, số lần, tách theo
  tên chỗ gọi cho các chỗ nóng (chọn số, `persistRoom`, bắt đầu trận, chốt trận, `advanceTimedGames`).
- Xuất ra `/metrics` (Prometheus, cùng kiểu `fasttowin_match_settlement_*`), để xem được trên Grafana ở prod.
- Chạy load test 1.000 người ở 4 vCPU, kèm JFR (`jdk.JavaMonitorWait`, mẫu CPU) để có cả bức tranh.
- **Cổng:** xếp hạng các chỗ chờ. Nếu kết quả khác giả thuyết, sửa thứ tự bước 1–2 trong ADR này trước khi code.

### Bước 1: Không chặn cả server khi trận bắt đầu và kết thúc

1. `advanceTournamentAfterMatch`: đọc `room.tournamentId` dưới `mutex` trước. Trận thường thoát ngay, không
   lấy khóa ghi độc quyền.
2. `performPreparedStart`: đổi khóa độc quyền thành `withRoom(start.roomId)`. Đưa các lần đọc không phụ thuộc
   phòng (cấp clan, số trận thường đã thưởng hôm nay) ra **trước** khi lấy khóa.
3. `settleCompletedMatch`: đoạn ghi/xóa snapshot cuối dùng `withRoom(roomId)`.

**Vì sao an toàn:** các thao tác chạm nhiều phòng (bảo trì, giải đấu) vẫn dùng `withLock` độc quyền, và
`withLock` chờ mọi `withRoom` đang chạy xong. Vì vậy chúng vẫn loại trừ lẫn nhau với việc bắt đầu và chốt trận
như hiện nay. Hai thao tác trên **cùng một phòng** vẫn tuần tự nhờ sọc theo `roomId`. Khi làm phải rà lại
từng điểm đang dựa vào khóa độc quyền:
- hàng rào `preparedStarts`/`startsInFlight`;
- `pendingRoomRemovals`;
- thứ tự ghi room → kết quả trận của #219.

Ghi kết quả rà vào PR.

### Bước 2: Rút ngắn khóa bộ nhớ trên đường chọn số

1. Gộp 4 lần kiểm tra đầu `handleCommand` (phiên, bảo trì, `preparedRetry`, phòng xếp hạng) vào **một** lần lấy
   khóa. Đây là các kiểm tra chỉ đọc, chạy trước các việc bất đồng bộ (quota, hồ sơ); lần lấy khóa chính vẫn
   kiểm tra lại đúng như hiện tại.
2. Thêm chỉ mục `roomIdByPlayerId`, cập nhật ở mọi chỗ người chơi vào/ra phòng, để `roomFor()` không còn duyệt
   mọi phòng. Có test khẳng định chỉ mục luôn khớp với cách duyệt cũ.
3. `persistRoom()`: gộp 2 lần lấy khóa thành 1.
4. `advanceTimedGames()`: chỉ xét các phòng có hạn sắp tới (giữ một hàng đợi theo hạn: hết giờ, bot, rematch),
   thay vì duyệt mọi phòng mỗi 250 ms.
5. Chuyển việc nặng nhưng thuần (mã hóa JSON của snapshot để lưu) ra ngoài khóa, nếu bước 0 cho thấy đáng kể.
   Chỉ được dựng bản sao bất biến *trong* khóa, rồi encode bên ngoài.
6. `UpdateFcmToken` đang ghi DB (`updateFcmToken`) *trong* lần lấy khóa chính; chuyển ra ngoài khóa như các
   lệnh hồ sơ khác.

### Bước 3 (có điều kiện): Mỗi phòng một khóa

Chỉ làm nếu sau bước 2 vẫn chưa đạt mục tiêu và bước 0 cho thấy `mutex` vẫn là chỗ chờ lớn nhất.

- Mỗi `Room` có `Mutex` riêng, bảo vệ **các trường của phòng** (trạng thái trận, lượt chọn, điểm, rematch,
  `processedRequests`, `sequence`).
- `mutex` toàn cục chỉ còn bảo vệ **sổ đăng ký dùng chung**: `sessionsByPlayerId`, map `rooms`,
  `roomIdByPlayerId`, hàng chờ ghép trận, `preparedStarts`, `pendingCompletedMatches`, giải đấu, lời mời,
  presence.
- **Thứ tự lấy khóa (bắt buộc, để không deadlock):**
  `persistenceMutex` (độc quyền **hoặc** sọc phòng) → `GameEngine.mutex` → khóa phòng.
  - Không bao giờ lấy `mutex` khi đang giữ khóa phòng.
  - Không bao giờ giữ hai khóa phòng cùng lúc. Thao tác nhiều phòng (bảo trì, giải đấu) lấy lần lượt từng
    phòng dưới `mutex`.
  - Không gọi DB khi giữ `mutex` hoặc khóa phòng. Hiện tại gần như đã đúng; ngoại lệ được sửa ở bước 2.
- Đường chọn số: lấy `mutex` thật ngắn để tra phòng và phiên, **nhả**, rồi lấy khóa phòng. Phòng có cờ
  `closed`; nếu phòng bị xóa trong khe giữa hai khóa thì trả `ROOM_NOT_FOUND` như hiện nay.
- Lượt chọn đổi trạng thái chung (người chơi rời phòng, kết thúc trận cần đưa vào `pendingCompletedMatches`)
  ghi lại "việc cần làm", rồi lấy `mutex` **sau khi** nhả khóa phòng, giống cách `HandleResult.completedMatch`
  đang được xử lý bên ngoài khóa.

## Các phương án đã cân nhắc

| Phương án | Lý do không chọn |
| --- | --- |
| Làm bước 3 ngay (khóa từng phòng cho toàn bộ engine) | Chạm gần hết 105 chỗ khóa trong 6.000 dòng. Dễ phá các bảo đảm khó thấy (chốt trận, drain). Có thể không cần nếu bước 1–2 đủ. |
| Actor/channel theo phòng | Phải viết lại kiểu trả `List<Delivery>` đồng bộ của mọi lệnh; rủi ro và công lớn hơn bước 3 mà lợi tương đương. |
| Ghi snapshot trễ (trả lời trước, ghi sau vài trăm ms) | Có thể mất lượt chọn đã xác nhận khi server sập. Đã nêu ở SCL-01 và chưa được chọn. Không cần cho mục tiêu này. |
| Gộp ghi thành một transaction (group commit) | Đã thử ở SCL-01: chậm hơn (218 → 163 lượt/giây). |
| Chỉ nâng gói vCPU | Đã đo ở #221: không tăng sức chịu. |
| Chạy nhiều máy (#222) | Vẫn cần về lâu dài, nhưng tốn tiền và phức tạp hơn nhiều (Redis, định tuyến phòng). Tách khóa làm mỗi máy mạnh hơn trước đã. |

## Các bảo đảm phải giữ nguyên

| Bảo đảm | Cách giữ |
| --- | --- |
| Phục hồi phòng sau khởi động lại | Không đổi định dạng `StoredActiveRoom` và thời điểm ghi; vẫn ghi đồng bộ trước khi trả lời. |
| Chốt trận đúng một lần (#219) | Giữ `settlementsInFlight` và `pendingCompletedMatches` dưới `mutex`; thứ tự ghi room → kết quả không đổi; test #219 phải xanh. |
| Chống trùng request | `processedRequests` vẫn thuộc phòng và đổi dưới cùng khóa với lượt chọn. |
| Thứ tự ghi trong một phòng | Sọc `withRoom(roomId)` tuần tự theo phòng. |
| Drain khi deploy / bảo trì | Bảo trì vẫn dùng khóa ghi độc quyền, nên vẫn chờ mọi lần ghi phòng xong. |
| Trần tiếp nhận (#221) | Không đổi; chỉ cập nhật con số đề xuất trong runbook theo số đo mới. |

## Kiểm thử và nghiệm thu

- Toàn bộ `:server:test` xanh ở mọi bước.
- Test mới:
  - nhiều phòng chọn số đồng thời trên `Dispatchers.Default`, khẳng định kết quả mỗi phòng giống chạy tuần tự;
  - bắt đầu và chốt trận đồng thời ở nhiều phòng, xen với bảo trì và giải đấu;
  - (bước 3) stress thứ tự khóa có hạn thời gian để phát hiện deadlock.
- Đo lại bằng `scripts/load-test-scale.mjs` sau mỗi bước, ghi vào `docs/load-testing.md`.
- **Đạt khi:** ở 4 vCPU, ngưỡng khỏe ≥ 1.000 người, và thông lượng tăng khi thêm lõi (4 vCPU tốt hơn rõ 2 vCPU).
- Cập nhật `FASTTOWIN_ADMISSION_MAX_PLAYERS` đề xuất trong runbook theo số đo mới. Đổi giá trị trên prod là
  việc riêng, cần chủ dự án duyệt.
- Trước khi deploy bước 1 trở đi: chạy thử trên điện thoại thật các luồng trận, kết nối lại giữa trận,
  rematch và giải đấu.

## Hệ quả

- **Tốt:** sức chịu mỗi server tăng mà không tốn thêm tiền; lùi thời điểm phải chạy nhiều máy (#222).
  Bước 0 để lại số đo khóa trên Grafana để theo dõi lâu dài.
- **Xấu:** quy tắc khóa phức tạp hơn. Người sửa engine sau này phải theo thứ tự khóa ở trên; sẽ ghi quy tắc
  này thành chú thích ngay cạnh khai báo `mutex` và `persistenceMutex`.
- Nếu bước 1–2 đã đạt mục tiêu thì bước 3 không làm; ADR này sẽ được cập nhật trạng thái tương ứng.

## Kết quả bước 0–1 (09/12/2026)

Số đo đầy đủ ở `docs/load-testing.md`, mục "#225". Tóm tắt:

1. **Giả thuyết đúng một nửa.** Khóa ghi độc quyền đúng là nơi hàng trăm lượt đứng chờ, và bước 1 xóa được
   hàng chờ này. Nhưng khóa bộ nhớ chung (`mutex`) **không** phải nút thắt: nó chỉ bận 2–22% thời gian.
2. **Hai lỗi lộ ra nhờ bộ đếm, sửa luôn trong cùng PR:**
   - Bắt đầu trận chỉ `tryLock` khóa engine 20 lần rồi bỏ cuộc. Khi đông người, tới 46% lượt bắt đầu trận
     thất bại. Nay sao chép phòng dưới khóa trước khi mở catalog sự kiện, không cần khóa engine bên trong.
   - `PostgresActiveRoomRepository` gọi JDBC thẳng trên luồng request. Khi pool DB đầy, các luồng xử lý bị
     chặn và mọi phòng đứng theo. Nay chạy trên `Dispatchers.IO`, như mọi kho Postgres khác.
3. **Kết quả:** ở 2.000 người (4 vCPU), thông lượng 224 → 455 lượt chọn/giây. Không còn trận nào lỗi khi bắt
   đầu, và lỗi chung từ 1% về 0%. Ở cấu hình production (2 vCPU, pool 4), 1.500 người: lỗi bắt đầu trận
   46% → 0%, lỗi chung 1,2% → 0%.
4. **Chưa đạt mục tiêu ≥ 1.000 người khỏe:** p95 chọn số vẫn 1–3 giây ở 1.000–2.000 người. Nút thắt bây giờ là
   **Postgres**: mỗi lượt chọn số ghi lại toàn bộ snapshot phòng dạng `jsonb`. Postgres dùng hết CPU và pool
   luôn đầy.
5. **Bước 3 (khóa từng phòng) không cần làm**, vì khóa engine không còn ai chờ. Bước 2 (rút ngắn khóa trên
   đường chọn số) cũng sẽ cho rất ít lợi ích, nên tạm để lại.

### Bước tiếp theo (chờ chủ dự án chọn)

Muốn đi tiếp phải giảm **chi phí ghi DB cho mỗi lượt chọn số**. Các hướng, xếp từ an toàn nhất:

| Hướng | Mất dữ liệu khi sập? | Công | Ghi chú |
| --- | --- | --- | --- |
| A. Snapshot nhỏ hơn / lưu dạng text thay vì `jsonb` | Không | 1–2 ngày + migration | Postgres không phải parse `jsonb` mỗi lượt. Phải đổi truy vấn phục hồi quota (`state_json->>'matchId'`) sang cột riêng. |
| B. Chỉ ghi phần thay đổi (bảng lượt chọn, append) | Không | 3–5 ngày | Ghi một dòng nhỏ mỗi lượt; snapshot đầy đủ chỉ khi đổi trạng thái phòng. Phục hồi phải ghép lại. |
| C. Gộp ghi trễ vài trăm ms | Có thể mất vài lượt chọn đã xác nhận | 1–2 ngày | Đã nêu ở SCL-01; chưa được chọn. |
| D. Postgres mạnh hơn | Không | 0 code | Tốn tiền; chỉ đẩy ngưỡng lên một mức. |

Đề xuất: **chưa làm gì thêm lúc này** (dưới 10 người chơi; trần tiếp nhận #221 đang bảo vệ). Deploy PR này
vì nó sửa lỗi thật (bắt đầu trận thất bại khi đông). Khi số người cùng lúc tiến gần 300, làm hướng A rồi đo lại.

> **Cập nhật tối 09/12/2026:** đo bản không ghi snapshot phòng thì độ trễ gần như không đổi. Nút thắt thật là
> cổng khóa nhiệm vụ/đua clan độc quyền trong Postgres, xem **ADR 0002**. Các hướng A–D ở trên không làm.
