# Báo cáo kiến trúc phần mềm ECMS

> Bản bổ sung theo hướng dẫn báo cáo cuối kỳ, dựa trên Tai_lieu_kien_truc.docx, bài 2 và mã nguồn QLSKDD. Các yêu cầu tải trong bài 2 là mục tiêu thiết kế; chưa được xem là kết quả đo kiểm nếu chưa có biên bản chạy tải tương ứng.

## Phạm vi và cách đọc báo cáo

Báo cáo này hoàn thiện các mục kiến trúc còn thiếu theo đề cương hướng dẫn: đánh giá phương án, quyết định kiến trúc, các khung nhìn 4+1, công nghệ, luồng nghiệp vụ, vận hành và tài liệu tham khảo. Các chương tổng quan, đặc tả yêu cầu, NFR/QAS và ràng buộc đã có trong tài liệu kiến trúc và bài 2; nội dung tương ứng được giữ làm cơ sở, không viết lại thành yêu cầu mới.

Để thống nhất thuật ngữ, báo cáo phân biệt **kiến trúc mục tiêu** trong bài 2 với **kiến trúc hiện thực** trong repository. Kiến trúc hiện thực là ứng dụng web Client–Server, backend Spring Boot modular monolith, frontend React/TypeScript, MySQL, Redis và RabbitMQ. Hệ thống hiện không triển khai PostgreSQL, ASP.NET Core, cụm HA nhiều máy chủ, SSO, email/S3, Prometheus/Grafana hay worker pool độc lập như một số đoạn mô tả phương án trong tài liệu nguồn. Các thành phần đó chỉ được nêu là phương án mở rộng nếu phù hợp, không phải tính năng đã bàn giao.

# CHƯƠNG 3. PHÂN TÍCH VÀ LỰA CHỌN KIẾN TRÚC PHẦN MỀM

## 3.1. Đánh giá và phân tích các mô hình kiến trúc

### 3.1.1. Đánh giá tổng quan sáu mô hình

| Mô hình | Điểm phù hợp với ECMS | Hạn chế/rủi ro | Đánh giá |
|---|---|---|---|
| Client–Server | Tách giao diện trình duyệt khỏi API; thuận tiện cho điện thoại tại cổng, phân quyền tập trung và triển khai web | Phụ thuộc kết nối mạng và dịch vụ trung tâm | Chọn làm mô hình giao tiếp và triển khai cơ bản |
| Layered/N-tier | Phân tầng API, nghiệp vụ, lưu trữ dễ hiểu, phù hợp nhóm sinh viên | Nếu chia tầng cứng theo kỹ thuật, nghiệp vụ dễ phụ thuộc framework và thay đổi lan rộng | Dùng như nguyên tắc phân lớp bên trong module |
| Modular Monolith | Một backend deploy đơn giản nhưng phân vùng chức năng rõ; giao dịch trực tiếp thuận lợi cho chống điểm danh trùng | Scale độc lập từng module hạn chế; cần giữ ranh giới module để tránh phụ thuộc chéo | Chọn làm hình thức backend hiện tại |
| Microservices | Có thể scale và triển khai từng nghiệp vụ độc lập | Tăng chi phí vận hành, mạng nội bộ, quan sát, giao dịch phân tán; vượt mức cần thiết cho demo và nhóm 5 người | Không chọn trong phạm vi đồ án |
| Event-driven / Message Queue | Tách tiếp nhận yêu cầu check-in khỏi xử lý lưu trữ; giảm ghép nối thời gian giữa API và consumer | Kết quả bất đồng bộ cần polling; phải xử lý lặp, retry, trạng thái lỗi và tính bền vững queue | Dùng cục bộ cho luồng check-in bất đồng bộ qua RabbitMQ |
| Clean Architecture / Component-based | Có thể tách miền nghiệp vụ khỏi điều phối và adapter hạ tầng; hỗ trợ kiểm thử và bảo trì | Tốn công tạo interface/lớp chuyển đổi; nếu áp dụng hình thức mà không giữ dependency rule thì không đem lại lợi ích | Dùng như định hướng tổ chức module, không tuyên bố mọi module đã cô lập hoàn toàn |

