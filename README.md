<p align="center">
  <a href="https://www.uit.edu.vn/" title="University of Information Technology">
    <img src="https://i.imgur.com/WmMnSRt.png" alt="University of Information Technology (UIT)" width="400">
  </a>
</p>

<h1 align="center"><b>Avaroom - Student Rental &amp; Roommate Platform</b></h1>

<p align="center">
  <img src="https://img.shields.io/badge/Android-Java_Native-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img src="https://img.shields.io/badge/Next.js-16-000000?style=for-the-badge&logo=nextdotjs&logoColor=white" />
  <img src="https://img.shields.io/badge/Express.js-Backend-000000?style=for-the-badge&logo=express&logoColor=white" />
  <img src="https://img.shields.io/badge/PostgreSQL-5434-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" />
</p>

---

# **Avaroom: Transparent Student Housing &amp; eKYC Platform**

> **Avaroom** is a full-stack student rental platform connecting **Students** and **Landlords** with transparent pricing, 360°/timestamped room photos, eKYC verification (0-deposit privilege for verified students, CCCD verification for landlords), real-time chat, appointment scheduling, and an internal **Web Admin** portal.

---

## **Project Information**

| Field | Description |
|:--|:--|
| Project | Avaroom (Mobile App + Web Admin + Backend API) |
| Mobile Stack | Android Native (Java), ViewBinding, Navigation Component |
| Web Admin Stack | Next.js (App Router), Tailwind CSS, `pg` (PostgreSQL) |
| Backend Stack | Node.js / Express.js (`avaroom-backend`), PostgreSQL |
| Authentication | JWT Access Token + Refresh Token + OTP + eKYC |
| Roles | Student, Landlord, Admin |
| Deployment | VPS (`20.205.111.212:80` for API, PostgreSQL on port `5434`) |

---

## **Table of Contents**

