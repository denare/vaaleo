# VaaLeo — Mobile Design System & UX Redesign

**Status:** Implementation specification for Codex, Gemini and future T3 Code agents
**Product:** VaaLeo — a personal clothing decision assistant
**Target:** Tanzania-first Android application
**Direction:** Modern, photo-led, minimal, native consumer product; white, black and blue.

This document supersedes the earlier visual direction only. Preserve the existing product scope, working recommendation engine, Room data, API contracts, privacy controls, offline behavior and testing obligations in the product specification and AGENTS.md. It does not authorize provider changes, unnecessary infrastructure, production deployment or publication.

## 1. The design problem

The existing experience, as described by the product owner, feels like a developer scaffold: forms, generic controls, technical labels, explanation-heavy screens and too many competing actions. The owner wants a polished product that a person can use immediately without knowing how AI, Android or APIs work.

The application should feel like a well-designed personal fashion utility, not an admin dashboard, experimental AI console, web page in a mobile shell or Android exercise. Make the useful action obvious without requiring the user to read a tutorial. Design for varied digital literacy and device sizes, not assumptions about Tanzanians' ability.

**One screen, one main task. One primary action. Images first, details on demand.**

## 2. References and design research

Study the publicly accessible reference screens and flows below. Use them to identify reusable interaction principles, never to recreate a particular app's proprietary screens or artwork.

