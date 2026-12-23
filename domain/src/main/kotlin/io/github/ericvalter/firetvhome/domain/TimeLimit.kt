package io.github.ericvalter.firetvhome.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

const val DAY_MINUTES = 24 * 60

/** Regra de um dia. Tempo nulo é sem limite; de 0 a 24h é qualquer horário. */
data class DayRule(val limitMinutes: Int?, val fromMinute: Int = 0, val untilMinute: Int = DAY_MINUTES) {
    /** Os mesmos passos das telas: tempo de 15 em 15 minutos, horário de 30 em 30. */
    val isValid: Boolean
        get() = (limitMinutes == null || limitMinutes in 15..12 * 60 && limitMinutes % 15 == 0) &&
            fromMinute >= 0 && fromMinute < untilMinute && untilMinute <= DAY_MINUTES &&
            fromMinute % 30 == 0 && untilMinute % 30 == 0
}

data class LimitRules(val weekdays: DayRule = DayRule(120), val weekend: DayRule = DayRule(180)) {
    fun on(day: DayOfWeek): DayRule = if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) weekend else weekdays
}

/** Uso do dia. O tempo liberado com a senha é gasto primeiro e vale acima de qualquer regra. */
data class Usage(val epochDay: Long, val usedSeconds: Long = 0, val freeSeconds: Long = 0)

enum class BlockReason { TIME_OVER, OUT_OF_HOURS }

/** Quanto falta para bloquear. Segundos nulos: nada bloqueia hoje. */
data class Remaining(val seconds: Long?, val reason: BlockReason? = null) {
    val isBlocked: Boolean get() = seconds == 0L
}

object TimeLimit {
    /**
     * Zera só quando o dia avança. Ao ligar, a TV pode ficar com a data antiga até a
     * internet acertar o relógio, e isso não pode devolver o tempo já usado.
     */
    fun onDay(usage: Usage, epochDay: Long): Usage = if (epochDay > usage.epochDay) Usage(epochDay) else usage

    fun watch(usage: Usage, seconds: Long): Usage {
        val free = minOf(seconds, usage.freeSeconds)
        return usage.copy(freeSeconds = usage.freeSeconds - free, usedSeconds = usage.usedSeconds + seconds - free)
    }

    fun remaining(rules: LimitRules, usage: Usage, now: LocalDateTime): Remaining {
        val clockIsRight = now.toLocalDate().toEpochDay() == usage.epochDay
        val rule = rules.on(LocalDate.ofEpochDay(usage.epochDay).dayOfWeek)
        val second = now.toLocalTime().toSecondOfDay() + usage.freeSeconds
        val hours = if (clockIsRight) secondsUntilClosing(rule, second) else null
        val time = rule.limitMinutes?.let { (it * 60L - usage.usedSeconds).coerceAtLeast(0) }

        val normal = when {
            hours != null && (time == null || hours < time) -> Remaining(hours, BlockReason.OUT_OF_HOURS)
            time != null -> Remaining(time, BlockReason.TIME_OVER)
            else -> Remaining(null)
        }
        return normal.copy(seconds = normal.seconds?.plus(usage.freeSeconds))
    }

    private fun secondsUntilClosing(rule: DayRule, second: Long): Long? = when {
        rule.fromMinute == 0 && rule.untilMinute == DAY_MINUTES -> null
        second < rule.fromMinute * 60L -> 0
        else -> (rule.untilMinute * 60L - second).coerceAtLeast(0)
    }

    private val WARNINGS = listOf(60L, 5 * 60L)

    /** Minutos do aviso a mostrar agora, uma vez a cada marca. */
    fun warning(before: Long?, after: Long?): Int? {
        if (after == null || after == 0L) return null
        return WARNINGS.firstOrNull { after <= it && (before == null || before > it) }?.let { (it / 60).toInt() }
    }
}