- [Features](#features)
- [System Architecture](#system-architecture)
- [Repository Structure](#repository-structure)
- [Database Overview](#database-overview)
- [Installation](#installation)
- [Environment Variables](#environment-variables)
- [API Overview](#api-overview)

---

## **Features**

### **Student Features (Android)**

- **Authentication &amp; Onboarding**: 3-step onboarding, register, login, forgot password, OTP verification, password reset.
- **Room Discovery**: search with advanced filters, map view (`/api/rooms/map`), room comparison (`/api/rooms/compare`), AI room recommendations (`/api/recommendations/rooms`), and university-based lookup.
- **Room Details &amp; Booking**: view 360°/timestamped photos, reviews, save rooms, and schedule viewing appointments (check occupied slots, book, cancel, reschedule).
- **Student eKYC (0đ Deposit)**: upload student card / CCCD for verification.
- **Roommate Finder &amp; Chat**: create/manage roommate posts and real-time chat with landlords.

### **Landlord Features (Android)**

- **Landlord eKYC**: 2-sided CCCD verification to unlock room posting.
- **4-Step Room Posting**: basic info, amenities &amp; furniture, 360°/timestamped photo upload (up to 10 images), and publish.
- **Appointment &amp; Review Management**: confirm, reject, complete, or reschedule viewing appointments; reply to student reviews; view landlord stats.

### **Admin Features (Web Admin)**

- **Dashboard**: live counts for pending rooms, pending eKYC submissions, open reports, and total users.
- **Room Moderation (`/rooms`)**: review 360°/timestamped photos, pricing, and approve or reject listings with reasons.
- **eKYC Verification (`/ekyc`)**: review landlord CCCD and student 0đ-deposit submissions, updating `users.ekyc_status` atomically.
- **User &amp; Report Management (`/users-reports`)**: ban/unban users, hide reported rooms, and resolve violation reports.

---

## **System Architecture**

```mermaid
flowchart LR
    Student["Student Android App"] --> API["Express.js Backend (20.205.111.212:80)"]
    Landlord["Landlord Android App"] --> API
    API --> DB["PostgreSQL (VPS :5434)"]

    Admin["Admin Browser"] --> WebAdmin["Next.js Web Admin (web-admin/)"]
    WebAdmin --> DB
```

---

## **Repository Structure**

```text
Avaroom/
|-- app/                        # Android Native (Java) mobile app
|   |-- build.gradle
|   `-- src/main/
|       |-- AndroidManifest.xml
|       |-- java/com/avaroom/app/
|       |   |-- MainActivity.java
|       |   `-- ui/
|       |       |-- auth/       # Onboarding, Login, Register, OTP, Reset Password
|       |       |-- ekyc/       # 2-sided CCCD verification
|       |       |-- student/    # Home, Detail, Map, Filter, Booking, Chat
|       |       `-- landlord/   # Listings, 4-step Post, Appointments
|       `-- res/                # XML layouts, navigation graphs, drawables
|
|-- web-admin/                  # Next.js Web Admin portal
|   |-- app/
|   |   |-- page.tsx            # Admin Dashboard
|   |   |-- login/page.tsx      # Admin Login
|   |   |-- rooms/page.tsx      # Room Moderation
|   |   |-- ekyc/page.tsx       # eKYC Verification
|   |   `-- users-reports/      # User Ban & Violation Reports
|   |-- components/AdminShell.tsx
|   |-- lib/                    # db.ts (pg Pool), auth.ts (HMAC session)
|   |-- schema.sql              # Core PostgreSQL tables for Web Admin
|   `-- .env.example
|
|-- build.gradle
|-- settings.gradle
`-- README.md
```

---

## **Database Overview**

Core PostgreSQL tables used by **Avaroom** &amp; **Web Admin** (`web-admin/schema.sql`):

- `users`: `id`, `full_name`, `phone`, `email`, `password_hash`, `role` (`student` | `landlord` | `admin`), `ekyc_status`, `is_banned`, `created_at`
- `ekyc_submissions`: `id`, `user_id`, `type` (`landlord_cccd` | `student_card`), `front_image_url`, `back_image_url`, `status`, `reject_reason`, `reviewed_at`
- `rooms`: `id`, `landlord_id`, `title`, `price`, `address`, `images_json`, `status` (`pending` | `approved` | `rejected` | `hidden`), `reject_reason`, `created_at`
- `reports`: `id`, `room_id`, `reporter_id`, `reason`, `status` (`open` | `resolved`), `created_at`

---

## **Installation**

### **1. Android App**

1. Open **Android Studio** -> **Open** `Avaroom/`.
2. Wait for Gradle Sync to finish.
3. Run on an Emulator or physical Android device (`Shift + F10`).

### **2. Web Admin (`web-admin/`)**

```bash
cd web-admin
npm install
cp .env.example .env
# Edit .env with your PostgreSQL & Admin credentials
npm run build
npx next start -p 3000
```

---

## **Environment Variables**

`web-admin/.env.example`:

```env
DATABASE_URL="postgresql://DB_USER:DB_PASSWORD@20.205.111.212:5434/avaroom?sslmode=disable"
ADMIN_EMAIL="admin@avaroom.vn"
ADMIN_PASSWORD="changeme123"
ADMIN_SECRET="avaroom-admin-session-secret-change-me"
```

---

## **API Overview (`avaroom-backend`)**

| Module | Base Path | Key Endpoints |
|:--|:--|:--|
| Auth | `/api/auth` | `POST /register`, `POST /login`, `POST /refresh-token`, `GET /me`, `POST /forgot-password`, `POST /verify-otp`, `POST /reset-password` |
| Rooms | `/api/rooms` | `GET /`, `GET /map`, `GET /compare`, `GET /:id`, `GET /:id/reviews`, `POST /`, `POST /upload-images`, `PUT /:id`, `DELETE /:id` |
| Student | `/api/student` | `PUT /profile`, `POST /ekyc`, `POST /reviews`, `GET/POST/PUT /roommate-posts`, `GET/POST/DELETE /saved-rooms`, `GET/POST/PATCH /appointments` |
| Landlord | `/api/landlord` | `POST /ekyc`, `GET/PUT /profile`, `GET /stats`, `GET /reviews`, `PATCH /reviews/:id/reply`, `GET/PATCH /appointments` |
| Chat | `/api/chat` | `GET /unread-count`, `GET/POST /conversations`, `POST /upload-media`, `GET/POST /conversations/:id/messages`, `PATCH /conversations/:id/read` |
| Notifications | `/api/notifications` | `GET /`, `GET /unread-count`, `PATCH /read-all`, `POST /device-token`, `PATCH /:id/read`, `DELETE /:id` |
| Recommendations | `/api/recommendations` | `GET /rooms` |
| Universities | `/api/universities` | `GET /` |
| Reports | `/api/reports` | `POST /`, `GET /me` |
