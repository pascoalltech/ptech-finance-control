package br.pascoalltech.financecontrol.ui

import br.pascoalltech.financecontrol.data.Aporte
import br.pascoalltech.financecontrol.data.Categoria
import br.pascoalltech.financecontrol.data.Config
import br.pascoalltech.financecontrol.data.HistoricoInvest
import br.pascoalltech.financecontrol.data.Investimento
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.data.Meta
import br.pascoalltech.financecontrol.data.Orcamento
import br.pascoalltech.financecontrol.domain.BudgetCalc
import br.pascoalltech.financecontrol.domain.BudgetInput
import br.pascoalltech.financecontrol.domain.BudgetResult
import br.pascoalltech.financecontrol.domain.Forecast
import br.pascoalltech.financecontrol.domain.InvestCalc
import br.pascoalltech.financecontrol.domain.InvestSummary
import br.pascoalltech.financecontrol.domain.Movimento
import br.pascoalltech.financecontrol.domain.Recorrencia
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.TipoRendimento
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class Snapshot(
    val lancs: List<Lancamento> = emptyList(),
    val cats: List<Categoria> = emptyList(),
    val orcs: List<Orcamento> = emptyList(),
    val invs: List<Investimento> = emptyList(),
    val aportes: List<Aporte> = emptyList(),
    val hist: List<HistoricoInvest> = emptyList(),
    val metas: List<Meta> = emptyList(),
    val cfg: Config = Config(),
    val carregado: Boolean = false,
)

data class MesResumo(val mes: YearMonth, val receitas: Long, val despesas: Long, val aportes: Long) {
    val resultado: Long get() = receitas - despesas - aportes
}

data class CategoriaUso(val nome: String, val gasto: Long, val limite: Long) {
    val excedido: Boolean get() = limite > 0 && gasto > limite
}

data class InvestTotal(val aportado: Long, val atual: Long, val lucroBruto: Long, val lucroLiquido: Long, val rentPct: Double, val temEstimativa: Boolean)

fun mesKey(ym: YearMonth) = ym.year * 100 + ym.monthValue

/** Todos os cálculos a partir dos dados salvos. A interface só lê os resultados. */
class Fin(val s: Snapshot, val hoje: LocalDate = LocalDate.now()) {
    val mesAtual: YearMonth = YearMonth.from(hoje)

    fun orcamento(ym: YearMonth): Long =
        s.orcs.firstOrNull { it.mes == mesKey(ym) }?.valor ?: s.orcs.firstOrNull { it.mes == 0 }?.valor ?: 0L

    fun orcamentoProprio(ym: YearMonth): Boolean = s.orcs.any { it.mes == mesKey(ym) }

    fun doMes(ym: YearMonth): List<Lancamento> = s.lancs.filter { YearMonth.from(it.dia) == ym }

    fun entre(ini: LocalDate, fim: LocalDate): List<Lancamento> =
        s.lancs.filter { !it.dia.isBefore(ini) && !it.dia.isAfter(fim) }

    private fun aportesSaldoAte(d: LocalDate) = s.aportes.filter { it.debitaSaldo && !LocalDate.ofEpochDay(it.data).isAfter(d) }.sumOf { it.valor }

    /** Dinheiro em conta: só o que já foi recebido/pago. Receitas previstas não entram. */
    fun saldoAte(d: LocalDate): Long {
        val rec = s.lancs.filter { it.realizado && it.tipo == TipoLanc.RECEITA && !it.dia.isAfter(d) }.sumOf { it.valor }
        val des = s.lancs.filter { it.realizado && it.tipo == TipoLanc.DESPESA && !it.dia.isAfter(d) }.sumOf { it.valor }
        return s.cfg.saldoInicial + rec - des - aportesSaldoAte(d)
    }

    val saldo: Long by lazy {
        val rec = s.lancs.filter { it.realizado && it.tipo == TipoLanc.RECEITA }.sumOf { it.valor }
        val des = s.lancs.filter { it.realizado && it.tipo == TipoLanc.DESPESA }.sumOf { it.valor }
        s.cfg.saldoInicial + rec - des - aportesSaldoAte(hoje)
    }

    val saldoLivre: Long get() = saldo - s.cfg.reserva

    fun resumo(ym: YearMonth): MesResumo {
        val l = doMes(ym).filter { it.realizado }
        val ap = s.aportes.filter { it.valor > 0 && YearMonth.from(LocalDate.ofEpochDay(it.data)) == ym }.sumOf { it.valor }
        return MesResumo(ym, l.filter { it.tipo == TipoLanc.RECEITA }.sumOf { it.valor }, l.filter { it.tipo == TipoLanc.DESPESA }.sumOf { it.valor }, ap)
    }

    fun serie(meses: Int, ate: YearMonth = mesAtual): List<MesResumo> = (meses - 1 downTo 0).map { resumo(ate.minusMonths(it.toLong())) }

    fun pendentes(ym: YearMonth, tipo: TipoLanc) = doMes(ym).filter { !it.realizado && it.tipo == tipo }.sumOf { it.valor }

    fun budget(): BudgetResult {
        val mes = doMes(mesAtual).filter { it.tipo == TipoLanc.DESPESA }
        val pagos = mes.filter { it.realizado }
        val hojeD = hoje.toEpochDay()
        return BudgetCalc.compute(
            BudgetInput(
                today = hoje,
                budget = orcamento(mesAtual),
                spentBeforeToday = pagos.filter { it.data != hojeD }.sumOf { it.valor },
                spentToday = pagos.filter { it.data == hojeD }.sumOf { it.valor },
                committed = mes.filter { !it.realizado }.sumOf { it.valor },
                savingsGoal = if (s.cfg.modoEconomia) s.cfg.metaEconomia else 0,
                availableCash = saldoLivre,
                manualDailyCap = s.cfg.limiteDiario,
            )
        )
    }

