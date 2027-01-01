package br.pascoalltech.financecontrol.domain

import java.time.LocalDate

enum class BudgetStatus(val rotulo: String) {
    DENTRO("Dentro do orçamento"),
    ATENCAO("Atenção aos gastos"),
    PROXIMO("Próximo do limite"),
    ULTRAPASSADO("Orçamento ultrapassado")
}

data class BudgetInput(
    val today: LocalDate,
    val budget: Long,
    /** Despesas pagas no mês antes de hoje. */
    val spentBeforeToday: Long,
    /** Despesas pagas hoje. */
    val spentToday: Long,
    /** Despesas pendentes ou previstas no mês, ainda não pagas. */
    val committed: Long,
    /** Modo economia: quanto guardar do orçamento neste mês. */
    val savingsGoal: Long = 0,
    /** Saldo atual menos reserva protegida; se informado, o limite não passa do dinheiro que existe. */
    val availableCash: Long? = null,
    /** Teto diário manual (0 = sem teto). */
    val manualDailyCap: Long = 0,
)

data class BudgetResult(
    val daysLeft: Int,
    val spent: Long,
    val committed: Long,
    val remaining: Long,
    val usedPct: Double,
    val dailyLimit: Long,
    val todayLeft: Long,
    val dailyFromTomorrow: Long,
    val status: BudgetStatus,
    val limitedByCash: Boolean,
)

object BudgetCalc {
    val ALERT_LEVELS = listOf(50, 70, 85, 100)

    /** Dias que faltam para fechar o mês, contando hoje. */
    fun daysLeftInclToday(d: LocalDate): Int = d.lengthOfMonth() - d.dayOfMonth + 1

    fun compute(i: BudgetInput): BudgetResult {
        val days = daysLeftInclToday(i.today)
        val spent = i.spentBeforeToday + i.spentToday
        val usable = i.budget - i.savingsGoal
        val remaining = usable - spent - i.committed
        var pool = usable - i.spentBeforeToday - i.committed
        var limitedByCash = false
        if (i.availableCash != null) {
            val cashPool = i.availableCash + i.spentToday - i.committed
            if (cashPool < pool) {
                pool = cashPool
                limitedByCash = true
            }
        }
        var daily = if (pool <= 0) 0L else pool / days
        if (i.manualDailyCap > 0 && daily > i.manualDailyCap) daily = i.manualDailyCap
        val todayLeft = daily - i.spentToday
        val afterToday = pool - i.spentToday
        var fromTomorrow = if (days <= 1 || afterToday <= 0) 0L else afterToday / (days - 1)
        if (i.manualDailyCap > 0 && fromTomorrow > i.manualDailyCap) fromTomorrow = i.manualDailyCap
        val used = Money.pct(spent + i.committed, i.budget)
        return BudgetResult(
            daysLeft = days,
            spent = spent,
            committed = i.committed,
            remaining = remaining,
            usedPct = used,
            dailyLimit = daily,
            todayLeft = todayLeft,
            dailyFromTomorrow = fromTomorrow,
            status = status(spent + i.committed, i.budget),
            limitedByCash = limitedByCash,
        )
    }

    fun status(usedTotal: Long, budget: Long): BudgetStatus {
        if (budget <= 0) return BudgetStatus.DENTRO
        val pct = Money.pct(usedTotal, budget)
        return when {
            usedTotal > budget -> BudgetStatus.ULTRAPASSADO
            pct >= 85.0 -> BudgetStatus.PROXIMO
            pct >= 70.0 -> BudgetStatus.ATENCAO
            else -> BudgetStatus.DENTRO
        }
    }

    /** Maior nível de alerta atingido (0, 50, 70, 85 ou 100). */
    fun alertLevel(used: Long, budget: Long): Int {
        if (budget <= 0) return 0
        val pct = Money.pct(used, budget)
        return ALERT_LEVELS.lastOrNull { pct >= it } ?: 0
    }
}
