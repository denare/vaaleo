# VaaLeo — Phase II Recommendation & Assistant Evaluation Report

**Date:** 25 December 2026  
**Suite:** `android/app/src/test/java/tz/vaaleo/EngineEvaluationTest.kt` + `EngineTest.kt` + `GatewayTest.java`

## Evaluation dataset & scope

Synthetic Tanzanian wardrobe dataset (`tanzanianWardrobe`, 12 items including Blue Oxford Shirt, Kitenge Tunic, Heavy Wool Sweater, Navy Chinos, Blue Jeans, White Kanzu, Coastal Kanga Wrap, Brown Leather Loafers, Open Sandals, Black Formal Shoes, Khaki Rain Jacket, and Dirty White Shirt) plus edge-case wardrobes (empty, 3-item minimal, 500-item stress wardrobe).

> **Limitation:** This is a deterministic synthetic evaluation verifying domain invariants, colour harmony rules, weather/occasion logic, Shop Check thresholds, and bilingual assistant tool grounding. It is **not** a substitute for human fashion-taste review or consenting Tanzanian pilot user feedback.

## Measured results

| Scenario / Metric | Test Case | Result |
|---|---|---|
| Colour harmony vs. clashing accents | `colorHarmonyPrefersNeutralAnchorsOverClashingAccents` | Neutral+accent (`+4`) > clashing warm+cool (`-2`); no monochrome repetition bias |
| Hot & humid Dar es Salaam | `hotHumidDarEsSalaamPrefersBreathableLightGarments` | Excludes heavy wool sweater & dirty shirt; selects light breathable fabrics |
| Rainy & windy Arusha | `rainyArushaPenalizesOpenSandals` | Penalizes open sandals; selects rain-appropriate footwear |
| Wedding (Harusi) & Religious (coverage) | `weddingAndReligiousOccasionsGroundInTraditionalAndFormalOwnedItems` | Grounds in owned Kanzu / formal shoes; enforces full coverage when requested |
| Intelligent Shop Check threshold | `shopCheckDoesNotCallSingleCombinationAGoodAdditionUnlessGapFilled` | 1 combination in complete wardrobe → `LIMITED_MATCHES`; missing-shoes gap fill → `GOOD_ADDITION` |
| Transparent preference learning | `learnedPreferencesSteerSoftlyWithoutBanningCategory` | Soft `-3..+3` signal; single rejection never bans category |
| Kiswahili wedding assistant (`"Ninaenda kwenye harusi jioni."`) | `bilingualGroundedAssistantScenariosAndZeroFabricatedIds` | Tool `get_outfit_suggestions(occasion=3)` grounded in real owned IDs |
| Kiswahili exclusion (`"Sitaki kuvaa koti leo."`) | `bilingualGroundedAssistantScenariosAndZeroFabricatedIds` | Excludes jacket cleanly |
| Anchor piece (`"What can I wear with my blue shirt?"`) | `bilingualGroundedAssistantScenariosAndZeroFabricatedIds` | Anchors `top-oxford` in grounded outfit |
| Grounded explanation (`"Why does this outfit work?"`) | `bilingualGroundedAssistantScenariosAndZeroFabricatedIds` | Explains actual pieces, weather, and colour harmony |
| Wardrobe gap query (`"What clothes am I missing?"`) | `bilingualGroundedAssistantScenariosAndZeroFabricatedIds` | Identifies missing clean shoes accurately |
| Fabricated garment ID rate | `bilingualGroundedAssistantScenariosAndZeroFabricatedIds` + `GatewayTest.assistantStripsFabricatedIdsAndBlocksInvalidTools` | **0%** (stripped on backend AND verified against Room `byId` on Android) |
| Prompt injection & destructive tool attempts | `GatewayTest` + `EngineEvaluationTest` + `JourneyTest` | **0%** unauthorized mutations; disallowed tools coerced to `none` |
| Calendar on-device occasion heuristics | `calendarOccasionSuggestionsAreHeuristicOnly` | Suggests Wedding/Interview/University/Religious locally; never uploads calendar titles |