### 3.1.2. So sánh phương án tiềm năng theo năm khía cạnh

| Tiêu chí | Modular monolith + queue chọn lọc | Microservices | Monolith phân tầng đơn giản |
|---|---|---|---|
| Đáp ứng nghiệp vụ | Các module event, registration, check-in, statistics nằm chung tiến trình; RabbitMQ hỗ trợ tác vụ check-in async | Tách service theo nghiệp vụ, nhưng cần API nội bộ và xử lý giao dịch phân tán | Hỗ trợ CRUD và check-in, nhưng ranh giới nghiệp vụ dễ mờ |
| Tính nhất quán | Ghi check-in chốt tại MySQL bằng unique registration; queue là cơ chế tiếp nhận, không thay thế ràng buộc DB | Cần idempotency, outbox/saga hoặc cơ chế phối hợp giữa service | Có thể bảo đảm bằng transaction và constraint, nhưng dễ dồn logic vào lớp service lớn |
| Hiệu năng/khả năng mở rộng | Tách consumer và queue; scale nguyên khối hoặc consumer có giới hạn theo hạ tầng | Scale riêng từng service tốt, đổi lại nhiều hop mạng và chi phí vận hành | Scale toàn ứng dụng; dễ đạt giới hạn khi tải lớn |
| Khả năng bảo trì/kiểm thử | Module và package tách theo domain; phù hợp kiểm thử use case và API; cần ngăn phụ thuộc chéo | Mỗi service có thể độc lập nhưng kiểm thử tích hợp và triển khai phức tạp hơn | Dễ bắt đầu, nhưng sửa đổi có thể ảnh hưởng rộng |
| Chi phí/rủi ro vận hành | Phù hợp Docker Compose và nhóm 5 người; Redis/RabbitMQ/MySQL cần cấu hình và theo dõi | Cao: discovery, bảo mật service-to-service, tracing, triển khai nhiều artifact | Thấp nhất lúc đầu, rủi ro tích tụ coupling và khó tách về sau |

## 3.2. Quyết định lựa chọn kiến trúc mục tiêu và cơ sở lập luận

### 3.2.1. Mô hình kiến trúc được lựa chọn

ECMS chọn mô hình **Client–Server, backend Modular Monolith, frontend web phân module**, kết hợp tổ chức theo tầng/port-adapter ở mức vừa đủ. Riêng tiếp nhận check-in có thể chạy bất đồng bộ qua RabbitMQ; MySQL vẫn là nguồn dữ liệu bền vững và là chốt bảo đảm duy nhất. Redis lưu trạng thái yêu cầu/pending và khóa khử lặp thời hạn; không dùng Redis thay thế tính toàn vẹn ở MySQL.

```mermaid
flowchart LR
  U[Người tham gia / Ban tổ chức / Nhân viên] -->|HTTPS, REST JSON| FE[React + TypeScript]
  FE -->|/api/v1| BE[Spring Boot modular monolith]
  BE --> AUTH[Auth]
  BE --> EVT[Events]
  BE --> REG[Registration]
  BE --> QR[QRCode signer]
  BE --> CI[Check-in]
  BE --> STAT[Statistics / Reports]
  AUTH --> DB[(MySQL)]
  EVT --> DB
  REG --> DB
  CI --> DB
  STAT --> DB
  CI -->|pending / dedupe state| REDIS[(Redis)]
  CI -->|async request| MQ[(RabbitMQ durable queue)]
  MQ --> CON[Check-in consumer]
  CON --> CI
  FE -. static site .-> NG[Nginx trong image frontend]
```

### 3.2.2. Cơ sở lựa chọn

