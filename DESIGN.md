---
name: Avaroom
description: Honest, campus-centric native Android housing system built around transparent pricing and scannable trust.
colors:
  deep-navy: "#0D1C2E"
  ink-black: "#040505"
  price-crimson: "#B51822"
  blush-tint: "#FFDAD7"
  verified-emerald: "#10B981"
  emerald-tint: "#DCFCE7"
  rating-amber: "#F59E0B"
  ice-tint: "#EFF4FF"
  warm-cream: "#FDF9F2"
  cool-ice: "#F8F9FF"
  surface-white: "#FFFFFF"
  text-charcoal: "#1A202C"
  text-slate: "#45474C"
  text-muted: "#718096"
  border-warm: "#E6E2DB"
  border-cool: "#E2E8F0"
  chip-mist: "#F0F4F8"
typography:
  display:
    fontFamily: "Roboto, sans-serif"
    fontSize: "24px"
    fontWeight: 700
    lineHeight: 1.25
    letterSpacing: "-0.01em"
  headline:
    fontFamily: "Roboto, sans-serif"
    fontSize: "18px"
    fontWeight: 700
    lineHeight: 1.3
    letterSpacing: "0em"
  title:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16px"
    fontWeight: 700
    lineHeight: 1.35
    letterSpacing: "0em"
  body:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.45
    letterSpacing: "0em"
  label:
    fontFamily: "Roboto, sans-serif"
    fontSize: "11px"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "0.08em"
rounded:
  md: "12px"
  lg: "20px"
  xl: "24px"
  full: "100px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
components:
  button-primary:
    backgroundColor: "{colors.deep-navy}"
    textColor: "{colors.surface-white}"
    typography: "{typography.title}"
    rounded: "{rounded.md}"
    height: "54px"
    padding: "0 20px"
  button-secondary:
    backgroundColor: "{colors.warm-cream}"
    textColor: "{colors.text-charcoal}"
    typography: "{typography.title}"
    rounded: "{rounded.md}"
    height: "54px"
    padding: "0 20px"
  input-field:
    backgroundColor: "{colors.surface-white}"
    textColor: "{colors.ink-black}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    padding: "12px 16px"
  chip-pill:
    backgroundColor: "{colors.chip-mist}"
    textColor: "{colors.ink-black}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    padding: "6px 12px"
  room-card:
    backgroundColor: "{colors.surface-white}"
    textColor: "{colors.text-charcoal}"
    rounded: "{rounded.lg}"
    padding: "16px"
  bottom-nav:
    backgroundColor: "{colors.surface-white}"
    textColor: "{colors.text-slate}"
    typography: "{typography.label}"
    height: "60px"
---

# Design System: Avaroom

## Overview

**Creative North Star: "The Verified Campus Ledger"**

Avaroom is designed as a crisp, honest, structured housing dossier for Vietnamese university students and independent landlords. Rather than mimicking the chaotic density of traditional classifieds boards, every screen organizes rent, utility rates, campus distance, and verification status into calm, scannable blocks where facts are never buried.

The visual language balances approachability with operational clarity through a deliberate dual-canvas split: welcoming Warm Cream frames onboarding and authentication, while Cool Ice backs high-frequency discovery, map, booking, and landlord management flows. Crisp white cards, solid Deep Navy primary actions, and disciplined Price Crimson accents create a grounded, calm atmosphere that lets real room photography and transparent pricing speak for themselves.

We explicitly reject cluttered classifieds-board density, neon promotional banners, and fake-urgency badges. Trust is earned through clear structure, legible numbers, and restrained visual hierarchy.

**Key Characteristics:**
- Dual-canvas architecture: Warm Cream for welcome/auth, Cool Ice for operational student and landlord flows
- Solid Deep Navy primary CTAs and high-contrast Ink Black active states
- Price Crimson reserved strictly for rent figures, price tags, and urgent alerts
- Generously rounded white cards (20dp–24dp) paired with pill-shaped fact chips
- Layered, structural depth using 1dp hairline borders by default and Material elevation only on interactive cards and navigation

## Colors

A grounded, high-contrast palette built on crisp white cards over two calm neutral canvases, anchored by Deep Navy authority and Price Crimson financial clarity.

### Primary
- **Deep Navy** (`deep-navy`): Primary action buttons, brand anchors, and key interactive headers across both student and landlord modules.
- **Ink Black** (`ink-black`): Active navigation states, active role-switcher pills, dark overlay badges, and highest-emphasis headings.

### Secondary
- **Price Crimson** (`price-crimson`): Reserved for monthly rent figures, price tags, and critical warnings so financial information is immediately scannable without visual noise.
- **Blush Tint** (`blush-tint`): Soft background tint for crimson-accented chips and alert highlights.

