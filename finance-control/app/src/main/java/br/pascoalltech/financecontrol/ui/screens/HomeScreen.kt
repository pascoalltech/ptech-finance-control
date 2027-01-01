package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.domain.BudgetStatus
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.BarraOrcamento
import br.pascoalltech.financecontrol.ui.components.BarrasAgrupadas
import br.pascoalltech.financecontrol.ui.components.Etiqueta
import br.pascoalltech.financecontrol.ui.components.Fatia
import br.pascoalltech.financecontrol.ui.components.Indicador
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Linhas
import br.pascoalltech.financecontrol.ui.components.Rosca
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.Serie
import br.pascoalltech.financecontrol.ui.components.Vazio
import br.pascoalltech.financecontrol.ui.components.curto
import br.pascoalltech.financecontrol.ui.components.nome
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import kotlin.math.abs

@Composable
fun corStatus(s: BudgetStatus): Color {
    val f = LocalFin.current
    return when (s) {
        BudgetStatus.DENTRO -> f.verde
        BudgetStatus.ATENCAO -> f.ambar
        BudgetStatus.PROXIMO -> Color(0xFFFB923C)
        BudgetStatus.ULTRAPASSADO -> f.vermelho
    }
}

@Composable
fun HomeScreen(
    snap: Snapshot,
    onNovo: (TipoLanc) -> Unit,
    onAporte: () -> Unit,
    onConfig: () -> Unit,
    onOrcamento: () -> Unit,
    onDemo: () -> Unit,
) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    val b = remember(snap) { f.budget() }
    val inv = remember(snap) { f.investTotal() }
    val mes = f.mesAtual
    val resumo = remember(snap) { f.resumo(mes) }
    val orc = f.orcamento(mes)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ptech Finance Control", style = MaterialTheme.typography.labelLarge, color = fin.azul)
                    Text(mes.nome(), style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = onConfig) { Icon(Icons.Filled.Settings, "Configurações") }
            }
        }
        if (f.temDemo()) item { Etiqueta("Dados demonstrativos ativos — remova em Configurações", fin.ambar) }
        // Saldo
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0F2A6B))))
                    .padding(20.dp)
            ) {
                Column {
                    Text("Saldo disponível", color = Color(0xFFDCE7FF), style = MaterialTheme.typography.labelLarge)
                    Text(Money.format(f.saldo), color = Color.White, style = MaterialTheme.typography.displaySmall)
                    if (snap.cfg.reserva > 0) {
                        Text(
                            "Reserva protegida ${Money.format(snap.cfg.reserva)} · livre ${Money.format(f.saldoLivre)}",
                            color = Color(0xFFDCE7FF), style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotaoRapido("Despesa", Icons.Filled.Remove, Modifier.weight(1f)) { onNovo(TipoLanc.DESPESA) }
                        BotaoRapido("Receita", Icons.Filled.Add, Modifier.weight(1f)) { onNovo(TipoLanc.RECEITA) }
                        BotaoRapido("Aporte", Icons.Filled.Savings, Modifier.weight(1f), onAporte)
                    }
                }
            }
        }
        if (f.vazio) {
            item {
                Vazio("Comece por aqui", "Defina seu orçamento mensal e o saldo atual da conta. Depois registre receitas, despesas e investimentos.") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOrcamento) { Text("Definir orçamento") }
                        OutlinedButton(onClick = onDemo) { Text("Ver demonstração") }
                    }
                }
            }
        }
        // Limite diário
        item {
            Secao("Limite diário inteligente", acao = { Etiqueta(b.status.rotulo, corStatus(b.status)) }) {
                if (orc <= 0) {
                    Text("Defina um orçamento mensal para calcular quanto pode gastar por dia.", color = fin.texto2)
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = onOrcamento) { Text("Definir orçamento") }
                } else {
                    Text("Hoje você ainda pode gastar", style = MaterialTheme.typography.bodyMedium, color = fin.texto2)
                    Text(
                        Money.format(b.todayLeft.coerceAtLeast(0)), style = MaterialTheme.typography.displaySmall,
                        color = if (b.todayLeft > 0) fin.verde else fin.vermelho,
                    )
                    if (b.todayLeft < 0) Text("Você passou ${Money.format(abs(b.todayLeft))} do limite de hoje.", color = fin.vermelho, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    LinhaValor("Limite diário de hoje", Money.format(b.dailyLimit))
                    LinhaValor("A partir de amanhã", Money.format(b.dailyFromTomorrow) + "/dia")
                    LinhaValor("Dias até o fechamento", "${b.daysLeft} dia(s)")
                    if (snap.cfg.modoEconomia && snap.cfg.metaEconomia > 0) LinhaValor("Modo economia: guardar", Money.format(snap.cfg.metaEconomia), fin.verde)
                    if (b.limitedByCash) Text("Limite reduzido pelo saldo livre (saldo − reserva − contas pendentes).", style = MaterialTheme.typography.labelMedium, color = fin.ambar)
                    Text("Cálculo: (orçamento − gastos − contas pendentes) ÷ dias restantes.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                }
            }
        }
        // Orçamento
        if (orc > 0) item {
            Secao("Orçamento do mês", acao = { Text(Money.formatPct(b.usedPct), style = MaterialTheme.typography.titleMedium, color = corStatus(b.status)) }) {
                BarraOrcamento(b.spent, b.committed, orc)
                Spacer(Modifier.height(10.dp))
                LinhaValor("Orçamento", Money.format(orc))
                LinhaValor("Já gasto", Money.format(b.spent), fin.azul)
                LinhaValor("Contas pendentes/previstas", Money.format(b.committed), fin.ambar)
                LinhaValor("Ainda pode gastar", Money.format(b.remaining), if (b.remaining >= 0) fin.verde else fin.vermelho, destaque = true)
                if (snap.cfg.limiteSemanal > 0) {
                    val sem = f.gastoSemana()
                    LinhaValor("Semana: gasto / limite", Money.format(sem) + " / " + Money.format(snap.cfg.limiteSemanal), if (sem > snap.cfg.limiteSemanal) fin.vermelho else MaterialTheme.colorScheme.onSurface)
                }
                val excedidas = f.usoCategorias(mes).filter { it.excedido }
                excedidas.forEach {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                        Icon(Icons.Filled.Warning, null, tint = fin.vermelho, modifier = Modifier.padding(end = 6.dp))
                        Text("${it.nome} passou do limite: ${Money.format(it.gasto)} de ${Money.format(it.limite)}", style = MaterialTheme.typography.labelLarge, color = fin.vermelho)
                    }
                }
            }
        }
        // Indicadores
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Indicador("Receitas do mês", Money.format(resumo.receitas), Modifier.weight(1f), fin.verde, nota = previsto(f.pendentes(mes, TipoLanc.RECEITA), "a receber"))
                    Indicador("Despesas do mês", Money.format(resumo.despesas), Modifier.weight(1f), fin.vermelho, nota = previsto(f.pendentes(mes, TipoLanc.DESPESA), "a pagar"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Indicador("Total investido", Money.format(inv.aportado), Modifier.weight(1f), fin.azul, nota = "Valor atual ${Money.format(inv.atual)}")
                    Indicador(
                        if (inv.lucroBruto >= 0) "Rendimentos" else "Prejuízo", Money.formatSigned(inv.lucroBruto), Modifier.weight(1f),
                        if (inv.lucroBruto >= 0) fin.verde else fin.vermelho, nota = if (inv.temEstimativa) "Inclui estimativas" else Money.formatPct(inv.rentPct) + " sobre aportes",
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val prev = f.previsaoFimMes()
                    Indicador("Previsão fim do mês", Money.format(prev), Modifier.weight(1f), if (prev >= 0) fin.verde else fin.vermelho, nota = "Estimativa")
                    Indicador("Média de gastos/dia", Money.format(f.mediaDiariaGastos()), Modifier.weight(1f), nota = "${f.hoje.dayOfMonth} dia(s) do mês")
                }
            }
        }
        // Comparação com mês anterior
        item {
            val ant = f.resumo(mes.minusMonths(1))
            if (ant.despesas > 0) {
                val dif = Money.pct(resumo.despesas - ant.despesas, ant.despesas)
                val texto = if (dif <= 0) "Você gastou ${Money.formatPct(-dif, 0)} a menos que em ${mes.minusMonths(1).curto()} até agora."
                else "Você já gastou ${Money.formatPct(dif, 0)} a mais que em todo ${mes.minusMonths(1).curto()}."
                Etiqueta(texto, if (dif <= 0) fin.verde else fin.ambar)
            }
        }
        // Fechamento do mês anterior
        if (f.hoje.dayOfMonth <= 7) item {
            val ant = f.resumo(mes.minusMonths(1))
            if (ant.receitas != 0L || ant.despesas != 0L) {
                Secao("Fechamento de ${mes.minusMonths(1).nome()}") {
                    LinhaValor("Entrou", Money.format(ant.receitas), fin.verde)
                    LinhaValor("Saiu", Money.format(ant.despesas), fin.vermelho)
                    LinhaValor("Investido", Money.format(ant.aportes), fin.azul)
                    LinhaValor("Sobrou", Money.formatSigned(ant.resultado), if (ant.resultado >= 0) fin.verde else fin.vermelho, destaque = true)
                }
            }
        }
        // Gráficos
        item {
            val serie = remember(snap) { f.serie(6) }
            Secao("Receitas x despesas") {
                BarrasAgrupadas(
                    serie.map { it.mes.curto() },
                    listOf(Serie("Receitas", fin.verde, serie.map { it.receitas }), Serie("Despesas", fin.vermelho, serie.map { it.despesas }), Serie("Investido", fin.azul, serie.map { it.aportes })),
                )
            }
        }
        item {
            val cats = remember(snap) { f.gastosPorCategoria(f.doMes(mes)) }
            Secao("Para onde vai o dinheiro") {
                if (cats.isEmpty()) Text("Sem despesas neste mês.", color = fin.texto2)
                else Rosca(cats.mapIndexed { i, (n, v) -> Fatia(n, v, fin.paleta[i % fin.paleta.size]) }, Money.format(cats.sumOf { it.second }), "no mês")
            }
        }
        item {
            val meses = remember(snap) { (11 downTo 0).map { mes.minusMonths(it.toLong()) } }
            val pat = remember(snap) { meses.map { f.patrimonio(it) } }
            val invs = remember(snap) { meses.map { f.investTotal(f.fimDoMes(it)).atual } }
            Secao("Evolução patrimonial") {
                Text(Money.format(pat.last()), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text("Saldo em conta + investimentos", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(8.dp))
                Linhas(meses.map { it.curto() }, listOf(Serie("Patrimônio", fin.verde, pat), Serie("Investimentos", fin.azul, invs)))
            }
        }
        item {
            Secao("Projeção de saldo") {
                listOf(3, 6, 12).forEach { m -> LinhaValor("Em $m meses", Money.format(f.saldoFuturo(m)), if (f.saldoFuturo(m) >= 0) fin.verde else fin.vermelho) }
                Text("Estimativa a partir do resultado médio dos últimos meses. Não é garantia.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

private fun previsto(v: Long, s: String) = if (v > 0) "${Money.format(v)} $s" else null

@Composable
private fun BotaoRapido(texto: String, icone: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
    ) {
        Icon(icone, null, Modifier.padding(end = 4.dp))
        Text(texto, maxLines = 1)
    }
}

