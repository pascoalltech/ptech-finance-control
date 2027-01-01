package br.pascoalltech.financecontrol.ui

import br.pascoalltech.financecontrol.data.Aporte
import br.pascoalltech.financecontrol.data.Categoria
import br.pascoalltech.financecontrol.data.Config
import br.pascoalltech.financecontrol.data.HistoricoInvest
import br.pascoalltech.financecontrol.data.Investimento
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.data.Meta
import br.pascoalltech.financecontrol.data.Orcamento
import br.pascoalltech.financecontrol.domain.AnaliseCompra
import br.pascoalltech.financecontrol.domain.BudgetCalc
import br.pascoalltech.financecontrol.domain.BudgetInput
import br.pascoalltech.financecontrol.domain.BudgetResult
import br.pascoalltech.financecontrol.domain.CompraCalc
import br.pascoalltech.financecontrol.domain.Forecast
import br.pascoalltech.financecontrol.domain.InvestCalc
import br.pascoalltech.financecontrol.domain.InvestSummary
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.Movimento
import br.pascoalltech.financecontrol.domain.RaioX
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

enum class Tom { RUIM, ATENCAO, BOM, INFO }

/** Aviso da tela inicial; rota é a tela que resolve. */
data class Dica(val tom: Tom, val titulo: String, val texto: String, val rota: String)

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

    // Contas
    /** Pendentes e previstos atrasados ou que vencem nos próximos dias. */
    fun contas(tipo: TipoLanc, dias: Long = 30): List<Lancamento> =
        s.lancs.filter { !it.realizado && it.tipo == tipo && !it.dia.isAfter(hoje.plusDays(dias)) }.sortedBy { it.data }

    /** Despesas que se repetem, uma por série (ou por descrição, se lançadas à mão), com o custo mensal. */
    fun fixas(): List<Pair<Lancamento, Long>> =
        s.lancs.filter {
            it.tipo == TipoLanc.DESPESA && it.totalParcelas == 0 && (it.recorrencia != Recorrencia.UNICA || it.categoria == "Assinaturas") &&
                it.dia.isAfter(hoje.minusDays(45)) && !it.dia.isAfter(hoje.plusDays(45))
        }.groupBy { it.grupo ?: it.descricao.trim().lowercase() }.values.let { series ->
            // Série encerrada e recriada com outro valor: vale só a que continua.
            val ativas = series.filter { l -> l.any { !it.dia.isBefore(hoje) } }.map { it.first().descricao.trim().lowercase() }.toSet()
            series.filter { l -> l.any { !it.dia.isBefore(hoje) } || l.first().descricao.trim().lowercase() !in ativas }
        }.map { l ->
            val u = l.minBy { kotlin.math.abs(it.data - hoje.toEpochDay()) }
            u to if (u.recorrencia == Recorrencia.SEMANAL) u.valor * 52 / 12 else u.valor
        }.sortedByDescending { it.second }

    private val mesesFechados: List<YearMonth> by lazy { (1..3).map { mesAtual.minusMonths(it.toLong()) }.filter { m -> doMes(m).any { it.realizado } } }

    /** O maior entre a renda lançada no mês (recebida ou não) e a média dos últimos meses: no começo do mês ela ainda está incompleta. */
    fun renda(): Long {
        val mes = doMes(mesAtual).filter { it.tipo == TipoLanc.RECEITA }.sumOf { it.valor }
        val media = if (mesesFechados.isEmpty()) 0 else mesesFechados.sumOf { resumo(it).receitas } / mesesFechados.size
        return maxOf(mes, media)
    }

    fun raioX(): RaioX {
        val ess = s.cfg.essenciaisAtuais
        val (e, o) = doMes(mesAtual).filter { it.tipo == TipoLanc.DESPESA }.partition { it.categoria in ess }
        return RaioX(renda(), e.sumOf { it.valor }, o.sumOf { it.valor }, resumo(mesAtual).aportes)
    }

    /** Custo essencial médio dos últimos meses fechados (ou do mês atual, se não houver histórico). */
    fun custoEssencial(): Long {
        val ess = s.cfg.essenciaisAtuais
        fun de(m: YearMonth) = doMes(m).filter { it.tipo == TipoLanc.DESPESA && it.categoria in ess }.sumOf { it.valor }
        return if (mesesFechados.isEmpty()) de(mesAtual) else mesesFechados.sumOf { de(it) } / mesesFechados.size
    }

    fun analisarCompra(valor: Long, parcelas: Int): AnaliseCompra {
        val aPagar = contas(TipoLanc.DESPESA, (hoje.lengthOfMonth() - hoje.dayOfMonth).toLong()).sumOf { it.valor }
        val sobra = if (mesesFechados.isEmpty()) renda() - aPagar - resumo(mesAtual).despesas else resultadoMedio()
        return CompraCalc.analisar(valor, parcelas, saldoLivre, aPagar, sobra, if (orcamento(mesAtual) > 0) budget().remaining else null, renda())
    }

    /** Avisos do dia, do mais urgente para o menos. */
    fun dicas(): List<Dica> = buildList {
        val atrasadas = contas(TipoLanc.DESPESA, -1)
        if (atrasadas.isNotEmpty()) add(Dica(Tom.RUIM, "${if (atrasadas.size == 1) "1 conta atrasada" else "${atrasadas.size} contas atrasadas"}: ${Money.format(atrasadas.sumOf { it.valor })}", "Se já pagou, marque como paga.", "contas"))
        val semana = contas(TipoLanc.DESPESA, 7).sumOf { it.valor }
        if (semana > saldo) add(Dica(Tom.RUIM, "O saldo não cobre as contas dos próximos 7 dias", "Faltam ${Money.format(semana - saldo)}.", "contas"))
        usoCategorias(mesAtual).filter { it.excedido }.forEach { add(Dica(Tom.RUIM, "${it.nome} passou do limite", "${Money.format(it.gasto)} de ${Money.format(it.limite)}.", "gastos")) }
        if (mesesFechados.isNotEmpty()) {
            val agora = gastosPorCategoria(doMes(mesAtual).filter { it.realizado })
            agora.forEach { (c, v) ->
                val media = mesesFechados.sumOf { m -> doMes(m).filter { it.realizado && it.tipo == TipoLanc.DESPESA && it.categoria == c }.sumOf { it.valor } } / mesesFechados.size
                if (media > 0 && v - media >= 50_00 && v * 10 >= media * 13) add(Dica(Tom.ATENCAO, "$c está ${Money.formatPct(Money.pct(v - media, media), 0)} acima da média", "${Money.format(v)} no mês; a média é ${Money.format(media)}.", "gastos"))
            }
            val ant = resumo(mesAtual.minusMonths(1))
            if (ant.receitas > 0) {
                val guardou = Money.pct(ant.receitas - ant.despesas, ant.receitas)
                if (guardou >= 20) add(Dica(Tom.BOM, "Mês passado sobraram ${Money.formatPct(guardou, 0)} da renda", "Acima dos 20% do método 50-30-20.", "raiox"))
                else if (guardou < 0) add(Dica(Tom.ATENCAO, "Mês passado você gastou mais do que ganhou", "Veja onde cortar no Raio-X.", "raiox"))
            }
        }
        val custo = custoEssencial()
        if (custo > 0 && s.cfg.reserva < custo * 3) add(Dica(Tom.ATENCAO, "Sua reserva cobre ${meses(s.cfg.reserva, custo)}", "O recomendado é de 3 a 6 meses de gastos essenciais.", "reserva"))
        val fix = fixas().sumOf { it.second }
        if (fix > 0) add(Dica(Tom.INFO, "Gastos fixos somam ${Money.format(fix * 12)} por ano", "${Money.format(fix)} por mês. Veja o que dá para cortar.", "fixas"))
    }

    fun meses(valor: Long, custo: Long): String = if (custo <= 0) "—" else String.format(Money.BR, "%.1f", valor.toDouble() / custo).removeSuffix(",0").let { it + if (it == "1") " mês" else " meses" }

    fun temDemo(): Boolean = s.lancs.any { it.demo } || s.invs.any { it.demo } || s.metas.any { it.demo }

    val vazio: Boolean get() = s.lancs.isEmpty() && s.invs.isEmpty() && s.metas.isEmpty()
}
