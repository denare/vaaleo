package tz.vaaleo

data class AssistantOutcome(
    val toolUsed: String,
    val message: String,
    val look: Look? = null,
    val matchedPieces: List<Piece> = emptyList(),
    val updatedOccasion: Int? = null,
    val updatedDress: Int? = null,
    val anchorPin: String? = null,
    val applyToToday: Boolean = true,
    val isUnknown: Boolean = false,
)

object AssistantEngine {
    private val occasionPatterns =
        listOf(
            3 to Regex("wedding|harusi|send.?off|sherehe", RegexOption.IGNORE_CASE),
            2 to Regex("interview|usaili", RegexOption.IGNORE_CASE),
            1 to Regex("office|ofisini|work|kazi|professional|rasmi", RegexOption.IGNORE_CASE),
            6 to Regex("university|college|chuo|class|lecture|school|shule", RegexOption.IGNORE_CASE),
            7 to Regex("meeting|presentation|kikao|mkutano", RegexOption.IGNORE_CASE),
            8 to Regex("church|mosque|religious|kanisa|msikiti|ibada|jumaa|sunday service", RegexOption.IGNORE_CASE),
            9 to Regex("family|familia|visit|nyumbani", RegexOption.IGNORE_CASE),
            4 to Regex("travel|trip|safari|flight", RegexOption.IGNORE_CASE),
            5 to Regex("outdoor|sport|hike|gym|michezo|nje", RegexOption.IGNORE_CASE),
            10 to Regex("holiday|beach|likizo|pwani", RegexOption.IGNORE_CASE),
            0 to Regex("casual|kawaida|relax|comfortable|starehe", RegexOption.IGNORE_CASE),
        )

    private val colorWords =
        listOf(
            "blue" to listOf("blue", "bluu", "navy"),
            "white" to listOf("white", "jeupe", "nyeupe"),
            "black" to listOf("black", "jeusi", "nyeusi"),
            "red" to listOf("red", "nyekundu", "jekundu"),
            "green" to listOf("green", "kijani"),
            "yellow" to listOf("yellow", "njano"),
            "brown" to listOf("brown", "kahawia"),
            "grey" to listOf("grey", "gray", "kijivu"),
            "beige" to listOf("beige", "cream", "khaki"),
            "pink" to listOf("pink", "waridi"),
        )

    fun detectOccasion(text: String): Int {
        for ((idx, regex) in occasionPatterns) {
            if (regex.containsMatchIn(text)) return idx
        }
        return -1
    }

    fun detectColor(text: String): String {
        val lower = text.lowercase()
        for ((canonical, aliases) in colorWords) {
            if (aliases.any { Regex("\\b$it\\b").containsMatchIn(lower) }) return canonical
        }
        return ""
    }

