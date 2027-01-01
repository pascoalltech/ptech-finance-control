package br.pascoalltech.financecontrol.domain

import java.time.LocalDate

object Recurrence {
    /** Datas das ocorrências. plusMonths trata meses de 28, 29, 30 e 31 dias (31/01 -> 28 ou 29/02). */
    fun dates(start: LocalDate, rec: Recorrencia, count: Int): List<LocalDate> {
        val n = count.coerceIn(1, 120)
        return when (rec) {
            Recorrencia.UNICA -> listOf(start)
            Recorrencia.SEMANAL -> List(n) { start.plusWeeks(it.toLong()) }
            Recorrencia.MENSAL -> List(n) { start.plusMonths(it.toLong()) }
        }
    }

    fun installmentDates(start: LocalDate, n: Int): List<LocalDate> = List(n.coerceIn(1, 120)) { start.plusMonths(it.toLong()) }
}
