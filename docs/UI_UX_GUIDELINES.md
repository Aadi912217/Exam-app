# UI/UX Guidelines & Brand Identity — CadrePrep

**Document Status:** Phase 1 Design System Implemented (**CadrePrep** — *"Prepare with purpose."*)  
**Design System:** Material Design 3 (Jetpack Compose)

---

## 1. UX Philosophy & Product Tone

Project Exam must feel like a **calm, authoritative, trustworthy academic preparation studio**—never a noisy arcade quiz game with flashing confetti, cartoon timers, or distracting popups.

### Core UX Principles
1. **Reading Comfort First:** Candidates spend 45–120 minutes reading dense MCQ stems, math problems, and explanations. Line height, paragraph spacing, option contrast, and effortless light/dark switching take precedence over decorative chrome.
2. **Distraction-Free Assessment:** Active Mock Exam and timed Practice screens hide bottom navigation, ads, and non-essential badges so candidates experience real exam-hall focus.
3. **Mid-Range Device Smoothness:** Avoid heavy blur shaders, continuous Lottie loops, or nested oversized shadow elevations that drop frames or drain battery on 3–4 GB RAM Android phones.
4. **Trust Through Transparency:** Every official exam card visibly displays its authoritative source reference, `lastVerifiedAt` date, and non-affiliation badge.

---

## 2. Initial Visual Direction & Color System (Art Direction — Not Final Brand Identity)

All colors are centralized in `ui/theme/Color.kt` and `Theme.kt` (zero hardcoded hex literals in Composables; dynamic color optional toggle or brand-consistent M3 palette).

### 2.1 Proposed Palette Tokens
| Semantic Role | Light Theme Token | Dark Theme Token | Usage |
|---|---|---|---|
| **Primary (Deep Navy)** | `#0F2744` | `#9ECAFF` | Top bars, primary CTAs, active exam headers, brand authority |
| **On Primary** | `#FFFFFF` | `#003258` | Text/icons on Primary containers |
| **Primary Container** | `#D6E4F5` | `#1B3B66` | Selected chips, active question palette pills |
| **Secondary / Accent (Emerald Teal)** | `#0D8A72` | `#5EEAD4` | Study goal rings, streak highlights, verified badges, primary progress |
| **Secondary Container** | `#CCFBF1` | `#115E59` | Recommended topic highlights, positive milestone cards |
| **Background / Surface** | `#F7F9FC` / `#FFFFFF` | `#0B1320` / `#121C2D` | Clean academic paper light surface; low-glare OLED-friendly navy-slate dark surface |
| **Surface Variant** | `#E8EEF5` | `#1C293D` | Card containers, option tiles, analytics panels |
| **Success** | `#15803D` | `#4ADE80` | Correct answer highlight, mastery threshold met |
| **Warning / Review** | `#B45309` | `#FBBF24` | Marked for review flag, Current Affairs review due, weak-topic caution |
| **Error** | `#B91C1C` | `#F87171` | Wrong answer highlight, negative marking alert, validation errors |

### 2.2 Typography & Spacing Hierarchy
- **Readability Scale:** Clean sans-serif headings (`Plus Jakarta Sans`), legible body/UI text (`Inter`), and monospaced tabular numerals (`JetBrains Mono` / `tnum`) for exam countdown timers and score tables—all bundled locally under `app/src/main/res/font/` via `font-util` in Phase 1.
- **MCQ Stem (`titleMedium` / `bodyLarge`):** `17.sp` with `26.sp` line height (`1.5x+`) for fatigue-free long-form reading.
- **Option Cards (`bodyLarge`):** Minimum `56.dp` height, generous `16.dp` internal padding, clear `A` / `B` / `C` / `D` circular prefix badges.
- **Spacing Grid:** Strict `8.dp` base grid (`16.dp` screen horizontal margins, `12.dp`–`16.dp` card gaps, `24.dp` section breaks).

---

## 3. Navigation & Screen Architecture

### 3.1 Top-Level Destinations (Adaptive Chrome)
- **`Compact` (Phones):** Bottom `NavigationBar` with 5 concise destinations:
  1. **Home** (Dashboard, Daily Goal, Daily Challenge, Continue Prep)
  2. **Exams** (Examination Directory, Authorities, Syllabi, Offline Packs entry)
  3. **Practice** (Quick Drill builder, Subject/Topic/Difficulty modes)
  4. **Mocks** (Blueprint Mock Exam hub & past attempt history)
  5. **Progress** (Analytics, Mistakes & Bookmarks Revision, Account/Settings)
- **`Medium` / `Expanded` (Foldables / Tablets):** Replace bottom bar with left-side `NavigationRail`; apply `Modifier.widthIn(max = 600.dp)` centered for single-column readers (MCQ runner) and **List-Detail** two-pane layouts for Examination Directory and Mock Solution Review.

### 3.2 Critical Screen Flows
1. **Onboarding (Max 3 Lightweight Steps, Skippable Account):**
   - Step 1: Welcome + Independence Disclaimer ("Independent prep platform, not affiliated with FPSC/PPSC/NTS/ETEA/KPPSC/GBTS").
   - Step 2: Select Target Examination(s) & Daily Study Goal.
   - Step 3: Start immediately in Guest Mode (or optional Google Sign-In) -> drops straight onto Home Dashboard with bundled starter pack ready.