### Tertiary
- **Verified Emerald** (`verified-emerald`): Verification badges, online status indicators, and booking confirmation states, paired with **Emerald Tint** (`emerald-tint`) for soft pill surfaces.
- **Rating Amber** (`rating-amber`): Star ratings and pending appointment indicators.
- **Ice Tint** (`ice-tint`): Highlighted info cards, selected booking slots, and subtle section callouts on operational screens.

### Neutral
- **Warm Cream** (`warm-cream`): Primary canvas for onboarding, authentication, and the base Android window background.
- **Cool Ice** (`cool-ice`): Operational canvas for student discovery, room details, filters, booking, and landlord management screens.
- **Surface White** (`surface-white`): Elevated cards, inputs, bottom navigation bar, and content containers.
- **Text Charcoal** (`text-charcoal`): Primary card titles and secondary button labels.
- **Text Slate** (`text-slate`): Body descriptions, inactive bottom-navigation labels, and supporting metadata.
- **Text Muted** (`text-muted`): Captions, uppercase micro-headers, and placeholder text.
- **Border Warm** (`border-warm`) / **Border Cool** (`border-cool`): 1dp hairline borders and section dividers matched to their respective Warm Cream or Cool Ice canvas.
- **Chip Mist** (`chip-mist`): Default neutral fill for unselected pill chips and quick-discovery tags.

### Named Rules
**The Price Crimson Rule.** Reserve Price Crimson exclusively for rent numbers, price tags, and critical warnings. Never use it for generic primary buttons or decorative banners—its rarity makes prices scannable in a single glance.

**The Dual-Canvas Rule.** Use Warm Cream for onboarding and authentication flows, and Cool Ice for operational student and landlord screens. Keep cards crisp Surface White on both canvases so hierarchy stays consistent across modules.

## Typography

**Display Font:** Roboto (`sans-serif`)
**Body Font:** Roboto (`sans-serif`)
**Label/Mono Font:** Roboto (`sans-serif`, uppercase with wide tracking for micro-headers)

**Character:** Native Android Roboto delivers clean Vietnamese diacritic legibility at every size, relying on bold weight contrast and tight, predictable sizing rather than decorative display faces.

### Hierarchy
- **Display** (700, 24sp–28sp, 1.25 line-height): Onboarding headlines (28sp) and top-level screen titles (24sp, `TextAppearance.Avaroom.Display`).
- **Headline** (700, 18sp, 1.3 line-height): Section headers and major card group titles (`TextAppearance.Avaroom.Headline2`).
- **Title** (700, 16sp, 1.35 line-height): Room card titles, primary button labels, and modal titles (`TextAppearance.Avaroom.TitleMedium`).
- **Body** (400 / 700, 14sp, 1.45 line-height): Primary descriptions, listing details, and form inputs (`BodyRegular` / `BodyBold`), with 12sp (`BodySmall`) for secondary metadata.
- **Label** (700, 11sp, 0.08em letter-spacing, uppercase when used as micro-headers): Bottom navigation labels, pill chips, verified badges, and uppercase section eyebrows (`Caption`).

### Named Rules
**The Diacritic Breathing Room Rule.** Pair Vietnamese display and body copy with generous line spacing (at least 3–4dp extra line spacing on multi-line titles and descriptions) so stacked diacritics never collide across lines.

## Layout

Avaroom uses a single-column native mobile layout designed for portrait Android screens (`minSdk 24`–`targetSdk 34`). Screen containers apply `24dp` horizontal padding on onboarding/auth screens and `16dp` horizontal padding on dense operational lists and cards. Vertical rhythm follows a `4dp` base grid (`8dp`, `12dp`, `16dp`, `24dp`), with `16dp` vertical spacing between stacked room cards and a persistent `60dp` bottom navigation bar anchoring top-level student and landlord tabs.

## Elevation & Depth

Avaroom uses a layered, structural depth model. Surfaces stay flat with `1dp` hairline borders (`border-warm` or `border-cool`) by default, relying on Surface White cards against Warm Cream or Cool Ice canvases for primary separation. Material drop shadows are reserved strictly for interactive elevation cues and persistent chrome.

### Shadow Vocabulary
- **Subtle Card Lift** (`elevation: 2dp` / `box-shadow: 0 2px 6px rgba(13, 28, 46, 0.06)`): Static preview cards and onboarding hero cards.
- **Interactive Listing Lift** (`elevation: 6dp` / `box-shadow: 0 6px 16px rgba(13, 28, 46, 0.10)`): Tappable room listing cards in discovery feeds.
- **Persistent Bar Lift** (`elevation: 8dp` / `box-shadow: 0 -2px 12px rgba(13, 28, 46, 0.08)`): The `60dp` bottom navigation bar and sticky bottom CTA bars.