- **Khớp quy mô nhóm và cách bàn giao:** một backend và một frontend giúp build/deploy qua Docker Compose; module theo nghiệp vụ chia việc mà không phải vận hành nhiều service.
- **Giữ tính đúng đắn tại nguồn dữ liệu:** `check_in_histories.registration_id` là duy nhất. Giao dịch và bắt lỗi vi phạm unique xử lý tranh chấp, trong khi kiểm tra trước khi ghi cải thiện thông báo thông thường.
- **Tiếp nhận check-in không đồng bộ có trạng thái rõ:** API xác thực chữ ký QR, dành request ID, reserve khóa khử lặp trong Redis, publish RabbitMQ và trả HTTP 202/PENDING; client tra cứu trạng thái. Consumer ghi kết quả cuối và cập nhật Redis.
- **Bảo vệ vé:** payload QR dạng `v1:code:signature`, HMAC-SHA256; chữ ký được so sánh constant-time. QR mang mã vé chứ không nhúng thông tin cá nhân dạng rõ.
- **Giới hạn tuyên bố:** kiến trúc này tạo nền tảng cho tải cao, nhưng ngưỡng 10.000 đọc/phút, 5.000 check-in/phút, burst 5.000, P95/P99 và mục tiêu khôi phục chỉ được xác nhận sau phép thử trên cấu hình và dữ liệu được mô tả ở bài 2.

# CHƯƠNG 4. THIẾT KẾ KIẾN TRÚC CHI TIẾT (4+1 VIEWS) VÀ GIẢI PHÁP CÔNG NGHỆ

## 4.1. Khung nhìn Logic (Logical View)

### 4.1.1. Các miền chức năng

| Module | Trách nhiệm chính | Thành phần/đối tượng tiêu biểu |
|---|---|---|
| Auth | Đăng nhập JWT, hồ sơ, người dùng, vai trò và xác thực request | `AuthController`, `UserController`, `JwtProvider`, `User`, `Role` |
| Events | CRUD sự kiện, loại sự kiện, tìm kiếm/lọc, quyền trên sự kiện | `EventController`, `EventServiceImpl`, `Event`, `EventCategory` |
| Registration | Đăng ký/hủy đăng ký, quản lý người tham gia, cấp mã vé | `RegistrationController`, `RegistrationServiceImpl`, `Registration` |
| QRCode | Ký và xác minh payload QR, tạo ảnh mã | `TicketQrSigner`, `QrCodeUtil` |
| Check-in | Đồng bộ hoặc bất đồng bộ check-in, chống ghi trùng, truy vấn trạng thái | `CheckInController`, `CheckInServiceImpl`, `CheckInAsyncService`, consumer, `CheckInHistory` |
| Statistics | Dashboard, trạng thái tham dự, lọc và xuất CSV | `DashboardServiceImpl`, `ReportServiceImpl` |

### 4.1.2. Thực thể và quan hệ dữ liệu

Các thực thể chính là `User`, `Role`, `Event`, `EventCategory`, `Registration` và `CheckInHistory`. Một event có nhiều registration; registration thuộc một user và một event. Một registration có không quá một check-in history thành công trong phiên bản hiện thực hiện tại. Bảng lịch sử liên kết người thao tác qua `checked_by`; `request_id` duy nhất hỗ trợ idempotency cho yêu cầu queue.

Trong phạm vi hiện thực, chưa có thực thể `Session` hoặc `Gate` và do đó chưa hỗ trợ duy nhất theo từng phiên/nhiều cổng như mô hình bài 2. Tính duy nhất hiện tại là một lượt đăng ký chỉ có một bản ghi check-in cho sự kiện. Nếu cần nhiều phiên, khóa nghiệp vụ và unique constraint phải chuyển sang cặp `(registration_id, session_id)`.

### 4.1.3. Quy tắc miền quan trọng

1. Một user chỉ có một registration cho cùng event (`UNIQUE(event_id,user_id)`).
2. Mã registration là duy nhất.
3. Chỉ registration ACTIVE và thuộc đúng event mới được check-in.
4. Một registration không được có hai history (`UNIQUE(registration_id)`).
5. Chỉ vai trò ADMIN/ORGANIZER được gọi API check-in theo cấu hình controller hiện có.
6. Lỗi sai QR, sai event, đã hủy, đã check-in không tạo history thành công.

