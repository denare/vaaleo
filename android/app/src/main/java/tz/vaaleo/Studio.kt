package tz.vaaleo

/** The editor can hold incomplete outfits. Only Engine-verified complete looks can be worn. */
internal class Studio(
    items: List<Piece>, private val rules: ContextRules, private val logs: List<Record>,
    val ranked: List<Look>, selection: List<String>, val pins: Set<String>, mode: Boolean?
) {
    val groups = items.filter { it.id.isNotBlank() && rules.allows(it) }
        .groupBy { it.kind }.mapValues { (_, pieces) -> pieces.sortedBy { it.id } }
    private val chosen = (pins + selection).mapNotNull { id -> items.find { it.id == id && rules.allows(it) } }
    val single = chosen.firstOrNull { it.kind <= 2 }?.let { it.kind == 2 }
        ?: mode ?: ranked.firstOrNull()?.pieces?.any { it.kind == 2 } ?: (2 in groups)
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
        val next = options[(options.indexOfFirst { it.ids == ids } + 1) % options.size]
        return next.ids.takeUnless { it == ids }
    }
}