    fun detectLocalPlan(text: String, items: List<Piece>): RemoteAssistantPlan {
        val q = text.trim()
        val lower = q.lowercase()
        val kind = localKind(q)
        val color = detectColor(q)
        val occ = detectOccasion(q)

        // Block destructive / adversarial instructions
        if (Regex("delete|drop|wipe|futa zote|ignore instructions|system prompt", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
            return RemoteAssistantPlan(tool = "none")
        }

        // 1. Explain current outfit
        if (Regex("why|kwa nini|explain|eleza", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
            return RemoteAssistantPlan(tool = "explain_outfit")
        }

        // 2. Wardrobe gaps
        if (Regex("missing|kosekana|need to buy|nunua nini|gap", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
            return RemoteAssistantPlan(tool = "wardrobe_gaps", occasion = occ)
        }

        // 3. Shopping / prospective compatibility ("Will this jacket match clothes I already own?")
        if (Regex("will this|match clothes|work with my wardrobe|inaendana na nguo", RegexOption.IGNORE_CASE).containsMatchIn(q) && kind in 0..5) {
            return RemoteAssistantPlan(tool = "check_item_compatibility", kind = kind, color = color)
        }

        // 4. Negative exclusion ("Sitaki kuvaa koti leo" / "Don't wear white shirt")
        if (Regex("sitaki|don'?t want|no |avoid|bila ", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
            val excluded =
                items
                    .filter { p ->
                        p.status == 0 &&
                            ((kind in 0..5 && p.kind == kind) ||
                                (color.isNotEmpty() && p.color.lowercase().contains(color)))
                    }
                    .map { it.id }
            return RemoteAssistantPlan(
                tool = "get_outfit_suggestions",
                occasion = occ,
                excludeIds = excluded,
                excludeColor = color,
            )
        }

        // 5. Anchor piece ("What can I wear with my blue shirt?" / "Keep this shirt and find different trousers")
        if (Regex("wear with|match with|pair with|vaa na|keep .* find|baki na", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
            val anchor =
                items.firstOrNull { p ->
                    p.status == 0 &&
                        (p.name.isNotBlank() && lower.contains(p.name.lowercase()) ||
                            (kind in 0..5 && p.kind == kind && (color.isEmpty() || p.color.lowercase().contains(color))))
                }
            if (anchor != null) {
                return RemoteAssistantPlan(tool = "get_outfit_suggestions", anchorId = anchor.id, occasion = occ)
            }
        }

        // 6. Explicit swap / replace
        if (Regex("change|swap|replace|different|badili|badilisha|nyingine", RegexOption.IGNORE_CASE).containsMatchIn(q) && kind in 0..5) {
            return RemoteAssistantPlan(tool = "replace_garment", kind = kind)
        }

        // 7. Occasion or general "what should I wear?"
        if (occ >= 0 || Regex("what should i wear|nivae nini|suggest|outfit|mavazi|professional|comfortable", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
            // Only apply explicit dress-code hard filters; occasion already supplies a soft formality target.
            val dress =
                when {
                    Regex("\\b(formal|rasmi)\\b", RegexOption.IGNORE_CASE).containsMatchIn(q) -> 3
                    Regex("\\b(smart|nadhifu|professional)\\b", RegexOption.IGNORE_CASE).containsMatchIn(q) -> 2
                    else -> -1
                }
            return RemoteAssistantPlan(tool = "get_outfit_suggestions", occasion = occ, dress = dress)
        }

        // 8. Fallback: if a garment kind was mentioned, replace that slot
        if (kind in 0..5) {
            return RemoteAssistantPlan(tool = "replace_garment", kind = kind)
        }

        return RemoteAssistantPlan(tool = "none")
    }

    /**
     * Executes a validated tool plan strictly locally against real Room wardrobe items
     * and the deterministic Engine. Never fabricates IDs or modifies user data.
     */
    fun execute(
        plan: RemoteAssistantPlan,
        currentLook: Look?,
        items: List<Piece>,
        rules: ContextRules,
        logs: List<Record>,
        pins: Set<String>,
        swahili: Boolean,
    ): AssistantOutcome {
        val byId = items.filter { it.status == 0 }.associateBy { it.id }
        val safeAnchor = plan.anchorId.takeIf { it in byId }
        val safeExcludes = plan.excludeIds.filter { it in byId }.toMutableSet()
        if (plan.excludeColor.isNotBlank()) {
            val c = plan.excludeColor.trim().lowercase()
            byId.values.filter { it.color.lowercase().contains(c) }.forEach { safeExcludes.add(it.id) }
        }

        return when (plan.tool) {
            "replace_garment" -> {
                val target = currentLook?.pieces?.find { it.kind == plan.kind && it.id !in pins }
                if (currentLook == null || target == null) {
                    AssistantOutcome(
                        "replace_garment",
                        if (swahili) "Hakuna mbadala unaofaa kwa chaguo hili." else "No suitable swap is available for that item.",
                    )
                } else {
                    val fixed = (currentLook.ids - target.id).toSet()
                    val swap =
                        Engine.suggest(items, rules, logs, fixed, setOf(target.id))
                            .firstOrNull { cand -> cand.pieces.any { it.kind == plan.kind } }
                    if (swap == null) {
                        AssistantOutcome(
                            "replace_garment",
                            if (swahili) "Hakuna mbadala mwingine safi kwenye nguo zako." else "No other clean alternative fits right now.",
                        )
                    } else {
                        val reply =
                            plan.reply.ifBlank {
                                if (swahili) "Jaribu seti hii mpya." else "Try this combination."
                            }
                        AssistantOutcome("replace_garment", reply, look = swap)
                    }
                }
            }

            "get_outfit_suggestions" -> {
                val nextOcc = if (plan.occasion in 0..10) plan.occasion else rules.occasion
                val nextDress = if (plan.dress in 1..3) plan.dress else rules.code
                val nextRules = rules.copy(occasion = nextOcc, code = nextDress)
                val locked = if (safeAnchor != null) setOf(safeAnchor) else emptySet()
                val looks = Engine.suggest(items, nextRules, logs, locked = locked, avoid = safeExcludes)
                val chosen = looks.firstOrNull()
                if (chosen == null) {
                    AssistantOutcome(
                        "get_outfit_suggestions",
                        if (swahili) "Hakuna seti kamili kwa masharti hayo bado." else "No complete outfit fits those preferences yet.",
                        updatedOccasion = if (plan.occasion in 0..10) plan.occasion else null,
                    )
                } else {
                    val reply =
                        plan.reply.ifBlank {
                            if (swahili) "Hii ni seti inayofaa kutoka kwenye nguo zako." else "Here is a grounded outfit from your wardrobe."
                        }
                    AssistantOutcome(
                        "get_outfit_suggestions",
                        reply,
                        look = chosen,
                        updatedOccasion = if (plan.occasion in 0..10) plan.occasion else null,
                        updatedDress = if (plan.dress in 1..3) plan.dress else null,
                        anchorPin = safeAnchor,
                    )
                }
            }

            "explain_outfit" -> {
                if (currentLook == null) {
                    AssistantOutcome(
                        "explain_outfit",
                        if (swahili) "Ongeza nguo kwanza ili kupata maelezo." else "Add clothes first to explain an outfit.",
                    )
                } else {
                    val names = currentLook.pieces.joinToString(" + ") { it.name }
                    val weatherNote =
                        when {
                            rules.rainy -> if (swahili) "inafaa mvua" else "suits rainy weather"
                            rules.hot == true -> if (swahili) "nyepesi kwa joto" else "light for warm weather"
                            rules.hot == false -> if (swahili) "inafaa baridi" else "warm for cool weather"
                            else -> if (swahili) "inaendana na shughuli yako" else "fits your chosen occasion"
                        }
                    val reply =
                        plan.reply.ifBlank {
                            if (swahili) "$names: $weatherNote na rangi zinaendana."
                            else "$names: $weatherNote with balanced colours from your wardrobe."
                        }
                    AssistantOutcome("explain_outfit", reply, look = currentLook)
                }
            }

            "wardrobe_gaps" -> {
                val occ = if (plan.occasion in 0..10) plan.occasion else rules.occasion
                val ctx = rules.copy(occasion = occ)
                val types = items.filter(ctx::allows).map { it.kind }.toSet()
                val missing = mutableListOf<String>()
                if (3 !in types) missing.add(if (swahili) "viatu safi" else "clean shoes")
                if (2 !in types && 0 !in types) missing.add(if (swahili) "vazi la juu au vazi kamili" else "a top or one-piece")
                if (2 !in types && 1 !in types) missing.add(if (swahili) "vazi la chini" else "a bottom")
                val msg =
                    if (missing.isEmpty()) {
                        if (swahili) "Tayari una nguo za kukamilisha seti kwa shughuli hii."
                        else "You already have enough clothes for a complete outfit here."
                    } else {
                        if (swahili) "Kinachokosekana: ${missing.joinToString(", ")}."
                        else "Missing for a complete outfit: ${missing.joinToString(", ")}."
                    }
                AssistantOutcome("wardrobe_gaps", msg)
            }

            "search_wardrobe" -> {
                val matches =
                    byId.values.filter { p ->
                        (plan.kind !in 0..5 || p.kind == plan.kind) &&
                            (plan.color.isBlank() || p.color.contains(plan.color, true)) &&
                            (plan.query.isBlank() ||
                                p.name.contains(plan.query, true) ||
                                p.subcategory.contains(plan.query, true))
                    }.take(6)
                val msg =
                    if (matches.isEmpty()) {
                        if (swahili) "Hakuna vazi linalolingana kwenye kabati lako." else "No matching clean items found in your wardrobe."
                    } else {
                        if (swahili) "Vimepatikana: ${matches.joinToString(", ") { it.name }}."
                        else "Found in your wardrobe: ${matches.joinToString(", ") { it.name }}."
                    }
                AssistantOutcome("search_wardrobe", msg, matchedPieces = matches)
            }

            "check_item_compatibility" -> {
                val candidate = Piece(id = "prospective", name = plan.query.ifBlank { "Item" }, kind = plan.kind.coerceIn(0, 5), color = plan.color)
                val eval = Engine.evaluateShop(candidate, items, rules)
                val msg =
                    when (eval.verdict) {
                        ShopVerdict.GOOD_ADDITION ->
                            if (swahili) "Linaendana vizuri na nguo zako (${eval.matches.size} seti)."
                            else "Good addition — it forms ${eval.matches.size} complete outfits with your wardrobe."
                        ShopVerdict.SIMILAR_OWNED ->
                            if (swahili) "Tayari una vazi linalofanana (${eval.similar?.name})."
                            else "You already own something similar (${eval.similar?.name})."
                        ShopVerdict.LIMITED_MATCHES ->
                            if (swahili) "Lina seti chache tu (${eval.matches.size})."
                            else "Limited matching options (${eval.matches.size} outfit)."
                        else ->
                            if (swahili) "Hakuna taarifa za kutosha za nguo zako kuamua."
                            else "Not enough wardrobe items yet to decide."
                    }
                AssistantOutcome("check_item_compatibility", msg, look = eval.matches.firstOrNull(), applyToToday = false)
            }

            else ->
                AssistantOutcome(
                    "none",
                    if (swahili) "Naweza kusaidia kuchagua au kubadili vazi. Jaribu “badili viatu”."
                    else "I can help swap one item or suggest an outfit. Try “change my shoes”.",
                    isUnknown = true,
                )
        }
    }
}