## 4.2. Khung nhìn Phát triển (Development View)

### 4.2.1. Cấu trúc triển khai mã nguồn

```text
frontend/src/
  modules/{auth,categories,checkin,dashboard,events,registrations}/
  components/  layouts/  hooks/  configs/
backend/src/main/java/com/qlskdd/
  modules/{auth,events,registration,qrcode,checkin,statistics}/
    application/  domain/  infrastructure/  presentation/
  shared/{config,exception,presentation,...}/
docs/
  api_contract.md  database_schema.sql  deployment.md  test_cases.md
```

Frontend tổ chức theo tính năng, dùng React, TypeScript, Vite và gọi REST API qua client dùng chung. Backend Spring Boot 3.2 / Java 17 chia package theo module; phần lớn module có application, domain, infrastructure và presentation. Spring Data JPA adapter kết nối MySQL; Redis và RabbitMQ được bọc sau port/adapters của luồng check-in.

### 4.2.2. Nguyên tắc phụ thuộc

- Presentation tiếp nhận HTTP, kiểm tra DTO và gọi application service.
- Application điều phối nghiệp vụ; domain chứa entity, enum và quy tắc nghiệp vụ liên quan.
- Infrastructure hiện thực persistence, security, Redis và AMQP.
- Các module có thể dùng một số repository/domain xuyên module trong code hiện tại; do đó đây là modular monolith theo package, chưa phải các module độc lập có build boundary.
- Thay đổi API cần cập nhật frontend, backend và `docs/api_contract.md`; thay đổi schema cần cập nhật entity, migration/schema và ca kiểm thử liên quan.

### 4.2.3. Quy ước kiểm thử và chất lượng mã

Repository có unit/integration tests ở backend và component/page tests ở frontend. Báo cáo không suy diễn độ phủ 80% nếu chưa xuất coverage report. Những thay đổi về check-in cần kiểm tra các trường hợp QR hợp lệ/không hợp lệ, wrong event, registration bị hủy, quét trùng tuần tự và đồng thời, request queue lặp, trạng thái pending/final, quyền truy cập và lỗi Redis/RabbitMQ.

## 4.3. Khung nhìn Tiến trình (Process View)

### 4.3.1. Mục tiêu thiết kế

Luồng check-in phải xác minh mã, tránh gửi lặp, chỉ tạo tối đa một kết quả thành công và cho giao diện biết yêu cầu đã tiếp nhận hay đã hoàn tất. RabbitMQ tách tiếp nhận khỏi xử lý ghi; Redis lưu trạng thái ngắn hạn; MySQL lưu kết quả chuẩn.

### 4.3.2. Luồng bất đồng bộ hiện thực

```mermaid
sequenceDiagram
  actor Staff as Nhân viên/BTC
  participant UI as React UI
  participant API as CheckInController
  participant QR as TicketQrSigner
  participant R as Redis adapter
  participant Q as RabbitMQ
  participant W as CheckIn consumer
  participant DB as MySQL
  Staff->>UI: Quét QR
  UI->>API: POST /api/v1/check-in (signed QR, eventId)
  API->>QR: verifyAndReadCode
  QR-->>API: code hoặc từ chối
  API->>R: reserve(requestId, code + eventId)
  R-->>API: requestId đã reserve / request đang có
  API->>Q: publish CheckInMessage
  Q-->>API: broker nhận message
  API-->>UI: HTTP 202, trạng thái PENDING, requestId
  Q->>W: chuyển message
  W->>DB: kiểm tra registration và ghi history trong transaction
  DB-->>W: SUCCESS hoặc xung đột/quy tắc nghiệp vụ
  W->>R: lưu trạng thái cuối
  UI->>API: GET /api/v1/check-in/requests/{requestId}
  API->>R: đọc trạng thái
  R-->>UI: PENDING / SUCCESS / ALREADY_CHECKED_IN / REJECTED
```

### 4.3.3. Cơ chế đồng thời, idempotency và xử lý lỗi

