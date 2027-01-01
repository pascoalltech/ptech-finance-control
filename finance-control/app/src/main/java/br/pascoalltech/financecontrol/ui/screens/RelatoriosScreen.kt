package br.pascoalltech.financecontrol.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Exportar
import br.pascoalltech.financecontrol.data.Relatorio
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.BarraValor
import br.pascoalltech.financecontrol.ui.components.BarrasAgrupadas
import br.pascoalltech.financecontrol.ui.components.Chips
import br.pascoalltech.financecontrol.ui.components.FMT_CURTA
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Linhas
import br.pascoalltech.financecontrol.ui.components.Lista
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.Serie
import br.pascoalltech.financecontrol.ui.components.br
import br.pascoalltech.financecontrol.ui.components.curto
import br.pascoalltech.financecontrol.ui.components.nome
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class Periodo(val rotulo: String) { DIA("Dia"), SEMANA("Semana"), MES("Mês"), ANO("Ano") }

data class Intervalo(val ini: LocalDate, val fim: LocalDate, val nome: String)

fun intervalo(p: Periodo, ref: LocalDate): Intervalo = when (p) {
    Periodo.DIA -> Intervalo(ref, ref, ref.br())
    Periodo.SEMANA -> {
        val i = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        Intervalo(i, i.plusDays(6), "${i.format(FMT_CURTA)} a ${i.plusDays(6).format(FMT_CURTA)}")
    }
    Periodo.MES -> YearMonth.from(ref).let { Intervalo(it.atDay(1), it.atEndOfMonth(), it.nome()) }
    Periodo.ANO -> Intervalo(ref.withDayOfYear(1), ref.withDayOfYear(ref.lengthOfYear()), "${ref.year}")
}

fun mover(p: Periodo, ref: LocalDate, n: Long): LocalDate = when (p) {
    Periodo.DIA -> ref.plusDays(n)
    Periodo.SEMANA -> ref.plusWeeks(n)
    Periodo.MES -> ref.plusMonths(n)
    Periodo.ANO -> ref.plusYears(n)
}

