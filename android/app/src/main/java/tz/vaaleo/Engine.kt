package tz.vaaleo

data class ContextRules(
    val occasion: Int = 0,
    val code: Int = 0,
    val covered: Boolean = false,
    val favorite: String = "",
    val hot: Boolean? = null,
    val indoorsBarefoot: Boolean = false,
    val rainy: Boolean = false,
    val humid: Boolean = false,
    val windy: Boolean = false,
    val coolEvening: Boolean = false,
    val learned: Map<String, Int> = emptyMap(),
) {
    // 0=Casual, 1=Office, 2=Interview, 3=Wedding, 4=Travel, 5=Outdoors,
    // 6=University, 7=Meeting, 8=Religious, 9=Family, 10=Holiday
    val target
        get() =
            if (code != 0) code
            else listOf(1, 2, 3, 3, 1, 1, 1, 2, 2, 2, 1).getOrElse(occasion) { 1 }

    val occasionKey
        get() =
            listOf(
                    "casual",
                    "office",
                    "interview",
                    "wedding",
                    "travel",
                    "outdoors",
                    "university",
                    "meeting",
                    "religious",
                    "family",
                    "holiday",
                )
                .getOrElse(occasion) { "casual" }

    fun allows(p: Piece) =
        p.status == 0 &&
            (code == 0 || p.dress == code) &&
            (!covered || p.kind >= 3 || p.coverage == 2)
}

data class Look(val pieces: List<Piece>, val points: Int, val reasons: List<Int>) {
    val ids
        get() = pieces.map { it.id }
}

data class OutfitExplanation(
    val confirmed: List<String>,
    val uncertain: List<String>,
    val headline: String,
    val detail: String,
)

enum class ShopVerdict {
    OUTSIDE_FILTERS,
    INSUFFICIENT_DATA,
    EMPTY_AVAILABLE,
    SIMILAR_OWNED,
    NO_MATCHES,
    LIMITED_MATCHES,
    GOOD_ADDITION,
}

data class ShopEvaluation(
    val verdict: ShopVerdict,
    val matches: List<Look>,
    val similar: Piece?,
    val distinctPartners: Int,
    val fillsGap: Boolean,
    val versatileOccasions: Int,
)

object ColorHarmony {
    private val neutrals =
        setOf(
            "black",
            "white",
            "grey",
            "gray",
            "beige",
            "cream",
            "ivory",
            "navy",
            "denim",
            "khaki",
            "brown",
            "tan",
            "charcoal",
            "silver",
            "gold",
            "nyeusi",
            "nyeupe",
            "kijivu",
            "kahawia",
        )
    private val warm =
        setOf(
            "red",
            "orange",
            "yellow",
            "coral",
            "burgundy",
            "maroon",
            "mustard",
            "pink",
            "peach",
            "rust",
            "terracotta",
            "nyekundu",
            "njano",
            "waridi",
        )
    private val cool =
        setOf(
            "blue",
            "green",
            "teal",
            "mint",
            "olive",
            "purple",
            "lavender",
            "indigo",
            "cyan",
            "turquoise",
            "bluu",
            "kijani",
            "zambarau",
        )

    private fun bucket(color: String): Int {
        val c = color.trim().lowercase()
        if (c.isEmpty()) return 0
        if (neutrals.any { c.contains(it) }) return 1
        if (warm.any { c.contains(it) }) return 2
        if (cool.any { c.contains(it) }) return 3
        return 4
    }

    /**
     * Scores real colour harmony: neutral anchors with accent colours, complementary
     * warm+cool pairings, or cohesive tonal neutrals — never relying on repeated identical colour.
     */
    fun score(colors: List<String>): Int {
        val clean = colors.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (clean.size < 2) return 0
        val buckets = clean.map(::bucket)
        val hasNeutral = 1 in buckets
        val accentBuckets = buckets.filter { it == 2 || it == 3 }
        return when {
            // Pure neutral palette (black/white/beige/navy)
            buckets.all { it == 1 } -> 3
            // Classic neutral + 1 accent family (e.g. white shirt + navy trousers + brown loafers)
            hasNeutral && accentBuckets.distinct().size <= 1 -> 4
            // Complementary warm + cool with neutral anchor (e.g. navy + mustard + white)
            hasNeutral && 2 in buckets && 3 in buckets -> 3
            // Harmonious analogous accents without clash
            accentBuckets.distinct().size == 1 && clean.distinct().size >= 2 -> 2
            // Competing loud accents with no neutral anchor
            accentBuckets.distinct().size >= 2 && !hasNeutral -> -2
            else -> 0
        }
    }
}

