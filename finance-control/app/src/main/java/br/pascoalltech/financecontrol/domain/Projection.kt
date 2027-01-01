package br.pascoalltech.financecontrol.domain

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.pow

data class ProjectionInput(
    val initial: BigDecimal,
    val monthly: BigDecimal,
    /** Taxa em %, por mês ou por ano. */
    val ratePct: Double,
    val period: PeriodoTaxa,
    val months: Int,
    val contribAtStart: Boolean = false,
    /** Custos anuais em % (taxa de administração, custódia). */
    val annualCostPct: Double = 0.0,
    /** Imposto sobre o rendimento, em %. */
    val taxPct: Double = 0.0,
)

data class ProjectionPoint(val month: Int, val invested: BigDecimal, val total: BigDecimal)

data class ProjectionResult(
    val points: List<ProjectionPoint>,
    val invested: BigDecimal,
    val grossTotal: BigDecimal,
    val grossGain: BigDecimal,
    val tax: BigDecimal,
    val netTotal: BigDecimal,
)

enum class Cenario(val rotulo: String, val fator: Double) {
    CONSERVADOR("Conservador", 0.7),
    MODERADO("Moderado", 1.0),
    OTIMISTA("Otimista", 1.3)
}

object ProjectionCalc {
    private val MC = MathContext.DECIMAL64
    val HORIZONTES = listOf(6, 12, 24, 36, 60)

    fun monthlyRate(ratePct: Double, period: PeriodoTaxa, annualCostPct: Double = 0.0): Double {
        val r = ratePct / 100.0
        val gross = if (period == PeriodoTaxa.MES) r else (1 + r).pow(1.0 / 12.0) - 1
        if (annualCostPct <= 0.0) return gross
        val cost = (1 + annualCostPct / 100.0).pow(1.0 / 12.0) - 1
        return (1 + gross) / (1 + cost) - 1
    }

    fun project(i: ProjectionInput): ProjectionResult {
        val rate = BigDecimal(monthlyRate(i.ratePct, i.period, i.annualCostPct), MC)
        val factor = BigDecimal.ONE.add(rate, MC)
        var balance = i.initial
        var invested = i.initial
        val pts = ArrayList<ProjectionPoint>(i.months + 1)
        pts.add(ProjectionPoint(0, invested, balance))
        for (m in 1..i.months) {
            if (i.contribAtStart) balance = balance.add(i.monthly, MC)
            balance = balance.multiply(factor, MC)
            if (!i.contribAtStart) balance = balance.add(i.monthly, MC)
            invested = invested.add(i.monthly, MC)
            pts.add(ProjectionPoint(m, invested, balance))
        }
        val gain = balance.subtract(invested, MC)
        val tax = if (gain.signum() > 0) gain.multiply(BigDecimal(i.taxPct / 100.0, MC), MC) else BigDecimal.ZERO
        return ProjectionResult(pts, invested, balance, gain, tax, balance.subtract(tax, MC))
    }

    fun scenario(i: ProjectionInput, c: Cenario): ProjectionResult = project(i.copy(ratePct = i.ratePct * c.fator))
}
