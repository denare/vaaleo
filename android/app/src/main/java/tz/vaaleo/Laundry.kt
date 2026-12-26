package tz.vaaleo

import java.time.*

const val CLEAN = 0
const val NEEDS_WASHING = 1
val categoryLimits = listOf(1, 3, 1, 10, 5, 5)

data class LaundrySettings(
    val limits: List<Int> = categoryLimits,
    val days: Set<Int> = emptySet(),
    val minute: Int = 8 * 60,
    val pile: Int = 5,
    val low: Int = 2,
)

fun Piece.ready() = !archived && status == CLEAN
fun Piece.limit(defaults: List<Int>) = threshold.takeIf { it > 0 } ?: defaults[kind]

fun Piece.wear(time: Long, defaults: List<Int>): Piece {
    require(ready())
    val count = sinceWash + 1
    return copy(total = total + 1, sinceWash = count, lastWorn = time,
        status = if (count >= limit(defaults)) NEEDS_WASHING else CLEAN, updated = time)
}

fun Piece.change(next: Int, time: Long): Piece {
    require(next == CLEAN || next == NEEDS_WASHING)
    if (status == next && !initial && (next != CLEAN || sinceWash == 0)) return this
    val washed = next == CLEAN && !initial
    return copy(status = next, updated = time, changed = time, initial = false,
        lastWashed = if (washed) time else lastWashed,
        sinceWash = if (washed) 0 else sinceWash)
}

data class Supply(val kind: Int, val count: Int, val days: Int?)

// Project the remaining wear budget at the last seven days' observed rate.
fun supply(items: List<Piece>, logs: List<Record>, settings: LaundrySettings, now: Long): List<Supply> {
    val recent = logs.filter { it.worn && now - it.time in 0 until 7 * 86400000L }
        .flatMap { it.ids.split(",") }.groupingBy { it }.eachCount()
    return items.filterNot { it.archived || it.initial }.groupBy { it.kind }.map { (kind, group) ->
        val clean = group.filter { it.ready() }
        val rate = group.sumOf { recent[it.id] ?: 0 }
        val wears = clean.sumOf { maxOf(1, it.limit(settings.limits) - it.sinceWash) }
        Supply(kind, clean.size, if (rate > 0) wears * 7 / rate else null)
    }.sortedWith(compareBy({ it.count }, { it.days ?: Int.MAX_VALUE }, { it.kind }))
}

fun nextWashReminder(now: ZonedDateTime, settings: LaundrySettings, snooze: Long = 0): ZonedDateTime? {
    if (settings.days.isEmpty()) return null
    if (snooze > now.toInstant().toEpochMilli()) {
        val later = Instant.ofEpochMilli(snooze).atZone(now.zone)
        if (later.hour in 7..20) return later
    }
    return (0L..7L).map { now.toLocalDate().plusDays(it).atStartOfDay()
        .plusMinutes(settings.minute.toLong()).atZone(now.zone) }
        .first { it > now && it.dayOfWeek.value in settings.days }
}

fun shouldNotify(now: ZonedDateTime, last: Long, snoozed: Boolean): Boolean =
    now.hour in 7..20 && (snoozed || last == 0L ||
        (now.toInstant().toEpochMilli() - last >= 18 * 3600000L &&
            Instant.ofEpochMilli(last).atZone(now.zone).toLocalDate() != now.toLocalDate()))
