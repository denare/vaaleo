package tz.vaaleo

data class ContextRules(
    val occasion: Int = 0,
    val code: Int = 0,
    val covered: Boolean = false,
    val favorite: String = "",
    val hot: Boolean? = null,
    val indoorsBarefoot: Boolean = false,
) {
    val target
        get() = if (code != 0) code else listOf(1, 2, 3, 3, 1, 1, 2)[occasion]

    fun allows(p: Piece) =
        p.status == 0 &&
            (code == 0 || p.dress == code) &&
            (!covered || p.kind >= 3 || p.coverage == 2)
}

data class Look(val pieces: List<Piece>, val points: Int, val reasons: List<Int>) {
    val ids
        get() = pieces.map { it.id }
}

object Engine {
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
                a.name.isNotBlank() && a.name.trim().equals(b.name.trim(), true))

    fun suggest(
        items: List<Piece>,
        rules: ContextRules,
        recent: List<Record> = emptyList(),
        locked: Set<String> = emptySet(),
        avoid: Set<String> = emptySet(),
    ): List<Look> {
        if (locked.size > 6 || locked.any { it.isBlank() }) return emptyList()
        val seen = mutableMapOf<String, Int>()
        recent.forEachIndexed { index, record ->
            record.ids.split(",").forEach { seen.putIfAbsent(it, index) }
        }
        val favorite = rules.favorite.trim()
        fun priority(p: Piece): Int {
            val warmth =
                when (rules.hot) {
                    true -> 1
                    false -> 2
                    null -> -1
                }
            return (if (p.dress == rules.target) 4 else 0) +
                (if (p.warmth == warmth) 2 else 0) +
                (if (favorite.isNotEmpty() && favorite.equals(p.color.trim(), true)) 3 else 0)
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
        return bodies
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
                    award(parts.all { it.dress == rules.target }, 6, 0)
                    score += parts.count { it.dress == rules.target }
                    award(parts.all { it.print != 0 } && parts.count { it.print == 2 } <= 1, 2, 1)
                    val colors =
                        parts.map { it.color.trim().lowercase() }.filter { it.isNotBlank() }
                    award(colors.distinct().size < colors.size, 2, 2)
                    award(rules.favorite.trim().lowercase() in colors, 3, 3)
                    award(
                        rules.hot != null && body.all { it.warmth == if (rules.hot) 1 else 2 },
                        4,
                        4,
                    )
                    award(parts.none { it.id in penalties }, 2, 5)
                    score -= parts.sumOf { penalties[it.id] ?: 0 }
                    if (parts.map { it.id }.toSet() in rejected) score -= 10
                    Look(parts, score, reasons)
                }
            }
            .sortedByDescending { it.points }
    }
}
