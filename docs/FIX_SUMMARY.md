# Tổng hợp 4 Đợt Chuẩn hóa & Vá lỗi Monorepo Avaroom

Tài liệu này tổng hợp toàn bộ các hạng mục đã sửa, vá bảo mật, đồng bộ hợp đồng API và kiểm chứng thực tế qua **4 đợt** trên monorepo `Avaroom/` (`backend/`, `android/`, `admin-web/`).

---

## Đợt 1/4: Chuẩn hóa Monorepo, Config, Migrations & Test Đỏ

### 1. Dọn dẹp cấu trúc Monorepo & Code chết
- Loại bỏ các bản sao lồng ghép và thư mục trùng lặp (`android/admin-web/`, `android/backend/`, `backend/.github/`, `backend/database/migrations/`).
- Xóa `backend/src/services/ai.service.js` (dead code) và gỡ các biến `GEMINI_*` không còn sử dụng trong `backend/src/config/env.js` và `backend/.env.example`.
- Gỡ chuỗi tàn dư tính năng cũ (`"Ảnh (360°/Timestamp)"` → `"Ảnh phòng"` trong `admin-web/src/App.jsx`).
- Thiết lập `.gitignore` ở root và `admin-web/.gitignore`, đồng thời thêm `admin-web/.env.example`.

### 2. Một nguồn sự thật cho PostgreSQL & Bảo mật Env
- Gộp toàn bộ SQL migrations về duy nhất `backend/migrations/`.
- Tắt/xóa `sequelize.sync({ alter: true })` trong `backend/src/config/database.js`, quản lý schema hoàn toàn bằng SQL migrations.
- Siết guard kiểm tra `JWT_SECRET` / `JWT_REFRESH_SECRET` trong `backend/src/config/env.js` để từ chối secret mẫu/yếu khi `NODE_ENV=production`.
- `docker-compose.yml`: bind cổng backend về loopback `127.0.0.1:3000:3000` và bổ sung `HEALTHCHECK`.
- `GET /api/health` (`backend/src/app.js`): thực thi `SELECT 1` trên PostgreSQL (trả `503` nếu DB lỗi).

### 3. Sửa Test "Quả bom hẹn giờ" & Build Android máy trắng
- Sửa ngày cứng quá khứ trong `backend/tests/landlord.profile.test.js` sang ngày tương lai động.
- `android/settings.gradle`: đọc `MAPBOX_DOWNLOADS_TOKEN` theo thứ tự Gradle property → `local.properties` → `System.getenv("MAPBOX_DOWNLOADS_TOKEN")` → chuỗi rỗng.
- `android/app/build.gradle`: kiểm tra keystore rõ ràng cho bản `release`.
- `android/app/src/main/res/xml/network_security_config.xml`: gỡ IP VPS khỏi danh sách cleartext.

---

## Đợt 2/4: Vá Bảo mật, Kiểm duyệt Thật, Quyền riêng tư & Concurrency (`backend/`)

### 1. Kiểm duyệt Phòng & eKYC thật
- **Phòng mới mặc định `PENDING`** (`room.controller.js`): không còn auto-`APPROVED`; các API công khai (`GET /api/rooms`, tìm kiếm, so sánh, recommender) chỉ trả về phòng `APPROVED`.
- **Chặn đặt lịch phòng chưa duyệt** (`appointment.controller.js`): trả `400` nếu phòng không phải `approval_status === 'APPROVED'`.
- **Hàng đợi eKYC Chủ trọ thật** (`id.controller.js`, `ocr.service.js`, `admin.controller.js`):
  - Bỏ tự động kích hoạt `User.status = 'ACTIVE'` khi OCR thấy 12 số + ngày.
  - Siết kiểm tra ngữ cảnh CCCD, lưu ảnh vào thư mục riêng tư `uploads/kyc/` (không expose static).
  - Bổ sung `GET /api/admin/kyc/:userId/image/:side` có xác thực Admin kèm header `X-Content-Type-Options: nosniff`.
- **Chặn trùng MSSV** (`backend/migrations/015_harden_kyc_and_student_code.sql`): thêm partial unique index cho `student_code` (`WHERE student_code IS NOT NULL`) và cột `kyc_rejection_reason`.