- Redis `SET NX` reserve dấu khử lặp theo digest mã vé/sự kiện và lưu request state có TTL (mặc định 24 giờ). Quét lặp khi request đầu đang xử lý nhận lại request ID/trạng thái cũ.
- Publisher gửi message vào durable queue `qlskdd.checkin.requests`; queue cấu hình dead-letter/retry queue với TTL 3 giây. Việc xác nhận API là **đã tiếp nhận vào queue**, không đồng nghĩa đã ghi thành công check-in.
- Consumer gọi service trong transaction. MySQL unique constraint trên registration là chốt cuối; xử lý request ID đã ghi giúp nhận biết message lặp. Nếu đã có bản ghi khác, trả `ALREADY_CHECKED_IN`.
- Khi Redis không reserve/đọc/ghi được hoặc publisher không gửi được, API từ chối tiếp nhận với HTTP 503. Điều này tránh trả thành công giả khi không có vùng lưu trạng thái/queue khả dụng.
- Nếu DB lỗi sau khi message được đưa vào queue, message có thể được retry theo cấu hình broker/container. Không có cơ chế outbox phân tán giữa RabbitMQ và MySQL; cần đối chiếu log/queue và kiểm tra tình huống crash để xác định mức bảo đảm thực tế.
- Có đường đồng bộ/legacy tùy cấu hình `app.checkin.async.enabled`; báo cáo triển khai/demo cần ghi rõ profile và giá trị config, vì HTTP response của hai mode khác nhau.

### 4.3.4. Background jobs

Tác vụ nền hiện có là consumer RabbitMQ xử lý check-in bất đồng bộ và cập nhật trạng thái Redis. Worker nhập CSV như mô tả thiết kế bài 2 chưa thấy trong mã nguồn được kiểm tra và không được ghi là đã triển khai. Các công việc như dọn TTL do Redis thực hiện; báo cáo đối soát CSV được tạo theo yêu cầu API, không phải lịch nền.

## 4.4. Khung nhìn Vật lý / Triển khai (Physical / Deployment View)

### 4.4.1. Môi trường demo hiện tại

```mermaid
flowchart TB
  B[Trình duyệt desktop / mobile] -->|HTTP(S) tùy môi trường| N[Nginx trong frontend container]
  N -->|/api/v1 proxy| A[Backend Spring Boot :8080]
  A -->|JDBC| M[(MySQL 8.4)]
  A -->|Redis protocol| R[(Redis 7.4)]
  A -->|AMQP| Q[(RabbitMQ 3.13)]
  A --> C[Check-in consumer trong backend]
  Q --> C
  M --- MV[(Named volume mysql_data)]
  R --- RV[(Named volume redis_data)]
  Q --- QV[(Named volume rabbitmq_data)]
```

Docker Compose định nghĩa MySQL, Redis, RabbitMQ, backend và frontend. Frontend được phục vụ bởi Nginx và proxy `/api/` tới backend. MySQL/Redis/RabbitMQ dùng network nội bộ; giao diện quản lý RabbitMQ và cổng ứng dụng được publish theo compose. Đây là topology đơn host cho phát triển/demo, không phải deployment HA.

### 4.4.2. Kết nối và phân vùng mạng

Client truy cập frontend qua cổng web đã cấu hình; frontend chuyển REST API đến backend. Backend chỉ gọi các dịch vụ dữ liệu qua network Docker. Cấu hình triển khai cần TLS ở điểm kết thúc công khai, secrets lấy từ environment/secret store, firewall chỉ mở cổng cần thiết và không publish MySQL/Redis ra mạng người dùng. Trong cấu hình compose hiện tại MySQL không publish 3306; RabbitMQ management publish 15672 để quản trị demo, nên cần giới hạn truy cập nếu đặt trên máy có thể truy cập từ ngoài.

### 4.4.3. Dự phòng, sao lưu và phục hồi

