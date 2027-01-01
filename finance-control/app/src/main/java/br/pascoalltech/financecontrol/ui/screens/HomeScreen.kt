package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.domain.BudgetStatus
import br.pascoalltech.financecontrol.domain.GoalCalc
import br.pascoalltech.financecontrol.domain.LancamentoRapido
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.cortar
import br.pascoalltech.financecontrol.ui.Dica
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.Tom
import br.pascoalltech.financecontrol.ui.components.BarraOrcamento
import br.pascoalltech.financecontrol.ui.components.Etiqueta
import br.pascoalltech.financecontrol.ui.components.FMT_CURTA
import br.pascoalltech.financecontrol.ui.components.Fatia
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Rosca
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.Vazio
import br.pascoalltech.financecontrol.ui.components.br
import br.pascoalltech.financecontrol.ui.components.nome
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.LocalDate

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

data class Ferramenta(val rota: String, val nome: String, val descricao: String, val icone: ImageVector)

val FERRAMENTAS = listOf(
    Ferramenta("contas", "Contas", "O que vence, o que atrasou e o que falta receber", Icons.AutoMirrored.Filled.ReceiptLong),
    Ferramenta("comprar", "Posso comprar?", "Simule uma compra antes de gastar", Icons.Filled.ShoppingCart),
    Ferramenta("raiox", "50-30-20", "Raio-X da renda: essenciais, estilo de vida e futuro", Icons.Filled.PieChart),
    Ferramenta("reserva", "Reserva", "Quanto guardar para emergências", Icons.Filled.Shield),
    Ferramenta("dividas", "Dívidas", "Plano para quitar: bola de neve ou avalanche", Icons.Filled.MoneyOff),
    Ferramenta("desafio", "52 semanas", "Desafio para juntar dinheiro toda semana", Icons.Filled.EmojiEvents),
    Ferramenta("fixas", "Gastos fixos", "Assinaturas e contas que se repetem", Icons.Filled.Autorenew),
    Ferramenta("calc", "Calculadora", "Juros compostos e projeção de investimentos", Icons.Filled.Calculate),
)