### 2. Vá lỗ hổng Bảo mật & Quyền riêng tư
- **Chặn cào SĐT qua Chat** (`chat.controller.js`, `chat.routes.js`): loại bỏ `phone_number` khỏi response hội thoại chat, áp `createConversationLimiter` và kiểm tra ngữ cảnh hợp lệ.
- **Diệt Stored XSS & Lộ Media Chat** (`chat.routes.js`, `chat.controller.js`, `app.js`): kiểm tra magic bytes thực tế (JPEG/PNG/WEBP/GIF), ép đuôi file theo bytes thật, đặt tên UUID, đóng static `/uploads/chat` và phục vụ qua `GET /api/chat/media/:filename` có kiểm tra `isParticipant`.
- **Chặn xóa nhầm ảnh phòng của Chủ trọ khác** (`room.controller.js`): gắn prefix `room_${landlordId}_` khi upload và kiểm tra ownership + ref-count trước khi `unlink`.

### 3. Session, Socket.IO, Concurrency & Audit Trail
- **Socket.IO Kick** (`admin.controller.js`, `socket/chatHandler.js`): ngắt kết nối socket tức thì khi Admin khóa tài khoản / tăng `token_version` và kiểm tra lại trạng thái khi gửi tin nhắn.
- **Refresh Token Reuse Detection** (`auth.controller.js`): phát hiện dùng lại refresh token đã revoked → thu hồi toàn bộ chuỗi phiên; cho phép chủ trọ `INACTIVE` (đang chờ eKYC) refresh token.
- **Auth Hygiene & Rate Limit**: đưa gửi mail OTP ra ngoài DB transaction; `forgot-password` / `resend-otp` trả `200 OK` chung chống dò email; `loginLimiter` tách key theo `IP + email`; thêm `globalApiLimiter`.
- **Concurrency & Admin Audit** (`landlord.controller.js`, `admin.controller.js`, `roommate.controller.js`): bọc `confirm`/`reject`/`complete`/`mark-rented` trong transaction với `LOCK.UPDATE` (`SELECT ... FOR UPDATE`); sửa tìm kiếm `address_detail` → `street_address`; ghi `moderated_by`, `moderated_at`, `rejection_reason`, `resolved_by`; nối bộ lọc `search`, `gender`, `max_price` cho `listActiveRoommatePosts`.

---

## Đợt 3/4: Đồng bộ Hợp đồng API & Sửa Lỗi Chạy Thật (`admin-web/` & `android/`)

### 1. Hoàn thiện `admin-web/`
- **Single-flight Refresh Token & URL an toàn** (`admin-web/src/api.js`): đọc `VITE_API_URL`, lưu `admin_refresh_token`, tự động refresh một luồng khi gặp `401`, thêm `resolveUploadUrl()` và `fetchProtectedBlobUrl()`.
- **Tách component & sửa hợp đồng** (`RoomsTab.jsx`, `KycTab.jsx`, `ReportsTab.jsx`, `UsersTab.jsx`, `App.jsx`):
  - Sửa `r.address_detail` → `r.street_address`, thêm nhập lý do từ chối phòng/eKYC.
  - Bổ sung Tab **Duyệt eKYC** xem ảnh CCCD qua blob URL (có `URL.revokeObjectURL` khi đóng/unmount) và duyệt/từ chối chủ trọ & sinh viên.
  - Bọc toàn bộ action gọi API trong `runAction` (`try/catch`) hiển thị banner lỗi trên UI.
- **ESLint**: cài đặt ESLint + `eslint.config.js` + script `npm run lint` đạt **0 error, 0 warning**.