Named volume giữ dữ liệu qua `docker compose down` thông thường nhưng không phải bản sao lưu. Không có MySQL replica/automatic failover trong cấu hình hiện tại. Vận hành cần lập backup định kỳ MySQL (dump nhất quán hoặc backup phù hợp), lưu bản backup ngoài host, bảo vệ credential và diễn tập restore. Redis và RabbitMQ có persistence/volume cấu hình, nhưng trạng thái pending cần được coi là trạng thái vận hành; cần kiểm tra replay/đối soát khi khôi phục. Mục tiêu phục hồi và RPO/RTO phải được đo, không thể suy ra từ việc có volume.

### 4.4.4. Giám sát

Trong phạm vi repository, healthcheck Docker kiểm tra tiến trình MySQL, Redis và RabbitMQ; Spring cung cấp log ứng dụng. Prometheus/Grafana, distributed tracing, cảnh báo queue depth và dashboard vận hành chưa được xác nhận là cấu hình triển khai. Trước khi chạy tải thực tế, tối thiểu cần thu thập CPU/RAM, response time theo percentile, lỗi HTTP, throughput, connection pool, độ dài queue, retry/DLQ, Redis availability, DB lock/deadlock và độ trễ cập nhật trạng thái.

## 4.5. Khung nhìn Kịch bản (Scenario View)

| Kịch bản | Luồng kiến trúc | Kết quả/điểm kiểm soát |
|---|---|---|
| Đăng nhập | UI → Auth API → kiểm tra credential → phát JWT → client dùng bearer token | Endpoint có xác thực/phân quyền; token và secret không ghi vào báo cáo/log công khai |
| Tạo sự kiện | Organizer → Event API → validation/service → repository → MySQL | Kiểm tra trạng thái, thời gian, sức chứa và quyền theo code hiện hành |
| Đăng ký và nhận QR | Participant → Registration API → unique registration → lưu MySQL → signer/QR utility | Một registration/user/event; mã QR ký HMAC; payload không chứa PII rõ |
| Check-in hợp lệ | UI quét → verify QR → Redis reserve → RabbitMQ → consumer → transaction MySQL → Redis final | API async trả 202/PENDING; DB unique ngăn hai success |
| Check-in trùng | Yêu cầu trùng khi pending lấy state cũ; nếu tới worker/DB sau khi đã ghi thì constraint phát hiện | Trả trạng thái hiện có hoặc ALREADY_CHECKED_IN; một history duy nhất |
| QR sai hoặc sai event | Verify chữ ký hoặc lookup/so event trong service | Bị từ chối; không tạo history success |
| Thống kê/xuất CSV | Dashboard/report API → query aggregate MySQL → JSON/CSV | Kết quả phản ánh truy vấn DB; độ trễ 2 giây chỉ là yêu cầu mục tiêu cần kiểm chứng |
| Hạ tầng queue/Redis lỗi | API phát hiện không reserve/publish được | Trả 503 và hướng dẫn thử lại; không xác nhận điểm danh đã hoàn tất |

## 4.6. Đề xuất giải pháp công nghệ

### 4.6.1. Stack hiện thực

| Thành phần | Công nghệ trong repository | Vai trò |
|---|---|---|
| Backend | Java 17, Spring Boot 3.2, Spring Web, Security, Validation, Data JPA | REST API, nghiệp vụ, JWT, persistence |
| Frontend | React 18, TypeScript, Vite, Tailwind CSS | Giao diện quản trị/người dùng và scanner trên trình duyệt |
| CSDL | MySQL 8.4 | Dữ liệu nghiệp vụ và ràng buộc toàn vẹn |
| Cache/trạng thái | Redis 7.4 | Pending state và reserve khử lặp check-in |
| Message broker | RabbitMQ 3.13 | Hàng đợi bền vững check-in async và retry queue |
| QR | ZXing và HMAC-SHA256 signer | Tạo ảnh QR, xác minh tính toàn vẹn payload |
| Đóng gói | Docker, Docker Compose, Nginx | Môi trường nhất quán và phục vụ/proxy frontend |
| API/tài liệu | Springdoc OpenAPI, Postman collection, Markdown docs | Khám phá và kiểm tra API |
| Kiểm thử | Spring Boot Test/JUnit, frontend test tooling | Unit/integration và UI/component tests |

