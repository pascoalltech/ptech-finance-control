package br.pascoalltech.financecontrol.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow
import kotlin.math.roundToLong

/** Aporte (valor positivo) ou resgate (valor negativo). */
data class Movimento(val valor: Long, val data: LocalDate)

data class InvestSummary(
    /** Dinheiro colocado (aportes menos resgates): não é lucro. */
    val aportado: Long,
    val atual: Long,
    val lucroBruto: Long,
    val lucroLiquido: Long,
    val rentabilidadePct: Double,
    /** true quando o valor atual é uma estimativa pela taxa, não um valor informado. */
    val estimado: Boolean,
)

object InvestCalc {
    const val DIAS_MES = 30.436875

    fun estimate(movs: List<Movimento>, ratePct: Double, period: PeriodoTaxa, ate: LocalDate): Long {
        val i = ProjectionCalc.monthlyRate(ratePct, period)
        return movs.filter { !it.data.isAfter(ate) }.sumOf { m ->
            val meses = ChronoUnit.DAYS.between(m.data, ate) / DIAS_MES
            (m.valor * (1 + i).pow(meses)).roundToLong()
        }
    }

    /**
     * valorInformado: último valor atual informado pelo usuário (com a data). Aportes depois dessa data são somados.
     */
    fun summary(
        movs: List<Movimento>,
        ratePct: Double,
        period: PeriodoTaxa,
        taxPct: Double,
        valorInformado: Long?,
        dataInformada: LocalDate?,
        hoje: LocalDate,
    ): InvestSummary {
        val validos = movs.filter { !it.data.isAfter(hoje) }
        val aportado = validos.sumOf { it.valor }
        val atual: Long
        val estimado: Boolean
        if (valorInformado != null && dataInformada != null) {
            atual = valorInformado + validos.filter { it.data.isAfter(dataInformada) }.sumOf { it.valor }
            estimado = false
        } else if (ratePct > 0.0) {
            atual = estimate(validos, ratePct, period, hoje)
            estimado = true
        } else {
            atual = aportado
            estimado = false
        }
        val bruto = atual - aportado
        val liquido = if (bruto > 0) bruto - (bruto * taxPct / 100.0).roundToLong() else bruto
        return InvestSummary(aportado, atual, bruto, liquido, Money.pct(bruto, aportado), estimado)
    }

    /** Alíquota regressiva de IR para renda fixa conforme dias aplicados. */
    fun irRegressivo(dias: Long): Double = when {
        dias <= 180 -> 22.5
        dias <= 360 -> 20.0
        dias <= 720 -> 17.5
        else -> 15.0
    }
}
