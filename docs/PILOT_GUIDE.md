# VaaLeo Closed Pilot Preparation Guide

Concise protocol for running a privacy-conscious closed pilot (10–20 testers in Tanzania, 7–14 days) before broader release.

## 1. User Testing Guide

### Setup & Privacy Ground Rules
- **Install**: Side-load the signed pilot APK/internal test track build on Android 10+ (API 29+). No account, login, email, or phone number is required.
- **Offline-first**: VaaLeo works fully offline out of the box. Online features (weather, optional AI tagging, remote assistant) are **off by default** and require explicit consent in `Me → Online features`.
- **Privacy rule for testers**: Photograph garments only (avoid faces, mirrors, IDs, or documents). Do not type personal names, phone numbers, or sensitive details into assistant prompts. All wardrobe photos and history stay on your device.

### Guided Session Tasks (15–20 minutes)
1. **Onboarding & Language**: Launch VaaLeo, pick **English** or **Kiswahili**, and confirm navigation labels (`Today / Wardrobe / Check / Me` or `Leo / Nguo / Angalia / Mimi`).
2. **Add Garments**: In `Wardrobe → Add clothing`, add at least 4–6 real items (at least one top + bottom or one-piece, plus two pairs of shoes). Try adding colour, warmth, and formality tags; optionally test `Detect category` if online mode is enabled.
3. **Today Outfit & Explanations**: Open `Today`, pick an occasion (e.g., `Office` or `Wedding`), and read the outfit explanation. Verify it clearly distinguishes **confirmed** matches (e.g., actual garment colours, weather/material fit, formality) from **unconfirmed** items (missing tags or unchecked weather). Test `Try another`, pin/swap one garment, and log `Wear this` (plus `Undo`).
4. **Bilingual Assistant (`Ask VaaLeo`)**: Try one English and one Kiswahili request (e.g., `"Change my shoes"`, `"Ninaenda kwenye harusi jioni"`, `"Why does this outfit work?"`). Confirm every suggested item actually exists in your wardrobe.
5. **Before You Buy (`Check`)**: Test a prospective garment you might buy. Check whether the verdict (`Works with your wardrobe`, `Pairs with a few items`, `You own something similar`) matches your intuition.
6. **Events & Morning Reminder**: In `Me → Events and trips`, add a 2-day trip and inspect its packing list. Set a morning reminder hour in `Me` and verify notification delivery.
7. **Privacy & Control**: Inspect `Me → Style preferences`, export a local backup, delete one test garment (confirm it disappears from history), and toggle `Online features` off.

---

## 2. Privacy-Conscious Feedback Questionnaire

> **Anonymity Notice**: Do not write your name, phone number, email, or exact home address. Responses are keyed only by an anonymous tester ID (e.g., `P01`). Participation is voluntary; you may skip any question.

| # | Question | Response Format |
|---|----------|-----------------|
| 1 | Anonymous tester ID, phone model / Android version, and preferred app language | `P__` / Device / `EN` · `SW` · `Both` |
| 2 | How useful were the `Today` outfit suggestions for your real wardrobe? | `1` (Not useful) – `5` (Very useful) |
| 3 | Did the outfit explanations feel honest and clear about what was **confirmed** vs **unconfirmed**? | `1` (Confusing/misleading) – `5` (Clear & trustworthy) |
| 4 | How helpful and accurate was `Ask VaaLeo` in English and/or Kiswahili? | `1` – `5` (or `N/A`) |
| 5 | Would `Before you buy (Check)` help you avoid unnecessary purchases? | `1` – `5` |
| 6 | How reliable and responsive was the app offline (including scrolling and switching tabs)? | `1` – `5` |
| 7 | Were the privacy notices and optional online consent toggles clear and comfortable? | `1` – `5` |
| 8 | What was the single biggest frustration, bug, or confusing screen? | Short text |
| 9 | Which feature did you find most valuable? | Short text |
| 10 | Would you keep using VaaLeo at least once a week after the pilot? | `Yes` / `Maybe` / `No` + brief reason |

---

## 3. Measurable Product Acceptance Criteria (Pilot → Beta Gate)

| Category | Metric | Target Threshold | Verification Source |
|----------|--------|------------------|---------------------|
| **Reliability** | Crash-free & ANR-free sessions | `>= 99.0%` (`0` data-loss bugs) | Local/Play vitals & tester logs |
| **Grounding & Integrity** | Fabricated garment IDs or ungrounded weather/colour/occasion claims | `0` confirmed incidents | Automated tests + pilot bug triage |
| **Core Task Completion** | Testers completing Tasks 1–5 unassisted | `>= 85%` | Pilot session notes |
| **Recommendation Value** | Median score on Q2 (usefulness) & Q3 (explanation trust) | `>= 4.0 / 5.0` | Anonymous questionnaire |
| **Bilingual Quality** | EN/SW string parity & Kiswahili comprehension (Q4) | `100%` parity; `>= 4.0 / 5.0` | `qa/verify.py` + questionnaire |
| **Performance** | Cold start on mid-range Android; 500-item wardrobe scroll | Cold start `<= 2.0 s`; `0` ANRs/crashes | Device benchmark (`adb`) |
| **Privacy & Security** | Secret hits, HIGH/CRITICAL CVEs, unauthorized network traffic offline | `0` hits, `0` HIGH/CRITICAL, `0` offline calls | CI (`checks.yml`, Trivy) + device check |
| **Retention Intent** | Testers answering `Yes` to Q10 (weekly use) | `>= 70%` | Anonymous questionnaire |