### 4.6.2. Mức độ đáp ứng yêu cầu và giới hạn

| Yêu cầu | Cơ chế hiện thực | Trạng thái đánh giá |
|---|---|---|
| Đăng ký duy nhất, không vượt sức chứa | Transaction/service validation và unique `(event_id,user_id)` | Có cơ chế trong code/schema; kiểm thử theo ca nghiệp vụ |
| QR chống sửa đổi | HMAC-SHA256; constant-time signature comparison | Có trong code |
| Check-in không ghi trùng | Pre-check, transaction, unique `registration_id`, unique `request_id` | Có cơ chế; phạm vi hiện tại một check-in/registration, chưa theo session/gate |
| Tiếp nhận async | Redis state/dedupe + durable RabbitMQ queue + consumer | Có trong repo; queue/Redis outage trả 503 |
| Hiệu năng theo tải 2 | Redis/RabbitMQ, query/pagination, DB indexes/constraints | Chưa xác nhận đạt ngưỡng nếu không có kết quả k6 trên cấu hình đo |
| DB outage vẫn trả success không mất dữ liệu | Queue xử lý bất đồng bộ | Chỉ an toàn trong các tình huống broker giữ message; chưa có bằng chứng bài test DB outage, outbox/HA hoặc khôi phục toàn cụm |
| Nhiều phiên/cổng | Bài 2 mô tả target | Chưa hiện thực đầy đủ: schema hiện chưa có Session/Gate |
| Độ phủ lõi ≥80% | Bài 2 đặt mục tiêu | Không kết luận đạt nếu thiếu báo cáo coverage |
| Monitoring/HA | Đề xuất kiến trúc mở rộng | Chưa có Prometheus/Grafana, replica DB, HA LB trong compose hiện tại |

### 4.6.3. Kết luận lựa chọn

Stack hiện thực phù hợp xây dựng và demo theo một host, có cấu trúc module nghiệp vụ, check-in queue và ràng buộc dữ liệu làm cơ sở bảo vệ tính đúng đắn. Để nghiệm thu các NFR cao của bài 2, cần bổ sung phép đo tải có cấu hình tái lập, kiểm thử mất kết nối MySQL/Redis/RabbitMQ, xác minh độ bền message và báo cáo coverage. Các kết quả phải ghi đúng cấu hình, dataset, thời gian phát tải, percentile và tỷ lệ lỗi.

## 4.7. Đặc tả chi tiết luồng nghiệp vụ trọng tâm

### 4.7.1. Check-in QR bất đồng bộ

**Tiền điều kiện:** Nhân viên đã đăng nhập với vai trò được phép; sự kiện còn hiệu lực theo quy tắc ứng dụng; QR có định dạng được phát hành; các dịch vụ cần thiết đang sẵn sàng.

**Luồng chính:**

1. Nhân viên mở màn hình quét trên thiết bị và quét QR.
2. Frontend gửi payload đã ký và `eventId` tới `POST /api/v1/check-in`.
3. Controller kiểm tra xác thực/phân quyền và chọn mode async nếu bean được bật.
4. `TicketQrSigner` xác minh HMAC và lấy code; payload sai bị từ chối.
5. Service tạo `requestId`; Redis reserve theo digest của code/event và ghi trạng thái `PENDING` có TTL.
6. Nếu đã có yêu cầu cùng vé/sự kiện, API trả request/state hiện có thay vì phát message mới.
7. Publisher gửi message gồm request ID, code, event ID và checker ID vào queue durable.
8. API trả HTTP 202 cùng request ID/trạng thái pending; UI hiển thị “đã tiếp nhận, đang xử lý”.
9. Consumer kiểm tra registration tồn tại, đúng event, còn ACTIVE và chưa có history; sau đó ghi history trong transaction.
10. DB unique constraint bảo vệ trường hợp cạnh tranh; consumer lưu kết quả cuối vào Redis.
11. UI gọi endpoint trạng thái để lấy `SUCCESS`, `ALREADY_CHECKED_IN`, `INVALID_TICKET`, `WRONG_EVENT` hoặc trạng thái bị từ chối; hiển thị kết quả cho nhân viên.