object Engine {
    private val breathable = setOf("cotton", "linen", "silk", "kitenge", "kanga", "chiffon", "rayon")
    private val heavy = setOf("wool", "fleece", "denim", "leather", "knit", "velvet", "corduroy")
    private val openFootwear = setOf("sandal", "ndala", "sendo", "slipper", "flip")
    private val closedFootwear =
        setOf("boot", "loafer", "sneaker", "trainer", "oxford", "brogue", "derby", "moccasin", "closed", "ngozi")
    private val occasionNamesEn =
        listOf("Casual", "Office", "Interview", "Wedding", "Travel", "Outdoors", "University", "Meeting", "Religious", "Family", "Holiday")
    private val occasionNamesSw =
        listOf("Kawaida", "Ofisini", "Usaili", "Harusi", "Safari", "Nje", "Chuo", "Kikao", "Ibada", "Familia", "Likizo")

    private fun isOpenFootwear(p: Piece): Boolean {
        val text = "${p.name} ${p.subcategory}".lowercase()
        return openFootwear.any { text.contains(it) }
    }

    private fun isClosedFootwear(p: Piece): Boolean {
        val text = "${p.name} ${p.subcategory}".lowercase()
        return !isOpenFootwear(p) && closedFootwear.any { text.contains(it) }
    }

    fun complete(items: List<Piece>, rules: ContextRules): Boolean {
        val kinds = items.filter(rules::allows).map { it.kind }.toSet()
        return (rules.indoorsBarefoot || 3 in kinds) && (2 in kinds || (0 in kinds && 1 in kinds))
    }

    fun similar(a: Piece, b: Piece) =
        b.status == 0 &&
            a.kind == b.kind &&
            a.color.isNotBlank() &&
            a.color.trim().equals(b.color.trim(), true) &&
            (a.print != 0 && a.print == b.print ||
                a.subcategory.isNotBlank() &&
                    a.subcategory.trim().equals(b.subcategory.trim(), true) ||
                a.name.isNotBlank() && a.name.trim().equals(b.name.trim(), true))

    fun evaluateShop(candidate: Piece, items: List<Piece>, rules: ContextRules): ShopEvaluation {
        val available = items.filter(rules::allows)
        val matches = suggest(available + candidate, rules, locked = setOf(candidate.id))
        val similar = available.firstOrNull { similar(candidate, it) }
        val distinctPartners =
            matches.asSequence().flatMap { it.pieces.asSequence() }.filter { it.id != candidate.id }.map { it.id }.distinct().count()
        val fillsGap = !complete(available, rules) && matches.isNotEmpty()
        val versatileOccasions =
            listOf(0, 1, 3, 6).count { occ ->
                val occRules = rules.copy(occasion = occ, code = 0)
                suggest(items.filter(occRules::allows) + candidate, occRules, locked = setOf(candidate.id)).isNotEmpty()
            }
        val verdict =
            when {
                !rules.allows(candidate) -> ShopVerdict.OUTSIDE_FILTERS
                items.isEmpty() -> ShopVerdict.INSUFFICIENT_DATA
                available.isEmpty() -> ShopVerdict.EMPTY_AVAILABLE
                similar != null -> ShopVerdict.SIMILAR_OWNED
                matches.isEmpty() -> ShopVerdict.NO_MATCHES
                // Do not call a garment a good addition from 1 single combination unless it fills a real wardrobe gap
                fillsGap || (matches.size >= 2 && distinctPartners >= 2) -> ShopVerdict.GOOD_ADDITION
                else -> ShopVerdict.LIMITED_MATCHES
            }
        return ShopEvaluation(verdict, matches, similar, distinctPartners, fillsGap, versatileOccasions)
    }

