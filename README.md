# Avaroom

Nền tảng tìm phòng trọ, đặt lịch xem phòng, tìm bạn ở ghép và kiểm duyệt chủ trọ dành cho sinh viên — tổ chức theo kiến trúc Monorepo gồm 3 thành phần: **Node.js/PostgreSQL Backend**, **Android Native (Java)** và **React Admin Web**.

> **CI 3 tầng:** Tự động chạy qua [`.github/workflows/ci.yml`](.github/workflows/ci.yml) (Backend + PostgreSQL 16, Admin Web, Android). Cấu hình secret `MAPBOX_DOWNLOADS_TOKEN` trên GitHub Actions để bật đầy đủ job Android.

---

## Kiến trúc hệ thống

```mermaid
flowchart LR
  subgraph Clients
    AND["android/<br/>Android Native (Java, Retrofit, Glide, Socket.IO)"]
    ADM["admin-web/<br/>React 19 + Vite (Moderation Dashboard)"]
  end

  subgraph Backend["backend/ (Node.js + Express)"]
    API["REST API (92 endpoints)<br/>Auth, Rooms, Recommender, Booking, OCR, Admin"]
    WS["Socket.IO Realtime<br/>JWT Handshake + Instant Ban Disconnect"]
    STOR["Local Storage<br/>/uploads/rooms (public)<br/>/uploads/chat & /uploads/kyc (auth-gated)"]
  end

  DB[("PostgreSQL 16<br/>21 tables, 17 SQL migrations<br/>Row-level SELECT ... FOR UPDATE")]

  AND -- "HTTPS REST + Bearer JWT" --> API
  AND -- "WebSocket + JWT" --> WS
  ADM -- "HTTPS REST + Single-flight Refresh" --> API
  API --> DB
  API --> STOR
  WS --> DB
```

---

## Key Engineering Highlights

- **Two-stage Rule-based Room Recommender**: Chấm điểm phòng theo thang 0–100 dựa trên bounding-box + khoảng cách Haversine tới trường đại học, ngân sách biên mềm (soft-boundary budget), khớp tiện ích/thói quen sinh hoạt (xử lý câu phủ định tiếng Việt) và tie-breaking nhất quán.
- **Database Concurrency Control**: Khóa hàng `SELECT ... FOR UPDATE` trong transaction PostgreSQL cho luồng đặt lịch xem phòng (`POST /api/student/appointments`), duyệt/từ chối/hoàn tất lịch hẹn và chốt thuê (`PATCH /api/landlord/appointments/:id/mark-rented`) — được kiểm chứng bằng **PostgreSQL Integration Tests chạy song song (`Promise.all`)** để chặn double-booking và double-renting (`409 Conflict`).
- **Security & Real Moderation**:
  - Hàng đợi kiểm duyệt tin đăng (`PENDING` → `APPROVED`/`REJECTED`, lưu `moderated_by`/`moderated_at`/`rejection_reason`) và hàng đợi kiểm duyệt **eKYC chủ trọ** (chủ trọ giữ `INACTIVE` cho đến khi Admin duyệt).
  - Ảnh CCCD (`uploads/kyc/`) và ảnh chat (`uploads/chat/`) không mở static công khai; kiểm tra **magic bytes** khi upload, ép đuôi file theo bytes thật và phục vụ qua endpoint có kiểm tra quyền kèm `X-Content-Type-Options: nosniff`.
  - Che `phone_number` trong hội thoại chat, kiểm tra quyền sở hữu tệp khi xóa ảnh phòng, **refresh token reuse detection** (thu hồi toàn chuỗi phiên khi phát hiện dùng lại token đã revoke) và ngắt kết nối Socket.IO tức thì khi Admin khóa tài khoản.
  - Android lưu token bằng `EncryptedSharedPreferences` (không âm thầm hạ cấp plaintext ở bản release) và tự động giữ phiên cho chủ trọ đang chờ eKYC.
- **3-Tier Automated CI** ([ci.yml](.github/workflows/ci.yml)): Chạy song song **Backend** (service `postgres:16-alpine` + SQL migrations + unit tests + PostgreSQL integration tests), **Admin Web** (`npm ci`, ESLint 0 lỗi/0 cảnh báo, Vite build) và **Android** (JDK 17 + `./gradlew testDebugUnitTest lintDebug`).

---

## Cấu trúc thư mục

```text
Avaroom/
├── backend/          # Express REST API, Socket.IO, Sequelize models, 17 SQL migrations, unit & PG integration tests
├── android/          # Ứng dụng Android Native (Java, Gradle, Retrofit, Mapbox, Glide)
├── admin-web/        # Admin Dashboard (React 19, Vite 6, ESLint): Dashboard, Duyệt phòng, Duyệt eKYC, User, Report
├── docs/screenshots/ # Ảnh chụp màn hình thực tế của Android & Admin Web
├── docker-compose.yml
└── .github/workflows/ci.yml
```

---

## Hướng dẫn chạy từ máy trắng

### 1. Backend & PostgreSQL (Docker Compose hoặc Local)
```bash
cp backend/.env.example backend/.env
# Chỉnh JWT_SECRET / JWT_REFRESH_SECRET nếu chạy production

# Cách A: Khởi chạy toàn bộ Backend + PostgreSQL qua Docker Compose
docker compose up -d --build

# Cách B: Chạy local với PostgreSQL sẵn có
cd backend
npm ci
npm run migrate
npm run dev
```

Chạy kiểm thử Backend:
```bash
cd backend
npm test                  # Unit tests (81 tests)
npm run test:integration  # Integration tests trên PostgreSQL thật (cần Postgres đang chạy)
```

### 2. Admin Web (`admin-web/`)
```bash
cd admin-web
cp .env.example .env      # Mặc định VITE_API_URL=http://localhost:3000/api
npm ci
npm run dev               # Mở http://localhost:5173
npm run lint && npm run build
```

### 3. Android App (`android/`)
1. Mở thư mục `android/` bằng Android Studio (JDK 17, Android SDK 34).
2. Tạo `android/local.properties`:
   ```properties
   sdk.dir=<đường dẫn Android SDK>
   MAPBOX_DOWNLOADS_TOKEN=<token Mapbox của bạn (nếu cần tải Mapbox SDK)>
   ```
3. Chạy unit test & lint:
   ```bash
   cd android
   ./gradlew testDebugUnitTest lintDebug
   ```

---

## Screenshots

> Đặt ảnh chụp thật vào thư mục `docs/screenshots/` để hiển thị trực tiếp trên GitHub.

### Android App
| Home & Recommender | Room Compare | Map & Room Detail |
| :---: | :---: | :---: |
| ![Android Home](docs/screenshots/android-home-recommender.png) | ![Android Compare](docs/screenshots/android-room-compare.png) | ![Android Map Detail](docs/screenshots/android-map-detail.png) |

### Admin Web Dashboard
| System Overview Dashboard | Room & eKYC Moderation |
| :---: | :---: |
| ![Admin Dashboard](docs/screenshots/admin-dashboard.png) | ![Admin Moderation](docs/screenshots/admin-moderation-ekyc.png) |