2. **Mock Exam Runner (Distraction-Free Fullscreen):**
   - **Top Bar:** Exam title, tabular countdown timer (`01:28:42`), Palette Grid button, Submit button.
   - **Section Strip:** Scrollable section chips (where multi-section applies).
   - **Question Canvas:** Question number (`Q 14 / 100`), "Mark for Review" toggle, clear stem, vertical option cards with crisp selected border.
   - **Bottom Bar:** `Previous`, `Clear`, `Save & Next`.
   - **Question Palette Bottom Sheet / Side Drawer:** Color-coded grid (`Unvisited`, `Answered`, `Marked for Review`, `Answered & Marked`) for instant jumping.
   - **Back Navigation Guard:** Intercepts system Back (`BackHandler`) with a confirmation dialog ("Save & Pause" or "Submit Exam" — never accidental exit).

---

## 4. Accessibility, Testing & Compliance Standards

- **Touch Targets:** Minimum `48.dp x 48.dp` on all buttons, option rows, palette cells, and icon actions.
- **Screen Readers (TalkBack):** Meaningful `contentDescription` on all icons, timer state announcements (polite, not spamming every second), and clear semantic selection states (`Modifier.semantics { selected = ... }`).
- **Automated UI Testability:** Every primary interactive component (buttons, exam cards, option rows, navigation items, filters) must declare a `snake_case` `Modifier.testTag(...)` (e.g., `start_mock_button`, `option_card_a`, `mark_for_review_toggle`).
- **Edge-to-Edge:** Mandatory `enableEdgeToEdge()` and proper `WindowInsets` padding across all `Scaffold`s.

---

## 5. Proposed Commercial Brand Names (8+ Original Options for Selection)

> [!CAUTION]
> **Legal & Availability Notice:** None of the proposed names below have been checked against Pakistan trademark registries (IPO Pakistan), domain registrars (`.pk`/`.com`), or Google Play Store package/app listings. Trademark, domain, and Play Store uniqueness searches **must** be performed before finalizing a commercial brand name. All proposals also respect Google Play's `<= 30` character title limit without buzzwords.

| # | Proposed Name | Positioning | Naming Rationale | Play Title Length |
|---|---|---|---|---|
| 1 | **MeritPath** | Serious, aspirational civil-service & recruitment prep | Evokes merit-based selection (the core aspiration of FPSC/PPSC/GB/KP candidates) paired with a structured study path. Clean, international-grade English. | 9 chars |
| 2 | **Qabil** | Culturally resonant, trustworthy Pakistani exam prep | Urdu/Arabic-rooted word meaning *"Capable / Worthy / Merit-qualified"*. Memorable across Federal, Punjab, KP, and GB audiences without feeling slangy. | 5 chars |
| 3 | **PrepScribe** | Precision study, explanation-first pedagogy | Emphasizes careful authoring, written explanations, and disciplined practice rather than casual trivia. | 10 chars |
| 4 | **ExamDesk** | Organized, distraction-free study workspace | Positions the app as a candidate's personal digital study desk—practical, clear, and zero-hype. | 8 chars |
| 5 | **Nishaan Prep** | Goal-oriented, milestone-driven preparation | *"Nishaan"* (mark/target/milestone) paired with *Prep* communicates hitting target scores and competitive milestones. | 12 chars |
| 6 | **CadrePrep** | Targeted at BPS/government cadre & screening exams | Speaks directly to government recruitment cadres (BPS-05 to BPS-17, teaching, police, clerical, federal posts). | 9 chars |
| 7 | **TestCraft PK** | Realistic mock simulation & analytical precision | Highlights engineered mock patterns tailored specifically to Pakistan's testing agencies. | 12 chars |
| 8 | **Meezan Prep** | Balanced assessment, accuracy, and fairness | *"Meezan"* (scale/balance/measure) symbolizes accurate benchmarking, weak-topic balance, and serious preparation. | 11 chars |
| 9 | **SabaqLab** | Structured learning & practice laboratory | Combines *"Sabaq"* (lesson) with *Lab* (data-driven analytics & mock drills); friendly yet disciplined. | 8 chars |
| 10 | **Aghaz Prep** | Accessible starting point for new & regional aspirants | *"Aghaz"* (beginning/launch) resonates strongly with graduates and intermediate candidates starting their career journey. | 10 chars |

**Phase 1 Locked Selection:** **CadrePrep** (*"Prepare with purpose."*) has been approved as the official brand identity (`9 chars` Play title; development package `com.azanahmed.cadreprep`), paired with Deep Navy (`#0F2744` / launcher mark `#0E2946`) and Emerald Teal (`#0D8A72`) palette tokens. Pre-launch trademark (IPO Pakistan) and Play Store package checks remain required prior to public store listing.

---

## 6. Decision Classification (UI/UX — Updated for Phase 1)

| Classification | Item |
|---|---|
| **Confirmed** | Official brand **CadrePrep** (*"Prepare with purpose."*); Material 3 Jetpack Compose (`core/designsystem`); Deep Navy + Emerald Teal palette; Light/Dark/System theme persistence; `Plus Jakarta Sans` + `Inter` + `JetBrains Mono` local fonts; adaptive `NavigationBar` (`< 600.dp`) / `NavigationRail` (`>= 600.dp`); `48.dp` min touch targets; `snake_case` `testTag`s. |
| **Assumptions** | English LTR is the primary UI direction for V1; Urdu RTL localization is deferred to a post-V1 milestone unless demanded in beta. |
| **Recommendations** | Keep `ThemeMode.SYSTEM` as the initial default in onboarding/settings with immediate in-app Light/Dark switching. |
| **Unresolved** | Formal IPO Pakistan trademark filing and Google Play package availability check for `com.azanahmed.cadreprep` prior to public launch; distraction-free Mock Runner layout tuning in Phase 3. |
| **Risks** | Overly dense analytics charts crowding small compact screens in Phase 4 (mitigated by progressive disclosure cards and `Compact` single-series chart layouts). |