### 2. Sửa Hợp đồng & Bảo mật trên `android/` (Java)
- **Phân trang lịch hẹn Chủ trọ** (`ApiResponse.java`, `ApiService.java`, `LandlordAppointmentsFragment.java`, `ApiContractRuntimeTest.java`): thêm `total`/`totalPages`, truyền `@Query("page")` & `@Query("limit")` và tải đủ các trang (`limit=50`).
- **Số đếm Tài khoản Sinh viên** (`StudentAccountFragment.java`): đọc `total` từ pagination metadata thay vì `data.size()`, log và hiển thị `--` khi `onFailure`.
- **Bộ lọc Tìm bạn ở ghép** (`RoommateFeedFragment.java`): khớp `search`/`gender`/`max_price`, tự reload khi xóa trắng ô tìm kiếm và thêm null-guard view.
- **Không đá Chủ trọ đang chờ eKYC** (`RetrofitClient.java`, `RetrofitTokenRefreshTest.java`): `403` khi refresh chỉ xóa session nếu là lỗi tài khoản bị khóa/đình chỉ (đã bổ sung 2 unit test xác minh).
- **Siết `TokenManager.java`**: không âm thầm hạ cấp sang `SharedPreferences` plaintext ở bản release (`!BuildConfig.DEBUG`), thay bằng xóa prefs hỏng và giữ trạng thái tạm trong RAM.
- **Ảnh Chat có xác thực** (`LandlordMessageAdapter.java`, `ChatSocketManager.java`): tải `/api/chat/media/...` qua Glide `GlideUrl` kèm `Authorization` header và giữ `message_type`/`media_url` từ Socket.IO.

---

## Đợt 4/4: PostgreSQL Integration Tests Thật, CI 3 Tầng & README

### 1. Migration Runner & Bộ PostgreSQL Integration Tests Thật
- `backend/scripts/run_migrations.js` (`npm run migrate`): chạy toàn bộ 16 file SQL trong `backend/migrations/` với `BEGIN`/`COMMIT` từng file; đã gỡ UTF-8 BOM trong `006_sync_production_schema.sql`.
- `backend/tests/integration/postgres.integration.test.js` (`npm run test:integration`, Supertest + PostgreSQL thật, không mock):
  1. Chạy sạch 16 SQL migrations từ schema trắng + `GET /api/health` trả `200` (`database: "up"`).
  2. Luồng kiểm duyệt phòng (`PENDING` ẩn & chặn đặt lịch → `APPROVED` mở đặt lịch & lưu audit → `REJECTED` chặn đặt lịch).
  3. Concurrency `SELECT ... FOR UPDATE`: 2 request đặt lịch song song → `[201, 409]`; 2 request `mark-rented` song song → `[200, 409]`.
  4. Luồng eKYC chủ trọ (`INACTIVE` → Admin duyệt `ACTIVE`, ảnh CCCD riêng tư `nosniff` + chặn `401`) & unique constraint `student_code` (`23505`).
  5. Security regression: không lộ `phone_number` trong chat, chặn `.html` giả mạo `image/png` (`400`), chặn chủ trọ B gắn/xóa ảnh chủ trọ A (`403`), ban user + refresh token reuse revocation, tìm kiếm `street_address` và lọc `roommate-posts`.

### 2. CI 3 Tầng & Root `README.md`
- `.github/workflows/ci.yml`: 3 job song song `backend-ci` (`postgres:16-alpine` + `npm run migrate` + `npm test` + `npm run test:integration`), `admin-web-ci` (`npm run lint` + `npm run build`), `android-ci` (`./gradlew testDebugUnitTest lintDebug`).
- `README.md`: cập nhật badge CI, sơ đồ kiến trúc Mermaid, Key Engineering Highlights, hướng dẫn chạy từ máy trắng và khung `docs/screenshots/`.

---

## Kết quả Kiểm chứng Cuối cùng

| Thành phần | Lệnh kiểm chứng | Kết quả |
| --- | --- | --- |
| `backend/` (Unit) | `cd backend; npm test` | **EXIT 0** — **81/81 PASS** |
| `backend/` (PG Integration) | `cd backend; npm run test:integration` | **EXIT 0** — **5/5 PASS** (PostgreSQL thật) |
| `admin-web/` | `cd admin-web; npm run lint; npm run build` | **EXIT 0** — 0 error, 0 warning |
| `android/` | `cd android; .\gradlew.bat testDebugUnitTest lintDebug --no-daemon --console=plain` | **EXIT 0** (`BUILD SUCCESSFUL`) |

**Số liệu dự án:** 21 bảng/models PostgreSQL · 16 SQL migrations · 91 REST API endpoints + Socket.IO · 86 backend tests (81 unit + 5 PG integration) · 20 Android unit tests.