    fun suggest(
        items: List<Piece>,
        rules: ContextRules,
        recent: List<Record> = emptyList(),
        locked: Set<String> = emptySet(),
        avoid: Set<String> = emptySet(),
    ): List<Look> {
        if (locked.size > 6 || locked.any { it.isBlank() }) return emptyList()
        val seen = mutableMapOf<String, Int>()
        val wearCounts = mutableMapOf<String, Int>()
        recent.forEachIndexed { index, record ->
            record.ids.split(",").forEach { id ->
                seen.putIfAbsent(id, index)
                if (record.worn) wearCounts[id] = (wearCounts[id] ?: 0) + 1
            }
        }
        val favorite = rules.favorite.trim()
        val occKey = rules.occasionKey
        fun priority(p: Piece): Int {
            val warmth =
                when (rules.hot) {
                    true -> 1
                    false -> 2
                    null -> -1
                }
            val learnedScore =
                (rules.learned["item:${p.id}"] ?: 0) +
                    (rules.learned["color:${p.color.trim().lowercase()}"] ?: 0) +
                    (rules.learned["style:${p.style.trim().lowercase()}"] ?: 0)
            val occMatch = if (p.occasions.split(",").any { it.trim().equals(occKey, true) }) 3 else 0
            return (if (p.dress == rules.target) 4 else 0) +
                (if (p.warmth == warmth) 2 else 0) +
                (if (favorite.isNotEmpty() && favorite.equals(p.color.trim(), true)) 3 else 0) +
                occMatch +
                learnedScore.coerceIn(-4, 4)
        }
        val groups =
            items
                .distinctBy { it.id }
                .filter {
                    it.id.isNotBlank() && it.kind in 0..5 && rules.allows(it) && it.id !in avoid
                }
                .sortedWith(
                    compareByDescending<Piece> { it.id in locked }
                        .thenBy { (seen[it.id] ?: Int.MAX_VALUE) < 8 }
                        .thenByDescending { priority(it) }
                        .thenBy { wearCounts[it.id] ?: 0 }
                        .thenByDescending { seen[it.id] ?: Int.MAX_VALUE }
                        .thenBy { it.id }
                )
                .groupBy { it.kind }
        fun slot(i: Int) = groups[i].orEmpty().take(16)
        val shoes = if (rules.indoorsBarefoot) listOf(null) else slot(3)
        val bodies =
            slot(2).map { listOf(it) } + slot(0).flatMap { top -> slot(1).map { listOf(top, it) } }
        val extras = (slot(4) + slot(5)).filter { it.id in locked }
        if (extras.distinctBy { it.kind }.size != extras.size) return emptyList()
        val rejected =
            recent.take(8).filterNot { it.worn }.map { it.ids.split(",").toSet() }.toSet()
        val penalties =
            recent
                .take(8)
                .flatMap { r -> r.ids.split(",").map { it to if (r.worn) 3 else 2 } }
                .groupBy({ it.first }, { it.second })
                .mapValues { it.value.sum() }
        val ranked =
            bodies
                .flatMap { body ->
                    shoes.mapNotNull { shoe ->
                        val parts = body + listOfNotNull(shoe) + extras
                        if (!parts.map { it.id }.containsAll(locked)) return@mapNotNull null
                        val reasons = mutableListOf<Int>()
                        var score = 0
                        fun award(test: Boolean, n: Int, index: Int) {
                            if (test) {
                                score += n
                                reasons.add(index)
                            }
                        }
                        // 0: Matches the occasion / formality (confirmed only with matching dress or non-conflicting occasion tag)
                        val occasionTagged =
                            parts.any { p -> p.occasions.split(",").any { it.trim().equals(occKey, true) } }
                        val formalityClash =
                            parts.any { it.dress != 0 && kotlin.math.abs(it.dress - rules.target) >= 2 }
                        award(parts.all { it.dress == rules.target } || (occasionTagged && !formalityClash), 6, 0)
                        score += parts.count { it.dress == rules.target }
                        // 1: Balanced patterns
                        award(parts.all { it.print != 0 } && parts.count { it.print == 2 } <= 1, 2, 1)
                        // 2: Colour harmony (neutral + accent / complementary — NOT repeated identical colour)
                        val colors = parts.map { it.color.trim().lowercase() }.filter { it.isNotBlank() }
                        val harmony = ColorHarmony.score(colors)
                        if (harmony > 0) {
                            score += harmony
                            reasons.add(2)
                        } else if (harmony < 0) {
                            score += harmony
                        }
                        // 3: Favourite colour or learned preference
                        val learnedBonus =
                            parts.sumOf { p ->
                                (rules.learned["item:${p.id}"] ?: 0) +
                                    (rules.learned["color:${p.color.trim().lowercase()}"] ?: 0) +
                                    (rules.learned["style:${p.style.trim().lowercase()}"] ?: 0)
                            }.coerceIn(-5, 5)
                        score += learnedBonus
                        award(
                            favorite.isNotEmpty() && favorite.lowercase() in colors || learnedBonus >= 2,
                            3,
                            3,
                        )
                        // 4: Weather suitability (requires active weather context and positive garment attributes, without weather conflicts)
                        val heavyInHeat =
                            rules.hot == true && body.any { p -> heavy.any { p.material.lowercase().contains(it) } }
                        val openInRain = rules.rainy && shoe != null && isOpenFootwear(shoe)
                        val tempMatch =
                            rules.hot != null &&
                                !heavyInHeat &&
                                body.all {
                                    it.warmth == (if (rules.hot) 1 else 2) ||
                                        (rules.hot && it.weatherFit in setOf("hot", "warm")) ||
                                        (!rules.hot && it.weatherFit == "cool")
                                }
                        val humidMatch =
                            rules.humid &&
                                !heavyInHeat &&
                                body.any { p -> breathable.any { p.material.lowercase().contains(it) } }
                        val rainMatch =
                            rules.rainy &&
                                !openInRain &&
                                parts.any {
                                    it.weatherFit == "rain" || (it.kind == 3 && isClosedFootwear(it))
                                }
                        val windCoolMatch =
                            (rules.windy || rules.coolEvening) &&
                                parts.any { it.kind == 4 || it.warmth == 2 }
                        award(tempMatch || humidMatch || rainMatch || windCoolMatch, 4, 4)
                        if (heavyInHeat) score -= 2
                        if (openInRain) score -= 2
                        if (windCoolMatch) score += 2
                        // 5: Freshness / outside recent wear and feedback
                        award(parts.none { it.id in penalties }, 2, 5)
                        score -= parts.sumOf { penalties[it.id] ?: 0 }
                        if (parts.map { it.id }.toSet() in rejected) score -= 10
                        Look(parts, score, reasons)
                    }
                }
                .sortedByDescending { it.points }

        // Keep top results diverse so "Try another" shows genuinely different looks first
        if (ranked.size <= 3) return ranked
        val diverse = mutableListOf<Look>()
        val remaining = ranked.toMutableList()
        diverse.add(remaining.removeAt(0))
        while (diverse.size < 8 && remaining.isNotEmpty()) {
            val prevIds = diverse.last().ids.toSet()
            val bestIdx =
                remaining.indices.maxByOrNull { idx ->
                    val overlap = remaining[idx].ids.count { it in prevIds }
                    remaining[idx].points - overlap * 2
                } ?: 0
            diverse.add(remaining.removeAt(bestIdx))
        }
        diverse.addAll(remaining)
        return diverse
    }

