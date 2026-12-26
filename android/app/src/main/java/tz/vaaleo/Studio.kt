package tz.vaaleo

/** The editor can hold incomplete outfits. Only Engine-verified complete looks can be worn. */
internal class Studio(
    items: List<Piece>, private val rules: ContextRules, private val logs: List<Record>,
    ranked: List<Look>, selection: List<String>, val pins: Set<String>, mode: Boolean?
) {
    private val current = items.associateBy { it.id }
    val ranked = ranked.filter { look -> look.pieces.all { current[it.id] == it && rules.allows(it) } }
    val groups = items.filter { it.id.isNotBlank() && rules.allows(it) }
        .groupBy { it.kind }.mapValues { (_, pieces) -> pieces.sortedBy { it.id } }
    private val chosen = (pins + selection).mapNotNull { id -> items.find { it.id == id && rules.allows(it) } }
    private val preferred = chosen.firstOrNull { it.kind <= 2 }?.let { it.kind == 2 } ?: mode
    val single = when {
        chosen.any { it.kind <= 2 && it.id in pins } -> chosen.any { it.kind == 2 }
        2 !in groups -> false
        0 !in groups || 1 !in groups -> if (chosen.size < selection.size || (0 !in groups && 1 !in groups)) true else preferred ?: true
        else -> preferred ?: this.ranked.firstOrNull()?.pieces?.any { it.kind == 2 } ?: false
    }
    val canSwitch = if (single) 0 in groups || 1 in groups else 2 in groups
    private fun slots(one: Boolean) = (if (one) listOf(2) else listOf(0, 1)) +
        (if (rules.indoorsBarefoot) emptyList() else listOf(3)) +
        chosen.map { it.kind }.filter { it >= 4 }.distinct().sorted()
    val tracks = slots(single)
    private fun matches(candidate: Look, one: Boolean) =
        candidate.pieces.any { it.kind == 2 } == one && candidate.ids.containsAll(pins)
    private fun assemble(one: Boolean): List<Piece> {
        val best = ranked.firstOrNull { matches(it, one) }?.pieces.orEmpty()
        return slots(one).mapNotNull { kind ->
            chosen.find { it.kind == kind } ?: best.find { it.kind == kind } ?: groups[kind]?.first()
        }
    }
    val pieces = assemble(single)
    val ids = pieces.map { it.id }
    // Restrict the input, not the score. Manual picks beyond the ranked shortlist remain reachable.
    val look = if (pieces.size == tracks.size && ids.containsAll(pins))
        Engine.suggest(pieces, rules, logs, ids.toSet()).singleOrNull() else null

    fun replace(piece: Piece): List<String> {
        if (piece !in groups[piece.kind].orEmpty()) return ids
        return pieces.map { if (it.kind == piece.kind && it.id !in pins) piece.id else it.id }
    }

    fun switch(): List<String>? = if (!canSwitch || pieces.any { it.kind <= 2 && it.id in pins })
        null else assemble(!single).map { it.id }

    fun another(): List<String>? {
        val options = ranked.filter { matches(it, single) }
        if (options.isEmpty()) return null
        val baseIds = pieces.filter { it.kind < 4 }.map { it.id }
        val current = options.indexOfFirst { look -> look.pieces.filter { it.kind < 4 }.map { it.id } == baseIds }
        val base = options[(current + 1) % options.size].pieces.filter { it.kind < 4 }
        val finishing = pieces.filter { it.kind >= 4 }.map { extra ->
            if (extra.id in pins) extra else {
                val group = groups.getValue(extra.kind)
                group[(group.indexOf(extra) + 1) % group.size]
            }
        }
        val next = base + finishing
        return Engine.suggest(next, rules, logs, next.map { it.id }.toSet())
            .singleOrNull()?.ids?.takeUnless { it == ids }
    }
}

/** Pin the proposed replacement for scoring so optional pieces are included as well. */
internal fun replacement(look: Look, piece: Piece, rules: ContextRules, logs: List<Record>): Look? {
    val parts = look.pieces.map { if (it.kind == piece.kind) piece else it }
    return Engine.suggest(parts, rules, logs, parts.map { it.id }.toSet()).singleOrNull()
}