### Named Rules
**The Structural Lift Rule.** Keep informational containers flat with a `1dp` border. Reserve `6dp`–`8dp` Material elevation for tappable listing cards and persistent navigation bars so elevation always signals interactivity or chrome.

## Shapes

Form language is confident and approachable, stepping cleanly from crisp functional controls to generous content containers:
- **Controls (12dp radius):** Primary buttons, secondary buttons, and text inputs use `12dp` corners for a grounded, tactile touch target.
- **Listing Cards (20dp radius):** Interactive room cards use `20dp` corners to soften dense photo-and-metadata blocks.
- **Hero & Preview Cards (24dp radius):** Onboarding preview cards and major feature containers use `24dp` corners.
- **Pills & Badges (100dp / full radius):** Filter chips, utility rate badges, verified shields, and pagination indicators are fully rounded pills.

## Components

Confident and scannable: solid navy primary CTAs, generous rounded cards (20–24dp), and pill badges that surface key facts at a glance.

### Buttons
- **Shape:** Grounded rectangle (`12dp` radius), `54dp` full-width height on primary flows.
- **Primary:** Solid Deep Navy fill (`deep-navy`), Surface White bold text (`15sp`–`16sp`), no uppercase transform (`textAllCaps="false"`).
- **Hover / Focus / Press:** Ripple feedback via Android `selectableItemBackground` with slight surface darkening on press.
- **Secondary:** Warm Cream fill (`warm-cream`) with a `1.5dp` Text Charcoal stroke (`text-charcoal`) and bold dark text.

### Chips
- **Style:** Full pill (`100dp` radius), `Chip Mist` (`chip-mist`) fill with Ink Black bold `11sp`–`12sp` text, `10dp`–`12dp` horizontal padding and `4dp`–`6dp` vertical padding.
- **State:** Active/selected chips switch to solid Ink Black (`ink-black`) with white text, or Ice Tint (`ice-tint`) for soft selection highlights; media-overlay chips use translucent dark fills (`#99000000`) with white text.

### Cards / Containers
- **Corner Style:** `20dp` radius on interactive room cards; `24dp` radius on hero and preview containers.
- **Background:** Crisp Surface White (`surface-white`).
- **Shadow Strategy:** `6dp` elevation on tappable room cards; `2dp` elevation or `1dp` hairline border (`border-cool`) on static containers.
- **Internal Padding:** `16dp` on listing cards; `20dp` on hero preview cards.

### Inputs / Fields
- **Style:** Surface White fill (`surface-white`), `1dp` Border Cool stroke (`border-cool`), `12dp` radius, `12dp 16dp` internal padding.
- **Focus:** Border shifts to Deep Navy (`deep-navy`) to indicate active input.
- **Error / Disabled:** Error states use Price Crimson (`price-crimson`) border and helper text; disabled slots drop opacity to 30%.

### Navigation
- **Bottom Navigation Bar:** `60dp` height, Surface White background, `8dp` elevation, 4 equal-weight tabs (`Trang chủ`, `Lân cận`, `Tin nhắn`, `Tài khoản` for students; mirrored 4-tab structure for landlords). Each tab pairs a `22dp` icon with an `11sp` label: active tab uses Ink Black (`ink-black`) bold; inactive tabs use Text Slate (`text-slate`) regular. Unread chat counts display in a `16dp` crimson pill badge at top-end of the icon.

### Room Listing Card
The signature discovery component: a `20dp`-rounded Surface White card with `6dp` elevation, a `180dp` full-bleed `centerCrop` photo header carrying a top-left dark verified pill (`Đã xác thực`), a top-right `32dp` circular save button, and bottom-left/right translucent dark overlay pills for area (`m²`) and rating, followed by a `16dp`-padded body displaying room title, Price Crimson monthly rent, university distance, and utility chips.

## Do's and Don'ts

### Do:
- **Do** keep Warm Cream (`warm-cream`) for onboarding/auth and Cool Ice (`cool-ice`) for operational student/landlord screens, with Surface White cards on top.
- **Do** reserve Price Crimson (`price-crimson`) for rent prices, price tags, and critical alerts so costs stand out immediately.
- **Do** pair `20dp`–`24dp` card radii with `12dp` button/input radii and `100dp` pill chips to maintain clear shape hierarchy.
- **Do** use `1dp` hairline borders for flat informational containers and reserve `6dp`–`8dp` elevation for interactive cards and persistent navigation bars.

### Don't:
- **Don't** pack screens with cluttered classifieds-board density, neon promotional banners, or fake-urgency countdown badges.
- **Don't** use Price Crimson for general primary CTAs—primary actions stay Deep Navy (`deep-navy`).
- **Don't** invent or display fabricated traction stats (such as placeholder user counts or ratings) as verified social proof.
- **Don't** mix sharp corners (`0dp`) or oversized shadows onto flat form controls and utility chips.