    fun usoCategorias(ym: YearMonth): List<CategoriaUso> {
        val gastos = doMes(ym).filter { it.tipo == TipoLanc.DESPESA }.groupBy { it.categoria }.mapValues { e -> e.value.sumOf { it.valor } }
        val limites = s.cats.filter { it.tipo == TipoLanc.DESPESA }.associate { it.nome to it.limite }
        val nomes = (gastos.keys + limites.filterValues { it > 0 }.keys).toSet()
        return nomes.map { CategoriaUso(it, gastos[it] ?: 0, limites[it] ?: 0) }.sortedByDescending { it.gasto }
    }

    val inicioSemana: LocalDate get() = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun gastoSemana(): Long = entre(inicioSemana, inicioSemana.plusDays(6)).filter { it.tipo == TipoLanc.DESPESA && it.realizado }.sumOf { it.valor }

    fun gastoHoje(): Long = s.lancs.filter { it.tipo == TipoLanc.DESPESA && it.realizado && it.data == hoje.toEpochDay() }.sumOf { it.valor }

    /** Média diária de gastos variáveis (sem contas fixas e parcelas) no mês atual. */
    fun mediaDiariaVariavel(): Long {
        val v = doMes(mesAtual).filter {
            it.tipo == TipoLanc.DESPESA && it.realizado && it.recorrencia == Recorrencia.UNICA && it.totalParcelas == 0 && !it.dia.isAfter(hoje)
        }.sumOf { it.valor }
        return v / hoje.dayOfMonth
    }

    fun mediaDiariaGastos(): Long = resumo(mesAtual).despesas / hoje.dayOfMonth

    fun previsaoFimMes(): Long = Forecast.monthEnd(
        saldo, pendentes(mesAtual, TipoLanc.RECEITA), pendentes(mesAtual, TipoLanc.DESPESA),
        mediaDiariaVariavel(), hoje.lengthOfMonth() - hoje.dayOfMonth,
    )

    /** Resultado mensal médio dos últimos 3 meses fechados (ou do mês atual, se não houver histórico). */
    fun resultadoMedio(): Long {
        val fechados = (1..3).map { resumo(mesAtual.minusMonths(it.toLong())) }.filter { it.receitas != 0L || it.despesas != 0L }
        return if (fechados.isEmpty()) resumo(mesAtual).resultado else fechados.sumOf { it.resultado } / fechados.size
    }

    fun saldoFuturo(meses: Int): Long = Forecast.future(previsaoFimMes(), resultadoMedio(), meses)

    // Investimentos
    fun movimentos(invId: Long) = s.aportes.filter { it.investimentoId == invId }.map { Movimento(it.valor, LocalDate.ofEpochDay(it.data)) }

    fun resumoInvest(inv: Investimento, ate: LocalDate = hoje): InvestSummary {
        val movs = movimentos(inv.id).filter { !it.data.isAfter(ate) }
        var valorInf: Long? = null
        var dataInf: LocalDate? = null
        if (ate == hoje && inv.valorAtual != null && inv.valorAtualData != null) {
            valorInf = inv.valorAtual
            dataInf = LocalDate.ofEpochDay(inv.valorAtualData)
        } else {
            s.hist.filter { it.investimentoId == inv.id && !LocalDate.ofEpochDay(it.data).isAfter(ate) }.maxByOrNull { it.data }?.let {
                valorInf = it.valor
                dataInf = LocalDate.ofEpochDay(it.data)
            }
        }
        val taxa = if (inv.rendimento == TipoRendimento.FIXO) inv.taxa else 0.0
        return InvestCalc.summary(movs, taxa, inv.periodoTaxa, inv.ir, valorInf, dataInf, ate)
    }

    fun investTotal(ate: LocalDate = hoje): InvestTotal {
        val r = s.invs.map { resumoInvest(it, ate) }
        val ap = r.sumOf { it.aportado }
        val at = r.sumOf { it.atual }
        val lb = r.sumOf { it.lucroBruto }
        return InvestTotal(ap, at, lb, r.sumOf { it.lucroLiquido }, if (ap == 0L) 0.0 else lb.toDouble() / ap * 100, r.any { it.estimado })
    }

    fun fimDoMes(ym: YearMonth): LocalDate = if (ym == mesAtual) hoje else ym.atEndOfMonth()

    fun patrimonio(ym: YearMonth): Long {
        val d = fimDoMes(ym)
        return saldoAte(d) + investTotal(d).atual
    }

    fun distribuicaoCarteira(): List<Pair<String, Long>> =
        s.invs.groupBy { it.tipo }.map { (t, l) -> t to l.sumOf { resumoInvest(it).atual } }.filter { it.second > 0 }.sortedByDescending { it.second }

    fun gastosPorCategoria(lista: List<Lancamento>): List<Pair<String, Long>> =
        lista.filter { it.tipo == TipoLanc.DESPESA }.groupBy { it.categoria }.map { (k, v) -> k to v.sumOf { it.valor } }.sortedByDescending { it.second }

    fun temDemo(): Boolean = s.lancs.any { it.demo } || s.invs.any { it.demo } || s.metas.any { it.demo }

    val vazio: Boolean get() = s.lancs.isEmpty() && s.invs.isEmpty() && s.metas.isEmpty()
}