    /**
     * Produces a strictly grounded explanation derived only from actual garment attributes
     * and verified scoring results, clearly distinguishing confirmed compatibility from uncertainty.
     */
    fun explain(look: Look, rules: ContextRules, swahili: Boolean = false): OutfitExplanation {
        val parts = look.pieces
        val body = parts.filter { it.kind in 0..2 }
        val confirmed = mutableListOf<String>()
        val uncertain = mutableListOf<String>()

        val hasWeatherContext =
            rules.hot != null || rules.rainy || rules.humid || rules.windy || rules.coolEvening
        if (4 in look.reasons && hasWeatherContext) {
            val weatherBits = mutableListOf<String>()
            if (rules.hot == true && body.all { it.warmth == 1 || it.weatherFit in setOf("hot", "warm") }) {
                weatherBits.add(if (swahili) "nguo nyepesi kwa joto" else "light warmth for warm weather")
            } else if (rules.hot == false && body.all { it.warmth == 2 || it.weatherFit == "cool" }) {
                weatherBits.add(if (swahili) "nguo za joto kwa baridi" else "warm layers for cool weather")
            }
            if (rules.humid) {
                val mats =
                    body.mapNotNull { p ->
                        breathable.firstOrNull { p.material.lowercase().contains(it) }
                    }.distinct()
                if (mats.isNotEmpty()) {
                    weatherBits.add(
                        if (swahili) "vitambaa vyepesi (${mats.joinToString(", ")})"
                        else "breathable ${mats.joinToString(", ")} for humidity"
                    )
                }
            }
            if (rules.rainy) {
                val rainItems =
                    parts.filter { it.weatherFit == "rain" || (it.kind == 3 && isClosedFootwear(it)) }
                if (rainItems.isNotEmpty()) {
                    weatherBits.add(
                        if (swahili) "inafaa mvua (${rainItems.joinToString(", ") { it.name }})"
                        else "rain-ready (${rainItems.joinToString(", ") { it.name }})"
                    )
                }
            }
            if ((rules.windy || rules.coolEvening) && parts.any { it.kind == 4 || it.warmth == 2 }) {
                weatherBits.add(if (swahili) "ina vazi la kukinga upepo/baridi" else "includes a warm layer for wind/cool evening")
            }
            if (weatherBits.isNotEmpty()) {
                confirmed.add(
                    if (swahili) "Hali ya hewa: ${weatherBits.joinToString(", ")}"
                    else "Weather: ${weatherBits.joinToString(", ")}"
                )
            }
        } else if (!hasWeatherContext) {
            uncertain.add(
                if (swahili) "Hali ya hewa haijaangaliwa"
                else "Weather not checked"
            )
        } else {
            uncertain.add(
                if (swahili) "Ufaafu wa hali ya hewa haujathibitishwa (ongeza joto au kitambaa)"
                else "Weather fit unconfirmed (add warmth or material)"
            )
        }

        val occName =
            (if (swahili) occasionNamesSw else occasionNamesEn).getOrElse(rules.occasion) {
                if (swahili) "Kawaida" else "Casual"
            }
        if (0 in look.reasons) {
            val tagged = parts.filter { p -> p.occasions.split(",").any { it.trim().equals(rules.occasionKey, true) } }
            val note =
                if (tagged.isNotEmpty()) {
                    if (swahili) "Inaendana na $occName (${tagged.joinToString(", ") { it.name }})"
                    else "Matches $occName (${tagged.joinToString(", ") { it.name }})"
                } else {
                    if (swahili) "Inaendana na kiwango cha $occName"
                    else "Matches $occName formality"
                }
            confirmed.add(note)
        } else {
            val missingFormality = parts.any { it.dress == 0 && it.occasions.isBlank() }
            uncertain.add(
                if (missingFormality) {
                    if (swahili) "Ufaafu wa $occName haujathibitishwa (ongeza mtindo au shughuli)"
                    else "$occName fit unconfirmed (add formality or occasion tags)"
                } else {
                    if (swahili) "Mitindo tofauti kwa $occName"
                    else "Mixed formality for $occName"
                }
            )
        }

        val colors = parts.map { it.color.trim() }.filter { it.isNotBlank() }
        if (2 in look.reasons && colors.size >= 2) {
            confirmed.add(
                if (swahili) "Rangi zinaendana (${colors.distinct().joinToString(", ")})"
                else "Balanced colours (${colors.distinct().joinToString(", ")})"
            )
        } else if (colors.size < 2) {
            uncertain.add(
                if (swahili) "Mlingano wa rangi haujathibitishwa (ongeza rangi za nguo)"
                else "Colour harmony unconfirmed (add colour tags)"
            )
        } else if (ColorHarmony.score(colors) < 0) {
            uncertain.add(
                if (swahili) "Rangi zinapingana (${colors.distinct().joinToString(", ")}) — hakiki kwa macho"
                else "Contrasting colours (${colors.distinct().joinToString(", ")}) — check visually"
            )
        } else {
            uncertain.add(
                if (swahili) "Mlingano wa rangi haujathibitishwa"
                else "Colour harmony unconfirmed"
            )
        }

        if (1 in look.reasons) {
            confirmed.add(if (swahili) "Michoro inalingana" else "Balanced patterns")
        }
        if (3 in look.reasons) {
            confirmed.add(
                if (swahili) "Inaendana na rangi au mtindo uupendao"
                else "Matches your preferred colour or style"
            )
        }
        if (5 in look.reasons) {
            confirmed.add(if (swahili) "Hujavaa hivi karibuni" else "Not worn recently")
        }

        val headline =
            confirmed.firstOrNull()
                ?: if (swahili) "Nguo zilizopo zimeunganishwa (sifa hazijathibitishwa)"
                else "Available pieces combined (attributes unconfirmed)"

        val names = parts.joinToString(" + ") { it.name }
        val detail =
            buildString {
                append(names)
                if (confirmed.isNotEmpty()) {
                    append(if (swahili) ". Imethibitishwa: " else ". Confirmed: ")
                    append(confirmed.joinToString("; "))
                } else {
                    append(
                        if (swahili) ". Hakuna sifa zilizothibitishwa bado"
                        else ". No confirmed attribute checks yet"
                    )
                }
                if (uncertain.isNotEmpty()) {
                    append(if (swahili) ". Haijathibitishwa: " else ". Unconfirmed: ")
                    append(uncertain.joinToString("; "))
                }
                append(".")
            }
        return OutfitExplanation(confirmed, uncertain, headline, detail)
    }
}
