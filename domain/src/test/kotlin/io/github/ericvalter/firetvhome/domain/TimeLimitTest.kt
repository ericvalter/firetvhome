package io.github.ericvalter.firetvhome.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class TimeLimitTest {
    private val tuesday = LocalDateTime.of(2026, 1, 6, 15, 0)
    private val saturday = LocalDateTime.of(2026, 1, 10, 15, 0)
    private val rules = LimitRules(DayRule(60, 8 * 60, 20 * 60), DayRule(120))

    private fun usage(at: LocalDateTime, used: Long = 0, free: Long = 0) = Usage(at.toLocalDate().toEpochDay(), used, free)

    @Test
    fun `dia de semana e fim de semana tem tempos proprios`() {
        assertEquals(Remaining(3600, BlockReason.TIME_OVER), TimeLimit.remaining(rules, usage(tuesday), tuesday))
        assertEquals(Remaining(7200, BlockReason.TIME_OVER), TimeLimit.remaining(rules, usage(saturday), saturday))
    }

    @Test
    fun `bloqueia quando o tempo acaba`() {
        val used = TimeLimit.watch(usage(tuesday, used = 3590), 15)
        assertEquals(Remaining(0, BlockReason.TIME_OVER), TimeLimit.remaining(rules, used, tuesday))
    }

    @Test
    fun `respeita o horario permitido`() {
        fun at(hour: Int, minute: Int) = tuesday.withHour(hour).withMinute(minute).let { TimeLimit.remaining(rules, usage(it), it) }
        assertEquals(Remaining(0, BlockReason.OUT_OF_HOURS), at(7, 59))
        assertEquals(Remaining(3600, BlockReason.TIME_OVER), at(8, 0))
        assertEquals(Remaining(600, BlockReason.OUT_OF_HOURS), at(19, 50))
        assertEquals(Remaining(0, BlockReason.OUT_OF_HOURS), at(20, 0))
    }

    @Test
    fun `sem limite e qualquer horario nunca bloqueia`() {
        val open = LimitRules(DayRule(null), DayRule(null))
        assertEquals(Remaining(null), TimeLimit.remaining(open, usage(tuesday, used = 90_000), tuesday))
    }

    @Test
    fun `tempo liberado e gasto primeiro e vale fora do horario`() {
        val night = tuesday.withHour(21)
        val freed = usage(night, used = 3600, free = 900)
        assertEquals(900L, TimeLimit.remaining(rules, freed, night).seconds)
        assertEquals(usage(night, used = 3600, free = 300), TimeLimit.watch(freed, 600))
        assertTrue(TimeLimit.remaining(rules, TimeLimit.watch(freed, 900), night).isBlocked)
    }

    @Test
    fun `zera no dia seguinte, mas nao quando o relogio volta`() {
        val today = usage(tuesday, used = 3000, free = 60)
        assertEquals(Usage(today.epochDay + 1), TimeLimit.onDay(today, today.epochDay + 1))
        assertEquals(today, TimeLimit.onDay(today, today.epochDay))
        assertEquals(today, TimeLimit.onDay(today, 0))
    }

    @Test
    fun `com o relogio errado vale so o tempo do dia`() {
        val wrong = LocalDateTime.of(2020, 1, 4, 3, 0)
        assertEquals(Remaining(3000, BlockReason.TIME_OVER), TimeLimit.remaining(rules, usage(tuesday, used = 600), wrong))
    }

    @Test
    fun `avisa uma vez aos 5 minutos e uma vez no ultimo`() {
        assertNull(TimeLimit.warning(400, 301))
        assertEquals(5, TimeLimit.warning(301, 296))
        assertNull(TimeLimit.warning(296, 291))
        assertEquals(1, TimeLimit.warning(61, 56))
        assertEquals(1, TimeLimit.warning(400, 30))
        assertNull(TimeLimit.warning(5, 0))
        assertNull(TimeLimit.warning(400, null))
        assertEquals(5, TimeLimit.warning(null, 200))
    }

    @Test
    fun `regra vinda do celular precisa ser possivel nas telas`() {
        assertTrue(DayRule(null).isValid)
        assertTrue(DayRule(90, 8 * 60, 20 * 60 + 30).isValid)
        listOf(DayRule(0), DayRule(20), DayRule(13 * 60), DayRule(60, 600, 600), DayRule(60, -30, 600), DayRule(60, 0, 1470), DayRule(60, 10, 600))
            .forEach { assertFalse("$it", it.isValid) }
    }

    @Test
    fun `senha confere sem ficar guardada`() {
        val sealed = Pin.seal("4821")
        assertTrue(Pin.matches("4821", sealed))
        assertFalse(Pin.matches("4822", sealed))
        assertNotEquals(sealed, Pin.seal("4821"))
    }

    @Test
    fun `cinco senhas erradas obrigam a esperar`() {
        val attempts = PinAttempts()
        repeat(4) { attempts.failed(1000) }
        assertEquals(0, attempts.waitSeconds(1000))
        attempts.failed(1000)
        assertEquals(60, attempts.waitSeconds(1000))
        assertEquals(0, attempts.waitSeconds(61_000))
        attempts.failed(61_000)
        assertEquals(60, attempts.waitSeconds(61_000))
        attempts.succeeded()
        assertEquals(0, attempts.waitSeconds(61_000))
    }
}