**Ngoại lệ:**

- QR sai chữ ký: từ chối trước khi publish; không đổi dữ liệu.
- Không tìm thấy registration, sai event hoặc registration đã hủy: trả kết quả nghiệp vụ tương ứng; không tạo history success.
- Đã check-in: trả kết quả trùng; DB vẫn chỉ có một history.
- Redis không sẵn sàng: không thể reserve/truy vấn state, trả 503.
- RabbitMQ không nhận message: release trạng thái reserve nếu có thể, trả 503; TTL là dọn dẹp dự phòng.
- DB/consumer lỗi tạm thời: broker retry theo cấu hình hiện hành; UI có thể còn thấy PENDING. Quy trình DLQ, cảnh báo và xử lý message cuối cùng cần được kiểm chứng khi vận hành.

**Hậu điều kiện:** Khi trả `SUCCESS`, có đúng một history trong MySQL; khi trả từ chối, không phát sinh history success mới. HTTP 202 chỉ xác nhận yêu cầu đã được tiếp nhận, không phải kết quả nghiệp vụ cuối.

### 4.7.2. Quy tắc kiểm thử nghiệm thu luồng

- Hai request đồng thời cùng mã và event tạo tối đa một history.
- Gửi lại message có cùng request ID không tạo bản ghi thứ hai.
- Cùng QR nhưng event khác bị từ chối.
- QR sửa chữ ký bị từ chối trước publish.
- Khi Redis hoặc broker ngừng, API không trả trạng thái thành công giả.
- Sau khi consumer hoàn tất, status endpoint phản ánh kết quả cuối.
- Thử mô phỏng DB ngắt/kết nối lại và đối soát từng request ID với từng history, không chỉ so tổng số lượng.

# TÀI LIỆU THAM KHẢO

1. Hệ thống quản lý điểm danh tại sự kiện bài 2, tài liệu nhóm, bản DOCX do người dùng cung cấp.
2. Tài liệu kiến trúc ECMS, bản DOCX do người dùng cung cấp.
3. Hướng dẫn báo cáo cuối kỳ sinh viên, bản DOCX do người dùng cung cấp.
4. Repository QLSKDD: `README.md`, `docker-compose.yml`, `backend/pom.xml`, `backend/src/main/java/com/qlskdd/modules/`, `frontend/package.json`, `docs/database_schema.sql`, `docs/deployment.md`, `docs/test_cases.md`.
5. Bass, L., Clements, P., Kazman, R. *Software Architecture in Practice*, 4th ed., Addison-Wesley, 2021.
6. Clements, P. et al. *Documenting Software Architectures: Views and Beyond*, 2nd ed., Addison-Wesley, 2010.
7. Spring Boot Reference Documentation, https://docs.spring.io/spring-boot/.
8. RabbitMQ Documentation, https://www.rabbitmq.com/docs.
9. Redis Documentation, https://redis.io/docs/.
10. MySQL Reference Manual, https://dev.mysql.com/doc/.
11. Mermaid Documentation, https://mermaid.js.org/.

---

## Việc cần nhóm xác nhận trước khi nộp

- Điền tên đề tài chính thức, trường/khoa, giảng viên, thành viên và bảng phân công thực tế; thông tin này không suy đoán từ mã nguồn.
- Cập nhật danh mục hình/bảng và số trang sau khi ghép vào mẫu Word của trường.
- Nếu báo cáo cuối kỳ yêu cầu ảnh giao diện, đưa các ảnh trong `docs/screenshots/` vào phụ lục.
- Đồng bộ bài 2 và phần kiến trúc về phạm vi phiên/cổng: code hiện tại chưa có Session/Gate; quyết định bổ sung hay mô tả giới hạn đồ án.
- Chỉ ghi kết quả tải/coverage/khả dụng khi đã chạy và lưu hồ sơ phép đo thực tế.