| Reference | Learn from it |
|---|---|
| [Whering — Outfit shuffle](https://mobbin.com/explore/screens/5dfa17ac-71b3-4801-bbf3-03cfc2005c39) | Give the outfit the largest visual emphasis; quick accept and alternative. |
| [Whering — Clothing options](https://mobbin.com/explore/screens/2e2c3ef8-7b3b-4868-ad07-2c90649b9715) | Make clothing selection visual, not a long form. |
| [Alta — Adding items to closet, listed in Mobbin upload flows](https://mobbin.com/explore/mobile/flows/uploading-downloading) | Progressive photo capture/upload, concise loading and review. |
| [ZARA — Product detail](https://mobbin.com/explore/screens/33c36971-c9cf-4c10-b818-b28951408be2) | Photography hierarchy, concise detail and obvious primary action. |
| [Lyst — Product listing](https://mobbin.com/explore/screens/0af8e8c8-f8eb-4def-862b-fe988ab90f8e) | Clean apparel grid, consistent image crops and restrained metadata. |
| [FARFETCH — Product listing](https://mobbin.com/explore/screens/b6810025-5936-42ae-94b5-3e4cb05cdd12) | Filters and browsing without making the screen a settings form. |
| [Mobbin — scanning flows](https://mobbin.com/explore/mobile/flows/scanning) | Immediate camera state and clear feedback after capture. |
| [Material Design 3 — navigation bar](https://m3.material.io/components/navigation-bar/guidelines) | Fixed labeled primary destinations. |
| [Material Design 3 — target sizes](https://m3.material.io/foundations/designing/structure) | Accessible, generous touch targets and spacing. |

If the owner has supplied a local design ZIP, inspect its filenames and relevant screen images and DESIGN.md files before implementing. Search only the project workspace and user-approved location. Do not assume this ZIP exists or is a legitimate license to copy another application's interface. Record the references actually inspected in docs/DESIGN_REVIEW.md. If missing, proceed with the original system below and note the missing reference. Do not invent screenshots or claim private Mobbin collections were viewed.

## 3. Visual identity

### 3.1 Color tokens

Use these as the source of truth. The blue replaces the previous forest-green accent. Do not allow Android dynamic color to override the palette. Green is reserved for a genuine positive state (e.g. match confirmed); it is never a second ubiquitous brand color. Real clothing photographs naturally contain different colors, which is fine.

| Token | Light | Dark | Usage |
|---|---|---|---|
| Background | #FFFFFF | #111318 | Screen canvas |
| Surface | #FFFFFF | #191D24 | Sheets/cards |
| Image surface | #F4F5F7 | #242832 | Garment photo tiles/placeholders |
| Text primary | #111318 | #F5F7FA | Headings, body |
| Text secondary | #5F6673 | #B5BDCA | Secondary metadata |
| Border/divider | #E6E9EF | #303642 | Subtle separation |
| Primary | #2458E8 | #8DAAFF | Main actions, selected states |
| On primary | #FFFFFF | #111318 | Button text |
| Primary container | #EDF2FF | #25345F | Restrained active/filter state |
| Success | #16794B | #71D39C | Actual success only |
| Error | #B42318 | #FFB4AB | Actual errors only |

No gradients, heavy shadows, frosted glass, multi-colored tabs, neon outlines, default purple Material dynamic colors, giant colored headers, unnecessary background graphics or badge clusters. Keep the screen visually calm.

### 3.2 Typography

- Inter if a properly licensed local font asset is already available; otherwise a high-quality native Android sans-serif with consistent weights. No runtime font download requirement.
- Brand wordmark: 24sp, semibold/bold; no decorative subtitle.
- Page title: 26–28sp, semibold.
- Section heading: 18–20sp, semibold.
- Body: 15–16sp, regular.
- Buttons: 15–16sp, semibold.
- Supporting text: 13–14sp, regular, limited to necessary information.
- Tab labels: 12–13sp, medium.
- Use normal sentence case instead of all-caps. Respect font scaling; never force fixed height around long text.

### 3.3 Layout, imagery and components

- Use a 4dp spacing grid. Standard screen gutter 20dp on compact phones; 16dp on especially narrow windows. Vertical rhythm 8/12/16/24/32dp.
- Primary buttons are normally full width, 52–56dp height, 14dp corners. Secondary actions are outline or text; don't use two equally prominent filled buttons.
- Garment tiles: 12–16dp corners, neutral image surface; little or no elevation. Images dominate. Avoid stacked nested cards and outlined boxes on every element.
- Images: use the user's actual garment images, with consistent fit and neutral backing. Grid crop must not cut away important garment features; show full object when practical. Retain original user photos; optional background cleanup only if available, never silently alter garment appearance. Do not invent clothes or replace real photos with generated clothes. For preview/test fixtures, use authorized or original image assets and keep them out of a new real wardrobe.
- Icons: consistent 24dp simple outlined style, known Android/Material icons with text labels where meaning is not obvious. At least 48dp touch area, 8dp between neighboring targets.
- Sheets: 20–24dp rounded top corners with handle, title and obvious action. Use for filter, source picker, context choice or short selection. Not a place to dump long forms.
- Use subtle motion for navigation, photo selection, outfit replacement and feedback; respect system reduced-motion settings. No animations that block tasks or drain battery.
- Support edge-to-edge insets, display cutouts, system back, keyboard, orientation/state restoration and dark mode. No clipped content or overlapping system bars.

## 4. Information architecture

Keep the existing four primary destinations, with short language-specific labels:

| Destination | English | Kiswahili | Primary intent |
|---|---|---|---|
| Home | Today | Leo | Decide what to wear now |
| Wardrobe | Wardrobe | Nguo | See and add owned clothing |
| Shop Check | Check | Angalia | Check a garment before buying |
| Profile | Me | Mimi | Preferences, events, history, privacy |

Bottom navigation is fixed on the four root screens. Icons and labels always visible; active text/icon blue, inactive neutral. No unlabeled fifth floating action. Hide bottom navigation on focused flows (capture, add, detail, assistant, planning) when appropriate; show a simple back arrow. Restore each root's scroll position.

A user should be able to find all three core tasks within one tap of the home screen or bottom navigation. Never require an account to begin the local-first core experience.

## 5. Screen-by-screen implementation blueprint

The following descriptions define original layouts rather than a screenshot to copy pixel-for-pixel. Implement reusable Compose components and make the screens adapt to content. Show actual product data, not hardcoded demos.

### 5.1 First-use and language

**Objective:** Get a new user from opening the app to adding their first garment in as few steps as practical.

- Welcome: white canvas, restrained VaaLeo wordmark, one short line “Know what to wear.” / “Jua uvae nini leo.” One visually engaging real garment collage or a simple original illustration. No multi-page marketing carousel by default.
- Present obvious Kiswahili and English choices, with one Continue action or direct selection. Do not mix both languages throughout the UI after selection.
- Ask only for optional city at the point it becomes useful, with a search/selector and Skip. No mandatory biography, login, religion, exact GPS or fashion questionnaire.
- Land on a legitimate empty Today screen with a single large action “Add clothing” / “Ongeza nguo”.
- After first item, provide a small contextual next action. Do not ask the user to fill 20 fields or force a complete closet before exploring.
- If a first-run consent is needed for image analysis or weather, request it on the relevant action with short clear copy; provide the local/manual alternative.

### 5.2 Today — the flagship screen

**Objective:** Decide what to wear today in seconds.

Top:
- Minimal wordmark or page title, one unobtrusive assistant icon if useful.
- “Good morning” / “Habari za asubuhi” or time-appropriate greeting; do not fabricate a user's name.
- A small weather row with actual city, temperature, weather icon and age when stale. Tap to choose city. If unavailable, display “Weather unavailable” or a small action to set city, without blocking the outfit.
- A compact occasion selector such as “University” / “Chuo” with chevron. Selecting an occasion opens a short bottom sheet.

Main:
- Heading “Today's outfit” / “Mavazi ya leo”.
- A large photo-led outfit composition, not three disconnected text rows. Use real owned images and a dynamic layout: large hero top/dress tile (roughly 58% width), smaller stacked bottom and footwear on the right when present; adapt for 2 or 4+ components. Keep each garment intact and accessible. Individual pieces can be tapped to open details or replace.
- Under photos, one concise reason from the actual recommendation context (e.g. “Light clothing for warm weather”). Do not display scores or AI/provider explanations.
- Blue primary button “Wear this” / “Navaa hivi”.
- Quiet secondary “Try another” / “Nyingine”; item replacement is accessed through garment tap or a concise “Change item” link. Avoid several prominent controls labeled Keep, Replace, Wear, Undo, Send online, etc. Undo appears only after a reversible action, using snackbar.
- A compact upcoming event row only when an actual event exists. Tap opens the event outfit; other event management belongs in Me.
- Assistant access: a small meaningful “Ask VaaLeo” action, not an entire chat form constantly occupying Home.

Empty/incomplete closet:
- A calm empty layout with one original clothing image/illustration, “Add your clothes” and one line identifying value.
- One blue “Add clothing” button.
- If some items exist but outfit cannot be composed, show exact missing category: “Add trousers or a skirt to complete an outfit.” Do not create fake clothes or show placeholder recommendations.

Scroll naturally. On modest phones, prioritise the outfit and main action; less-important event/reason details may scroll. Avoid nested scroll conflicts or fixed-height clipping.

### 5.3 Wardrobe — visual catalog

**Objective:** Recognize and find owned garments visually.

- Header “My wardrobe” / “Nguo zangu”, compact visible “+ Add” action. No paragraph introducing the wardrobe.
- Search field with real search behavior and clear button.
- Horizontally scrolling category chips such as All / Tops / Bottoms / Shoes / Dresses; only include useful categories. A filter icon opens a bottom sheet for availability, color and sorting. Avoid a row of dropdown forms.
- Two-column responsive LazyVerticalGrid on compact phones: consistent large garment pictures, plain concise title and optionally one small state icon/label for dirty/unavailable. Do not show price, wear count, tag confidence, numerous badges or detailed fields on every tile.
- Tile tap opens garment details. Long press is optional, never the only way to edit. Add button works on empty grid and normal grid.
- Empty state “No clothes yet” + Add. Filter-empty state “No matching clothes” + Clear filters, not another explanation-heavy card.
- Wardrobe insights under a simple action or section; do not occupy the primary catalog.

**Garment detail**
- Large garment photo, title and one short row for type/color.
- A simple availability toggle or compact choices (Available / Needs wash / Unavailable).
- Edit opens a focused form; history/details can expand.
- Secondary archive/delete under overflow with clear confirmation; do not make Delete a prominent filled action.
- Preserve changes, update recommendations, use undo where safe.

### 5.4 Add clothing — camera first, not form first

**Objective:** Add a garment with minimal effort.

1. Tap Add. Show source sheet: Take photo, Choose photo, Add without photo. Camera and gallery must be obvious, with permission handled on demand.
2. Show capture/photo preview with Retake/Change. If user has enabled remote image analysis, run it automatically after capture/selection under the approved consent rules and show “Recognizing clothing…” with cancellation and failure fallback. If not enabled or offline, use manual review without requiring network. Never upload silently.
3. Show reviewed attributes as compact editable rows. Start with name if needed, type, color and only necessary fields. Put pattern, warmth, style, price, formality and other secondary attributes inside “More details”. For uncertain tags, ask for correction in that field rather than a long technical paragraph.
4. Main bottom action “Save clothing” / “Hifadhi nguo”. Allow add another afterward, but do not force more items.
5. Update the actual wardrobe; avoid double submits, preserve draft on navigation where practical.

No barcode or product account required for ordinary clothing capture. Use meaningful native picker, keyboard, camera preview and confirmation. Respect capture cancel, permission denial, image processing errors and low storage.

### 5.5 Shop Check — one camera action and a useful result

**Objective:** Decide whether a prospective garment works with what the user owns.

Entry:
- Title “Before you buy” / “Kabla ya kununua”.
- Large single visual camera affordance with a subtle framing cue. One sentence: “Take a photo to see what it matches.” / “Piga picha uone inaendana na nguo zipi.”
- Blue “Take photo” button, quiet “Choose photo” and manual alternative. No tutorial wall or technical AI labels.
- If not enough wardrobe data: show the missing context and a direct Add clothing action. Do not fake a score.

Result:
- Show the checked garment image and a direct verdict: “Works with your wardrobe” / “Pairs with a few items” / “Similar item already owned” / “Not enough information”. Green only for a genuine positive result. No invented compatibility percentages.
- Show 2–3 actual matching garment thumbnails and count of complete possible outfits only if computed by existing domain engine. “See outfits” opens a focused view if more exist.
- If relevant, one similar owned garment or one concrete gap, not a dense analytics dashboard.
- Primary blue “Add to wardrobe” only when the user has purchased or chooses to save. Make non-purchase/cancel obvious; no buying pressure.
- Text action “Check another” resets the draft and clears temp images according to policy.

### 5.6 Outfit editing

Open a focused outfit detail or bottom sheet from a garment in Today. Show the selected item first and alternatives from the actual wardrobe in a scrollable image grid. Clear selected state, visible back/cancel, primary “Use this”. Preserve all other locked pieces and applicable constraints. If no valid replacement, show a useful concise explanation and a way back. Do not make the user understand a recommendation engine.

### 5.7 Ask VaaLeo

**Objective:** Ask a natural clothing question, receive a real answer.

- Dedicated simple chat screen with a back control and title “Ask VaaLeo”.
- First open can offer two or three relevant suggestions in compact chips (e.g. “Change my shoes”, “What can I wear to a wedding?”) based on actual capabilities. No generic marketing copy.
- Input placeholder “Ask about your clothes…” / “Uliza kuhusu nguo zako…”, standard send icon, accessible label. Keyboard-aware composer; no provider dropdown.
- Show short plain-language answers followed by actual outfit/garment cards where possible. Use a small loading indicator and meaningful retry state. Never claim a change occurred until domain operation succeeds.
- User does not tap “Send request to online AI”. Once consented, online intent is routed automatically; when offline or unavailable, use honest local alternatives or explain what cannot be interpreted.
- Preserve existing privacy and confirmation boundaries. No hidden upload of calendar or full wardrobe; explicit confirmation for persistent changes.

### 5.8 Me — settings, not an admin panel

- Header “Me” / “Mimi” (do not fabricate account details). Use a simple grouped list with clear row titles and chevrons:
  - Style preferences
  - Events and trips
  - Outfit history
  - Morning reminder
  - Language
  - Appearance
  - Privacy and data
- Each opens focused screen or native sheet. Do not put every toggle, field, technical diagnostic or legal explanation on root page.
- City/forecast selection may live in preferences and be directly accessible from Home. After user chooses and consents, refresh weather automatically when connection allows.
- Privacy: concise explanation plus opt-in to optional online analysis, ability to revoke, export and delete; do not hide important details behind inaccessible icons. Use “Online clothing recognition” or comparable human wording, not “Enable optional online buttons”.
- Technical endpoints, provider, quotas, tokens and test controls may remain in explicitly debug-only developer UI, not consumer screens or release artifacts.

### 5.9 Events, trip and insights

Keep existing working features but simplify each into a small dedicated workflow.
- Events: chronological list, “Add event” as primary, optional calendar import after permission. Event detail shows selected date, occasion and recommended outfit, not a 15-field form at once.
- Add event: title, date, occasion/dress code; optional city/time/location in More details. Use date picker, not raw date text. Confirm imported event before saving.
- Trip: destination, dates, optional occasion and a packing checklist based on actual owned items. Distinguish unknown forecast; no generic filler paragraphs.
- Insights: one clear missing-garment recommendation grounded in user-selected occasions, then optional details. Avoid charts for the sake of charts; explain limitations if wardrobe is incomplete.
- History: concise date + actual outfit images, undo/delete where already supported.

## 6. Interaction and copy rules

- Choose the next useful step and make it visually dominant. One main filled button per visible state; other actions are clearly secondary.
- Keep standard labels short; no redundant titles, subtitles, banners, breadcrumb trails, repeated help messages, section numbering, celebratory badges or placeholder content.
- Necessary error, consent and data-freshness notices remain available. Show them at the relevant moment, not permanently on every screen. Never remove privacy disclosures merely because they are long: use a concise summary and accessible “Learn more” where appropriate.
- Use progressive disclosure instead of placing all activities on one screen. Use dedicated screens for longer tasks; sheets only for short choices.
- Auto-fetch weather from selected city when allowed; auto-attempt garment analysis after photo when explicitly opted in; ordinary chat sends normally. Maintain explicit user consent, backend cost limits, cancellation and fallbacks. Do not add hidden calls or background spending.
- Keep primary controls visible or reachable by scrolling with clear feedback. Do not trap users in dialogs; handle back, keyboard, rotation and interrupted network calls.
- Every control must actually work. No dead toggles, placeholder charts, fabricated badges, fake screenshots or fake AI.
- Localize every visible label, including errors, to natural English and Kiswahili. Native-speaker review required before broad release. Use short text only and never simultaneous duplicate English/Kiswahili lines after language chosen.

Example copy replacements:
| Existing technical wording | Proposed user wording |
|---|---|
| Enable optional online buttons | Online assistance (in Privacy, with explanation) |
| Send city for weather | Choose city |
| Send photo to AI for category | Recognizing clothing… (after consent) |
| Send request to online AI | Send |
| Request 429 / gateway failed | Online assistance is unavailable. Try again later. |
| Recommendation generation completed | Today's outfit |
| No valid candidates | Add trousers or a skirt to complete an outfit (when accurate) |

## 7. Android Compose implementation

Read AGENTS.md, product spec, architecture, handoff and actual source first. Identify existing navigation and real state flows, then map every feature to its new location. Refactor only the UI/presentation layer and associated user-facing orchestration needed to achieve the experience. Preserve domain algorithms, persistence and backend contracts unless a proven bug or necessary interaction change justifies a small reviewed modification.

- Create coherent theme tokens, shapes, typography and reusable components: VaaTopBar, VaaBottomNav, PrimaryAction, SecondaryAction, GarmentTile, OutfitComposition, ContextSelector, EmptyState, ErrorState, PhotoSourceSheet, FilterSheet and SettingsRow (names may follow established conventions).
- Use Scaffold correctly for insets, bottom bar, snackbar and content. Use LazyColumn/LazyVerticalGrid for long lists; avoid nesting unbounded same-direction scrollables. Use stable keys and cached thumbnails.
- Use ViewModel/state holder and immutable UI state, preserve existing flow/lifecycle conventions. Composable previews with fixture data for light/dark, compact and text-scaled layouts; no fixtures in actual user storage.
- Ensure image capture, saved state, consent, network failures, permission handling, accessibility and existing data remain reliable.
- Remove obsolete UI and duplicate components after verifying no old functionality is lost. Update tests for changed labels and navigation, not merely to bypass failures.
- Keep project architecture and infrastructure simple. No new UI framework replacing Jetpack Compose. No new backend services solely for visuals.

## 8. Acceptance tests and visual review

The redesign is not done when it compiles. Verify actual screens.

### Visual acceptance
- Capture before/after screenshots of all root screens and key flows using a consistent test wardrobe, not personal user photos.
- Inspect Home (empty/full), Wardrobe (empty/grid), add with photo/manual, garment detail, Shop Check (entry/result/insufficient), outfit swap, assistant, Me, events/trips and privacy.
- Review at normal phone sizes including a compact ~320dp screen, Pixel 7, and an older/low-end emulator if available. Test dark mode, large font, English and Kiswahili, keyboard open, error/loading/no-data states.
- No clipping, overlap, giant text walls, uneven tile alignment, unreadable contrast, overly small touch targets, technical/debug controls or fake data.
- Realistic clothing photography is prominent where relevant; other UI remains sparse.
- At a glance ask: Is the screen title clear? What is the main action? Can the user tap it? Can they back out? Do they know what happened? Remove unnecessary copy or controls until the answers are obvious.

### Usability targets (proposed, not validated results)
On a build with appropriate test data, after consent, measure with consenting novice testers or at least a documented internal walkthrough:
- Find Add clothing from fresh Home in one obvious tap.
- Add one garment with photo in minimal actions (capture/select → review → save, excluding permission/consent).
- Identify and accept an outfit within 10 seconds of opening a populated Today screen.
- Find a garment through image grid/search without opening unrelated settings.
- Start a Shop Check in one tap from root navigation and understand result without reading more than a short paragraph.
- Zero confusion between debug controls and consumer features. Record actual observations, do not invent novice feedback.

### Functional release gates
1. Baseline existing tests before edits; preserve source/data and existing working flows.
2. Build and install updated Android QA APK.
3. Run Android unit tests, lint, instrumentation tests and relevant backend suites if changed.
4. Verify camera/photo picker, clothing recognition with authorized provider if available, manual offline input, weather, grounded outfit, alternatives, wear log/undo, Shop Check, calendar/trips/reminder, localization, network failure and privacy/data removal.
5. Capture and inspect actual device/emulator screenshots, fix visual or functional defects, retest. Ask another agent to perform independent visual/UX review if available; never claim one occurred otherwise.
6. Record before/after screens and commands/results in docs/DESIGN_REVIEW.md and docs/RELEASE_EVIDENCE.md. Update HANDOFF.md. Rebuild APK and deliver exact path.
7. No GitHub push, production deployment, public publish or spending without authorization. No false claim of production readiness.

## 9. T3 Code execution directive

All interchangeable agents (Codex, Gemini and future agents) follow this document. The agent working on UI owns its changes until it records a handoff; coordinate concurrent work through non-overlapping branches/worktrees. Read the actual source and repository state. Inspect any owner-supplied design archive if available. Establish visual baseline screenshots and a short checklist. Implement the redesign in vertical slices. Test, run on the connected device/emulator, visually inspect actual screens, refine and test again. Do not simply prepare a Figma mockup or restyle color tokens while preserving the confusing structure.

**Design goal:** a person who has never seen VaaLeo can open it, recognize what to do, and complete the intended task without explanation.