@Composable
fun HomeScreen(
    snap: Snapshot,
    vm: MainViewModel,
    onNovo: (TipoLanc) -> Unit,
    onAporte: () -> Unit,
    onOrcamento: () -> Unit,
    onLancamento: (Lancamento) -> Unit,
    ir: (String) -> Unit,
) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    val b = remember(snap) { f.budget() }
    val mes = f.mesAtual
    val resumo = remember(snap) { f.resumo(mes) }
    val dicas = remember(snap) { f.dicas() }
    val contas = remember(snap) { f.contas(TipoLanc.DESPESA, 15) }
    val orc = f.orcamento(mes)
    val oculto = snap.cfg.ocultarValores
    fun d(v: Long) = if (oculto) "R$ ••••" else Money.format(v)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(saudacao(), style = MaterialTheme.typography.headlineSmall)
                    Text(mes.nome(), style = MaterialTheme.typography.bodyMedium, color = fin.texto2)
                }
                IconButton(onClick = { vm.config { it.copy(ocultarValores = !oculto) } }) {
                    Icon(if (oculto) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (oculto) "Mostrar valores" else "Esconder valores")
                }
                IconButton(onClick = { ir("config") }) { Icon(Icons.Filled.Settings, "Configurações") }
            }
        }
        if (f.temDemo()) item { Etiqueta("Dados demonstrativos ativos — remova em Configurações", fin.ambar) }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF1E3A8A), Color(0xFF0F1F4F)))).padding(20.dp)
            ) {
                Text("Saldo em conta", color = CLARO, style = MaterialTheme.typography.labelLarge)
                Text(d(f.saldo), color = Color.White, style = MaterialTheme.typography.displaySmall, maxLines = 1)
                if (snap.cfg.reserva > 0) Text("Livre ${d(f.saldoLivre)} · reserva ${d(snap.cfg.reserva)}", color = CLARO, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniSaldo("Entrou", d(resumo.receitas), f.pendentes(mes, TipoLanc.RECEITA).takeIf { it > 0 }?.let { "+ ${d(it)} a receber" }, Modifier.weight(1f))
                    MiniSaldo("Saiu", d(resumo.despesas), f.pendentes(mes, TipoLanc.DESPESA).takeIf { it > 0 }?.let { "+ ${d(it)} a pagar" }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotaoRapido("Despesa", Icons.Filled.Remove, Modifier.weight(1f)) { onNovo(TipoLanc.DESPESA) }
                    BotaoRapido("Receita", Icons.Filled.Add, Modifier.weight(1f)) { onNovo(TipoLanc.RECEITA) }
                    BotaoRapido("Aporte", Icons.Filled.Savings, Modifier.weight(1f), onAporte)
                }
            }
        }
        item { CampoRapido(snap, vm) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FERRAMENTAS.chunked(4).forEach { linha ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        linha.forEach { t ->
                            Atalho(t, fin.paleta[(FERRAMENTAS.indexOf(t)) % 7], Modifier.weight(1f)) { ir(t.rota) }
                        }
                    }
                }
            }
        }
        if (f.vazio) item {
            Vazio("Comece por aqui", "Defina seu orçamento mensal e o saldo da conta. Depois é só lançar, até pelo campo rápido aqui em cima.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOrcamento) { Text("Definir orçamento") }
                    OutlinedButton(onClick = { vm.carregarDemo() }) { Text("Ver exemplo") }
                }
            }
        }
        if (!f.vazio) item {
            Secao("Quanto posso gastar hoje", acao = { if (orc > 0) Etiqueta(b.status.rotulo, corStatus(b.status)) }) {
                if (orc <= 0) {
                    Text("Defina um orçamento mensal para saber quanto dá para gastar por dia.", color = fin.texto2)
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = onOrcamento) { Text("Definir orçamento") }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Anel((b.usedPct / 100).toFloat(), corStatus(b.status), "${b.usedPct.toInt()}%")
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d(b.todayLeft.coerceAtLeast(0)), style = MaterialTheme.typography.headlineMedium, color = if (b.todayLeft > 0) fin.verde else fin.vermelho)
                            Text(
                                if (b.todayLeft < 0) "Passou ${d(-b.todayLeft)} do limite de hoje" else "até o fim do dia · amanhã ${d(b.dailyFromTomorrow)}",
                                style = MaterialTheme.typography.labelMedium, color = if (b.todayLeft < 0) fin.vermelho else fin.texto2,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BarraOrcamento(b.spent, b.committed, orc)
                    Spacer(Modifier.height(8.dp))
                    LinhaValor("Gasto + contas a pagar", "${d(b.spent + b.committed)} de ${d(orc)}")
                    LinhaValor("Ainda cabe no mês", d(b.remaining), if (b.remaining >= 0) fin.verde else fin.vermelho)
                    if (snap.cfg.limiteSemanal > 0) LinhaValor("Semana", "${d(f.gastoSemana())} de ${d(snap.cfg.limiteSemanal)}", if (f.gastoSemana() > snap.cfg.limiteSemanal) fin.vermelho else MaterialTheme.colorScheme.onSurface)
                    if (snap.cfg.modoEconomia && snap.cfg.metaEconomia > 0) LinhaValor("Modo economia: guardar", d(snap.cfg.metaEconomia), fin.verde)
                    if (b.limitedByCash) Text("Limite reduzido pelo saldo livre, já descontadas as contas.", style = MaterialTheme.typography.labelMedium, color = fin.ambar)
                }
            }
        }
        if (dicas.isNotEmpty()) item {
            Secao("Fique de olho") { dicas.take(4).forEach { x -> LinhaDica(x, oculto) { ir(x.rota) } } }
        }
        if (contas.isNotEmpty()) item {
            Secao("Próximas contas", acao = { TextButton(onClick = { ir("contas") }) { Text("Ver todas") } }) {
                contas.take(4).forEach { l -> LinhaConta(l, f.hoje, d(l.valor), { onLancamento(l) }) { vm.marcarRealizado(l) } }
            }
        }
        val ultimos = snap.lancs.filter { it.realizado && !it.dia.isAfter(f.hoje) }.sortedWith(compareByDescending<Lancamento> { it.data }.thenByDescending { it.id }).take(5)
        if (ultimos.isNotEmpty()) item {
            Secao("Últimos lançamentos", acao = { TextButton(onClick = { ir("gastos") }) { Text("Ver todos") } }) {
                ultimos.forEach { l ->
                    Row(Modifier.fillMaxWidth().clickable { onLancamento(l) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.descricao, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${l.categoria} · ${l.dia.format(FMT_CURTA)}", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                        }
                        Text((if (l.tipo == TipoLanc.RECEITA) "+ " else "− ") + d(l.valor), style = MaterialTheme.typography.labelLarge, color = if (l.tipo == TipoLanc.RECEITA) fin.verde else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (snap.metas.isNotEmpty()) item {
            Secao("Metas", acao = { TextButton(onClick = { ir("metas") }) { Text("Abrir") } }) {
                snap.metas.take(3).forEach { m ->
                    val g = GoalCalc.compute(m.alvo, m.acumulado, m.prazo?.let { LocalDate.ofEpochDay(it) }, LocalDate.ofEpochDay(m.criadaEm), f.hoje)
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row {
                            Text(m.nome, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${g.pct.toInt()}%", style = MaterialTheme.typography.labelLarge, color = fin.verde)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { (g.pct / 100).toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp), color = fin.verde, trackColor = fin.cardAlto)
                        Text(if (g.concluida) "Concluída" else "Faltam ${d(g.falta)}" + (g.mensalNecessario?.let { " · guardar ${d(it)}/mês" } ?: ""), style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                    }
                }
            }
        }
        item {
            val cats = remember(snap) { f.gastosPorCategoria(f.doMes(mes)) }
            if (cats.isNotEmpty()) Secao("Para onde vai o dinheiro") {
                Rosca(cats.mapIndexed { i, (n, v) -> Fatia(n, v, fin.paleta[i % fin.paleta.size]) }, d(cats.sumOf { it.second }), "no mês")
            }
        }
        if (!f.vazio) item {
            val inv = remember(snap) { f.investTotal() }
            Secao("Patrimônio", acao = { TextButton(onClick = { ir("relatorios") }) { Text("Relatórios") } }) {
                Text(d(f.saldo + inv.atual), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                LinhaValor("Investimentos", d(inv.atual), fin.azul)
                LinhaValor(if (inv.lucroBruto >= 0) "Rendimentos" else "Prejuízo", d(inv.lucroBruto), if (inv.lucroBruto >= 0) fin.verde else fin.vermelho)
                if (snap.cfg.dividas.isNotEmpty()) LinhaValor("Dívidas cadastradas", d(snap.cfg.dividas.sumOf { it.saldo }), fin.vermelho)
                LinhaValor("Saldo previsto no fim do mês", d(f.previsaoFimMes()))
            }
        }
        item { Spacer(Modifier.height(60.dp)) }
    }
}

private val CLARO = Color(0xFFDCE7FF)

private fun saudacao(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

@Composable
private fun MiniSaldo(rotulo: String, valor: String, nota: String?, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.10f)).padding(12.dp)) {
        Text(rotulo, color = CLARO, style = MaterialTheme.typography.labelMedium)
        Text(valor, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (nota != null) Text(nota, color = CLARO, style = MaterialTheme.typography.labelMedium, maxLines = 2)
    }
}

@Composable
private fun Atalho(t: Ferramenta, cor: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(cor.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(t.icone, null, tint = cor)
        }
        Spacer(Modifier.height(6.dp))
        Text(t.nome, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, minLines = 2)
    }
}

@Composable
fun Anel(fracao: Float, cor: Color, texto: String, legenda: String = "usado") {
    val fundo = LocalFin.current.cardAlto
    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val t = 9.dp.toPx()
            val tam = Size(size.width - t, size.height - t)
            drawArc(fundo, 0f, 360f, false, Offset(t / 2, t / 2), tam, style = Stroke(t))
            drawArc(cor, -90f, 360f * fracao.coerceIn(0f, 1f), false, Offset(t / 2, t / 2), tam, style = Stroke(t, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(texto, style = MaterialTheme.typography.titleMedium)
            Text(legenda, style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2)
        }
    }
}

@Composable
private fun LinhaDica(x: Dica, oculto: Boolean, onClick: () -> Unit) {
    val fin = LocalFin.current
    val (ic, cor) = when (x.tom) {
        Tom.RUIM -> Icons.Filled.Warning to fin.vermelho
        Tom.ATENCAO -> Icons.Filled.Warning to fin.ambar
        Tom.BOM -> Icons.Filled.CheckCircle to fin.verde
        Tom.INFO -> Icons.Filled.Info to fin.azul
    }
    fun t(s: String) = if (oculto) s.replace(Regex("""R\$ ?-?[\d.]+,\d{2}"""), "R$ ••••") else s
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(cor.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { Icon(ic, null, tint = cor, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t(x.titulo), style = MaterialTheme.typography.labelLarge)
            Text(t(x.texto), style = MaterialTheme.typography.labelMedium, color = fin.texto2)
        }
    }
}

@Composable
fun LinhaConta(l: Lancamento, hoje: LocalDate, valor: String, onAbrir: () -> Unit, onPagar: () -> Unit) {
    val fin = LocalFin.current
    val dias = l.data - hoje.toEpochDay()
    val quando = when {
        dias < -1 -> "Atrasada há ${-dias} dias"
        dias == -1L -> "Venceu ontem"
        dias == 0L -> "Vence hoje"
        dias == 1L -> "Vence amanhã"
        else -> "${l.dia.format(FMT_CURTA)} · em $dias dias"
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(l.descricao, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(quando, style = MaterialTheme.typography.labelMedium, color = if (dias < 0) fin.vermelho else if (dias <= 2) fin.ambar else fin.texto2)
        }
        Text(valor, style = MaterialTheme.typography.labelLarge)
        TextButton(onClick = onPagar) { Text(if (l.tipo == TipoLanc.RECEITA) "Recebi" else "Paguei") }
    }
}

/** Lançamento em uma frase: mostra o que entendeu e só salva depois do toque. */
@Composable
private fun CampoRapido(snap: Snapshot, vm: MainViewModel) {
    val fin = LocalFin.current
    val foco = LocalFocusManager.current
    var texto by rememberSaveable { mutableStateOf("") }
    val cats = remember(snap.cats) { snap.cats.groupBy({ it.tipo }, { it.nome }) }
    val anteriores = remember(snap.lancs) { snap.lancs.sortedBy { it.id }.associate { (it.tipo to LancamentoRapido.simples(it.descricao)) to it.categoria } }
    val r = remember(texto, cats, anteriores) { LancamentoRapido.ler(texto, LocalDate.now(), cats, anteriores) }
    val igual = r != null && snap.lancs.any { it.tipo == r.tipo && it.valor == r.valor && it.data == r.data.toEpochDay() && it.descricao.equals(r.descricao, true) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fin.card).padding(14.dp)) {
        OutlinedTextField(
            value = texto, onValueChange = { texto = it.cortar(120) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            label = { Text("Lançamento rápido: escreva \"mercado 45,90\"") }, placeholder = { Text("mercado 45,90 ontem") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }),
        )
        if (texto.isNotBlank() && r == null) Text("Escreva só um valor. Ex.: uber 23 ontem. Para parcelas ou contas futuras, use o botão Despesa.", style = MaterialTheme.typography.labelMedium, color = fin.texto2, modifier = Modifier.padding(top = 8.dp))
        if (r != null) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${if (r.tipo == TipoLanc.RECEITA) "+" else "−"} ${Money.format(r.valor)} · ${r.descricao}", style = MaterialTheme.typography.labelLarge, color = if (r.tipo == TipoLanc.RECEITA) fin.verde else MaterialTheme.colorScheme.onSurface)
                Text("${if (r.tipo == TipoLanc.RECEITA) "Receita" else "Despesa"} · ${r.categoria} · ${r.data.br()}" + if (igual) " · já existe um igual" else "", style = MaterialTheme.typography.labelMedium, color = if (igual) fin.ambar else fin.texto2)
            }
            Button(onClick = {
                vm.salvarLancamento(
                    Lancamento(tipo = r.tipo, descricao = r.descricao, valor = r.valor, data = r.data.toEpochDay(), categoria = r.categoria, formaPagamento = if (r.tipo == TipoLanc.DESPESA) "Pix" else "", status = StatusLanc.REALIZADO), 1, 1,
                )
                texto = ""
                foco.clearFocus()
            }) { Text(if (igual) "Salvar mesmo assim" else "Salvar") }
        }
    }
}

@Composable
private fun BotaoRapido(texto: String, icone: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
    ) {
        Icon(icone, null, Modifier.padding(end = 4.dp))
        Text(texto, maxLines = 1)
    }
}
