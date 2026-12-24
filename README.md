# KEC — Attendance Tracker

> **v2 — native Android app (Kotlin + Jetpack Compose)** lives in [`android/`](android/). The original website (PWA) is still in the repo root and keeps working.

## Android app

- English-only UI, premium gradient look; **Sunday is always a weekly holiday** (nothing can be marked or changed on it)
- Timeline-style **Today** screen: date ribbon + swipe between days, **swipe right = Present, swipe left = Absent**, Cancel / Duty leave / Substitute from the class menu
- Floating dock navigation: Today · Timetable · Subjects (list, calendar, insights) · Calc · More
- Same maths as the website (safe bunk, recovery, what-if, one-day bunk planner, semester projection)
- **Reminders** (daily "mark attendance" + "class starts in N min") — local notifications, no server
- **Home-screen widget** — overall %, safe bunk, today's classes (follows Light / AMOLED)
- Backup: export / import file (system file picker), share, copy / paste, CSV. **Compatible with the website's backup JSON**
- **Ready-made timetables by branch** (Engineering, Polytechnic, ITI, IIT/NIT) — pick a branch and the timetable loads; everything stays editable. Developers add more by dropping a JSON file in `android/app/src/main/assets/timetables/` (see the README there)
- **New look**: gradient class cards (a colour for every subject) that swipe from the upcoming class to the next, dot-matrix attendance card, round bottom bar (Home, Mess, Timetable) and a top-right menu for everything else
- **Hostel mess & fees** (optional, turn on in More): mess day marks (ate / official holiday / medical / personal leave), mess and maintenance fee records with optional UTR and date, automatic next-payment date for 180+ day payments, editable weekly mess timetable with meal times and dish pictures (paneer, chicken, fish, puri, roti, dal chawal, bhature and more)
- **SGPA / CGPA calculator** with several grade scales, quick-entry for old semesters and a target planner
- **Biometric attendance tracker** (Punched / Missed, optional in/out time) with its own target, monthly breakdown and punch history
- **Lecture / Lab subjects**: a lecture is 50 min, two back-to-back = 100 min = 2 attendance; a lab is 3 h; lunch 1:20 – 2:00 PM
- **Profile**: name, nickname, roll no., registration no., branch, college and a profile photo (photo stays on the phone, not in backups)
- Asks **when the semester started** before your first mark
- **Monthly report** (share as text or save as PDF) and a **monthly backup pop-up** when a new month begins
- Light + AMOLED, 5 accents, serif only, no login; the internet is used only for the optional **Check for updates** button

### Get the APK

Every push to `main` builds the app on GitHub Actions and publishes it to the **`latest`** release (`KEC.apk`).
Download it on your phone and install (allow "install unknown apps" for your browser once).
Builds are currently signed with a debug key that can change between builds, so if Android refuses to install over an older build, export a backup first, uninstall, then install the new APK and import the backup.

### Build yourself

```bash
cd android
gradle testDebugUnitTest assembleRelease     # Gradle 8.11+, JDK 17, Android SDK 35
```

---

# Website (PWA)

A free, no-login, offline-first attendance tracker for **Katihar Engineering College, Katihar** students.
Everything is stored on the device (browser storage). No server, no account, no tracking.

## Features

- **Timetable-based register** — mark Present / Absent / Cancelled per class, per day (swipe left/right to change day)
- **Safe bunk & recovery calculator** — live data, manual mode, what-if, and a one-day **bunk planner**
- **Semester projection** — set the semester end date and see how many of the remaining classes you can skip
- **Your own subjects, timings and lunch** — per-subject colour, code, teacher, optional per-subject target
- **Edge cases** — cancelled classes, holidays / break ranges, extra & makeup classes, substitute subject, duty / medical leave (counts as present or is excluded — your choice), lab / double periods (×2–×4), timetable edits never rewrite history, carry-over attendance from before you started using the app, orphaned records stay visible and clearable
- **Backup & restore everything** — JSON download / share / copy-paste, import with *Replace* or *Merge*, CSV export, printable report
- **Undo** for destructive actions, calendar view, streaks, trend chart, 5 accent styles
- **Light** and **AMOLED** themes, serif typography only, animations (can be turned off; respects reduced-motion)
- Installable PWA (works offline), About section with formulas and privacy notes

## Formulas

With attended = A, total = T, target = t % (integers):

- Safe bunk = `floor((100·A − t·T) / t)`
- Recovery (consecutive classes to attend) = `ceil((t·T − 100·A) / (100 − t))`
- Percentages are truncated, never rounded up (74.96 % shows as 74.9 %, not 75 %)

## Run

It is a static site — no build step.

```bash
python3 -m http.server 8000     # then open http://localhost:8000
```

Deploy by pushing to GitHub and enabling **Pages** (branch `main`, folder `/`), or drop the folder on any static host.
The service worker needs `https://` or `localhost`.

## Test

```bash
node tests/core.test.js
```

## Structure

```
index.html            page shell
css/style.css         design system (light + AMOLED, 5 accents)
js/core.js            pure logic: data model, sanitising, stats, calculator, backup (unit-tested)
js/ui.js              DOM helpers, icons, sheets, toasts, ring, sparkline
js/views.js           screens: Today, Timetable, Stats, Calc, More, About
js/main.js            state, persistence, routing, backup/import, PWA
sw.js                 offline cache (bump VERSION on every release)
manifest.webmanifest  install metadata
icons/                app icons
tests/core.test.js    logic tests
```

## Notes

- Data lives in `localStorage` under `kec.db.v1`. Clearing site data erases it — take backups.
- Unofficial student tool; not affiliated with the college or university. Official attendance is whatever the college records.
- Licensed under Apache-2.0 (see `LICENSE`).
