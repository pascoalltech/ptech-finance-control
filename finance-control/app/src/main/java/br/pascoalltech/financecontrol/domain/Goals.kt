package br.pascoalltech.financecontrol.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max

data class GoalStatus(
    val pct: Double,
    val falta: Long,
    val mesesRestantes: Int?,
    val mensalNecessario: Long?,
    val previsaoConclusao: LocalDate?,
    val concluida: Boolean,
    val atrasada: Boolean,
)

object GoalCalc {
    fun mesesEntre(de: LocalDate, ate: LocalDate): Double = ChronoUnit.DAYS.between(de, ate) / InvestCalc.DIAS_MES

    fun compute(alvo: Long, acumulado: Long, prazo: LocalDate?, criada: LocalDate, hoje: LocalDate): GoalStatus {
        val falta = max(0L, alvo - acumulado)
        val pct = if (alvo <= 0) 0.0 else (acumulado.toDouble() / alvo * 100.0).coerceAtMost(100.0)
        if (falta == 0L) return GoalStatus(pct, 0, 0, 0, hoje, true, false)
        val meses = prazo?.let { max(1, ceil(mesesEntre(hoje, it)).toInt()) }
        val mensal = meses?.let { (falta + it - 1) / it }
        val decorridos = max(1.0, mesesEntre(criada, hoje))
        val ritmo = acumulado / decorridos
        val previsao = if (ritmo > 0) hoje.plusMonths(ceil(falta / ritmo).toLong()) else null
        val atrasada = prazo != null && (prazo.isBefore(hoje) || previsao == null || previsao.isAfter(prazo))
        return GoalStatus(pct, falta, meses, mensal, previsao, false, atrasada)
    }
}
