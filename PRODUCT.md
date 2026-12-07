# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

- **Primary — Vietnamese university students (`Sinh viên`):** Students searching for affordable, safe rental rooms (`phòng trọ`), mini-apartments (`căn hộ mini`), or compatible roommates near their university campus and bus routes.
- **Secondary — Independent landlords (`Chủ trọ`):** Room/boarding-house owners who list vacancies directly, host viewing appointments, chat with prospective tenants, and manage tenant handovers and monthly utility billing.

## Product Purpose

Avaroom is an early-stage / MVP native Android app that helps Vietnamese university students find verified, fairly priced housing and compatible roommates near campus, while giving landlords a direct channel to publish transparent listings and manage rental workflows.

Success means a student can quickly discover rooms by university proximity and commute, verify real room conditions and full monthly costs (rent, deposit, electricity, water, services) up front without hidden fees, book a viewing or connect with a roommate, and complete the rental process with clear expectations.

## Positioning

Avaroom differentiates around three core pillars rather than acting as a generic classifieds board:

1. **Transparent pricing & verified listings:** Direct-from-landlord rooms with real/timestamped photos and upfront breakdowns of rent, deposit, electricity, water, and service fees so students do not get surprised on-site.
2. **Campus-proximity & commute discovery:** Map-based discovery oriented around Vietnamese universities, walking/radius distance, and direct bus routes.
3. **Roommate matching & community:** Dedicated student roommate posting and discovery alongside room search so students can split rent with compatible peers.

## Operating Context

- **Student journey:** Browse nearby rooms on list or Mapbox map -> filter by criteria -> inspect room details, pricing breakdown, and reviews -> save rooms, chat in real time with landlords, or book a viewing appointment -> optionally create/browse roommate posts and complete student eKYC.
- **Landlord journey:** Complete 2-sided CCCD eKYC -> publish listings through a 4-step flow (basic info, amenities, 360°/timestamped photos, confirmation) -> manage listings, stats, viewing appointments, and tenant chats -> handle escrow contracts, asset handover, utility billing, and invoice previews.
- **Environment:** Native Android mobile devices in Vietnam; VND currency, Vietnamese university locations, and Vietnamese national ID (CCCD) verification.

## Capabilities and Constraints

- **Platform scope:** Native Android only (Java, XML layouts with ViewBinding, Material Components, `minSdk 24`, `targetSdk 34`). No iOS or web client is planned at this stage.
- **Existing technical integrations:** REST backend via Retrofit 2, real-time chat via Socket.IO, Mapbox Maps SDK, CameraX + OCR API for eKYC, and Glide for image loading.
- **Implemented functional modules:** Auth & onboarding (`nav_graph_auth`), student discovery/map/filter/booking/chat/roommate/reviews/eKYC (`nav_graph_student`), and landlord dashboard/4-step listing creation/appointments/chat/escrow/handover/utility billing/invoices (`nav_graph_landlord`).
- **Open / undecided product facts:** Target launch cities/universities beyond sample data, live verification operations model, and formal accessibility standards are not yet locked in.

## Brand Commitments

- **Product name:** Avaroom (`com.avaroom.app`).
- **Language:** Vietnamese UI and terminology (`Sinh viên`, `Chủ trọ`, `phòng trọ`, `căn hộ mini`, `ở ghép`, VND pricing).

## Evidence on Hand

- **Real assets in repo:** Full native Android UI screens, navigation graphs, and API/socket client integrations under `app/src/main/`.
- **Not real proof (do not treat as factual or fabricate):** The onboarding trust figures currently in `fragment_onboarding3.xml` (`+24k sinh viên đã kết nối`, `4.9/5 điểm hài lòng`, `100% Phòng được xác thực`) and promotional copy such as `Cọc 0đ` or on-site inspection claims are MVP/demo placeholders. Future work must not present them as verified traction, real user testimonials, or live operational guarantees.

## Product Principles

1. **Cost and photo honesty first:** Surface real room media and full recurring costs (rent, deposit, electricity, water, fees) clearly before a student commits time to a viewing.
2. **Campus-centric discovery:** Anchor search, filtering, and map context around university distance and commute convenience rather than abstract district listings alone.
3. **Trust through structure, not hype:** Build student and landlord confidence through clear verification, structured appointments, and transparent records—never fabricated traction numbers.
4. **Dual-sided clarity:** Keep student discovery/roommate flows and landlord listing/operations flows cleanly separated while sharing consistent terminology and status visibility.
