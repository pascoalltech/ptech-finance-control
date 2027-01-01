package br.pascoalltech.financecontrol.domain

object Forecast {
    /** Saldo estimado no fim do mês: saldo + a receber − a pagar − gasto variável médio nos dias que faltam. */
    fun monthEnd(saldo: Long, aReceber: Long, aPagar: Long, mediaDiariaVariavel: Long, diasDepoisDeHoje: Int): Long =
        saldo + aReceber - aPagar - mediaDiariaVariavel * diasDepoisDeHoje

    /** Saldo futuro supondo que o resultado médio mensal continue igual. */
    fun future(saldo: Long, resultadoMensalMedio: Long, meses: Int): Long = saldo + resultadoMensalMedio * meses
}