@Composable
fun RelatoriosScreen(snap: Snapshot, vm: MainViewModel) {
    val fin = LocalFin.current
    val ctx = LocalContext.current
    var periodo by remember { mutableStateOf(Periodo.MES) }
    var ref by remember { mutableStateOf(LocalDate.now()) }
    var categoria by remember { mutableStateOf("Todas") }
    val f = remember(snap) { Fin(snap) }
    val iv = intervalo(periodo, ref)
    val ivAnt = intervalo(periodo, mover(periodo, ref, -1))
    fun filtrar(i: Intervalo) = f.entre(i.ini, i.fim).filter { categoria == "Todas" || it.categoria == categoria }
    val lista = filtrar(iv)
    val anterior = filtrar(ivAnt)
    val rec = lista.filter { it.tipo == TipoLanc.RECEITA && it.realizado }.sumOf { it.valor }
    val des = lista.filter { it.tipo == TipoLanc.DESPESA && it.realizado }.sumOf { it.valor }
    val pend = lista.filter { it.tipo == TipoLanc.DESPESA && !it.realizado }.sumOf { it.valor }
    val aRec = lista.filter { it.tipo == TipoLanc.RECEITA && !it.realizado }.sumOf { it.valor }
    val desAnt = anterior.filter { it.tipo == TipoLanc.DESPESA && it.realizado }.sumOf { it.valor }
    val recAnt = anterior.filter { it.tipo == TipoLanc.RECEITA && it.realizado }.sumOf { it.valor }
    val porCat = f.gastosPorCategoria(lista)

    fun relatorio(): Relatorio {
        val tot = f.investTotal()
        return Relatorio(
            titulo = "Relatório ${periodo.rotulo.lowercase()}" + if (categoria != "Todas") " · $categoria" else "",
            periodo = iv.nome,
            lancamentos = lista,
            resumo = listOf(
                "Receitas recebidas" to rec, "Receitas a receber" to aRec, "Despesas pagas" to des, "Despesas pendentes/previstas" to pend,
                "Resultado (recebido − pago)" to rec - des, "Saldo atual em conta" to f.saldo, "Total aportado em investimentos" to tot.aportado,
                "Valor atual dos investimentos" to tot.atual, "Patrimônio atual" to f.patrimonio(f.mesAtual),
            ),
            porCategoria = porCat,
            investimentos = snap.invs.map {
                val r = f.resumoInvest(it)
                listOf(it.nome, it.tipo, Money.format(r.aportado), Money.format(r.atual), Money.formatSigned(r.lucroBruto), Money.formatPct(r.rentabilidadePct, 2))
            },
        )
    }

    val salvarPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { Exportar.pdf(it, relatorio()) }
        }.onSuccess { vm.aviso("PDF salvo") }.onFailure { vm.aviso("Não foi possível salvar o PDF") }
    }
    val salvarXlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { Exportar.xlsx(it, relatorio()) }
        }.onSuccess { vm.aviso("Planilha Excel salva") }.onFailure { vm.aviso("Não foi possível salvar a planilha") }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Relatórios", style = MaterialTheme.typography.headlineSmall) }
        item { Chips(Periodo.entries, periodo, { it.rotulo }) { periodo = it } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { ref = mover(periodo, ref, -1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Anterior") }
                Text(iv.nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { ref = mover(periodo, ref, 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo") }
            }
        }
        item {
            val nomes = listOf("Todas") + snap.cats.map { it.nome }.distinct()
            Lista("Categoria", categoria, nomes, { categoria = it })
        }
        item {
            Secao("Resumo do período") {
                LinhaValor("Receitas recebidas", Money.format(rec), fin.verde)
                if (aRec > 0) LinhaValor("A receber", Money.format(aRec), fin.azul)
                LinhaValor("Despesas pagas", Money.format(des), fin.vermelho)
                if (pend > 0) LinhaValor("Pendentes/previstas", Money.format(pend), fin.ambar)
                LinhaValor("Resultado", Money.formatSigned(rec - des), if (rec >= des) fin.verde else fin.vermelho, destaque = true)
                Spacer(Modifier.height(6.dp))
                if (desAnt > 0) {
                    val d = Money.pct(des - desAnt, desAnt)
                    Text(
                        "Despesas ${if (d >= 0) "subiram" else "caíram"} ${Money.formatPct(kotlin.math.abs(d), 0)} em relação a ${ivAnt.nome}.",
                        color = if (d >= 0) fin.ambar else fin.verde, style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (recAnt > 0) {
                    val d = Money.pct(rec - recAnt, recAnt)
                    val txt = if (kotlin.math.abs(d) < 0.5) "Receitas iguais às do período anterior."
                    else "Receitas ${if (d >= 0) "subiram" else "caíram"} ${Money.formatPct(kotlin.math.abs(d), 0)} em relação ao período anterior."
                    Text(txt, color = fin.texto2, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (periodo != Periodo.DIA) item {
            val (rot, rs, ds) = remember(snap, periodo, iv, categoria) {
                when (periodo) {
                    Periodo.ANO -> {
                        val meses = (1..12).map { YearMonth.of(iv.ini.year, it) }
                        Triple(meses.map { it.curto().take(1) }, meses.map { m -> lista.filter { it.realizado && it.tipo == TipoLanc.RECEITA && YearMonth.from(it.dia) == m }.sumOf { it.valor } },
                            meses.map { m -> lista.filter { it.realizado && it.tipo == TipoLanc.DESPESA && YearMonth.from(it.dia) == m }.sumOf { it.valor } })
                    }
                    else -> {
                        val dias = generateSequence(iv.ini) { it.plusDays(1) }.takeWhile { !it.isAfter(iv.fim) }.toList()
                        Triple(dias.map { if (periodo == Periodo.SEMANA) it.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Money.BR).take(3) else if (it.dayOfMonth == 1 || it.dayOfMonth % 5 == 0) "${it.dayOfMonth}" else "" },
                            dias.map { d -> lista.filter { it.realizado && it.tipo == TipoLanc.RECEITA && it.dia == d }.sumOf { it.valor } },
                            dias.map { d -> lista.filter { it.realizado && it.tipo == TipoLanc.DESPESA && it.dia == d }.sumOf { it.valor } })
                    }
                }
            }
            Secao(if (periodo == Periodo.ANO) "Mês a mês" else "Dia a dia") {
                BarrasAgrupadas(rot, listOf(Serie("Receitas", fin.verde, rs), Serie("Despesas", fin.vermelho, ds)))
            }
        }
        item {
            Secao("Despesas por categoria") {
                if (porCat.isEmpty()) Text("Sem despesas no período.", color = fin.texto2)
                val max = porCat.maxOfOrNull { it.second } ?: 1
                porCat.forEachIndexed { i, (n, v) -> BarraValor(n, v, max, fin.paleta[i % fin.paleta.size], detalhe = Money.format(v) + " · " + Money.formatPct(v * 100.0 / porCat.sumOf { it.second }.coerceAtLeast(1), 0)) }
            }
        }
        item {
            val serie = remember(snap) { f.serie(12) }
            Secao("Comparação entre meses") {
                BarrasAgrupadas(serie.map { it.mes.curto().take(3) }, listOf(Serie("Receitas", fin.verde, serie.map { it.receitas }), Serie("Despesas", fin.vermelho, serie.map { it.despesas })))
                Spacer(Modifier.height(8.dp))
                val media = serie.filter { it.despesas > 0 }.let { l -> if (l.isEmpty()) 0 else l.sumOf { it.despesas } / l.size }
                LinhaValor("Gasto médio mensal", Money.format(media))
                serie.filter { it.despesas > 0 }.maxByOrNull { it.despesas }?.let { LinhaValor("Mês de maior gasto", it.mes.nome() + " · " + Money.format(it.despesas), fin.vermelho) }
            }
        }
        item {
            val meses = remember(snap) { (11 downTo 0).map { f.mesAtual.minusMonths(it.toLong()) } }
            val pat = remember(snap) { meses.map { f.patrimonio(it) } }
            val inv = remember(snap) { meses.map { f.investTotal(f.fimDoMes(it)) } }
            Secao("Evolução do patrimônio e dos investimentos") {
                Linhas(meses.map { it.curto() }, listOf(Serie("Patrimônio", fin.verde, pat), Serie("Investimentos", fin.azul, inv.map { it.atual }), Serie("Aportado", fin.texto2, inv.map { it.aportado })))
            }
        }
        item {
            Secao("Projeção financeira") {
                LinhaValor("Saldo previsto no fim do mês", Money.format(f.previsaoFimMes()))
                LinhaValor("Resultado médio mensal", Money.formatSigned(f.resultadoMedio()))
                listOf(3, 6, 12).forEach { LinhaValor("Saldo em $it meses", Money.format(f.saldoFuturo(it))) }
                Text("Estimativas com base no histórico. Não são garantia.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
        }
        item {
            Secao("Exportar este relatório") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { salvarPdf.launch("relatorio-${iv.ini}.pdf") }, Modifier.weight(1f)) { Text("PDF") }
                    OutlinedButton(onClick = { salvarXlsx.launch("relatorio-${iv.ini}.xlsx") }, Modifier.weight(1f)) { Text("Excel") }
                }
                Text("Inclui resumo, categorias, investimentos e todos os lançamentos do período.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

