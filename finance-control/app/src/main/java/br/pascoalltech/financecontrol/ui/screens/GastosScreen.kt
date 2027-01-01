package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Categoria
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.BarraValor
import br.pascoalltech.financecontrol.ui.components.CampoTexto
import br.pascoalltech.financecontrol.ui.components.CampoValor
import br.pascoalltech.financecontrol.ui.components.Chips
import br.pascoalltech.financecontrol.ui.components.FMT_CURTA
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.SeletorMes
import br.pascoalltech.financecontrol.ui.components.Vazio
import br.pascoalltech.financecontrol.ui.mesKey
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.LocalDate
import java.time.YearMonth

private enum class FiltroTipo(val rotulo: String) { TODOS("Todos"), DESPESAS("Despesas"), RECEITAS("Receitas") }
private enum class FiltroStatus(val rotulo: String) { TODOS("Qualquer status"), REALIZADO("Pago/recebido"), PENDENTE("Pendente"), PREVISTO("Previsto") }

@Composable
fun GastosScreen(snap: Snapshot, vm: MainViewModel, mes: YearMonth, onMes: (YearMonth) -> Unit, aba: Int, onAba: (Int) -> Unit, onEditar: (Lancamento) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Gastos", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp).weight(1f))
            SeletorMes(mes, onMes)
        }
        TabRow(selectedTabIndex = aba, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Lançamentos", "Calendário", "Orçamento").forEachIndexed { i, t -> Tab(selected = aba == i, onClick = { onAba(i) }, text = { Text(t) }) }
        }
        when (aba) {
            0 -> ListaLancamentos(snap, vm, mes, onEditar)
            1 -> Calendario(snap, vm, mes, onEditar)
            else -> OrcamentoTab(snap, vm, mes)
        }
    }
}

@Composable
private fun ListaLancamentos(snap: Snapshot, vm: MainViewModel, mes: YearMonth, onEditar: (Lancamento) -> Unit) {
    val fin = LocalFin.current
    var busca by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf(FiltroTipo.TODOS) }
    var status by remember { mutableStateOf(FiltroStatus.TODOS) }
    var todosMeses by remember { mutableStateOf(false) }
    val f = remember(snap) { Fin(snap) }
    val base = if (todosMeses || busca.length >= 2) snap.lancs else f.doMes(mes)
    val lista = base.filter {
        (tipo == FiltroTipo.TODOS || (tipo == FiltroTipo.DESPESAS) == (it.tipo == TipoLanc.DESPESA)) &&
            (status == FiltroStatus.TODOS || it.status.name == status.name) &&
            (busca.isBlank() || (it.descricao + " " + it.categoria + " " + it.formaPagamento + " " + it.observacao).contains(busca.trim(), ignoreCase = true))
    }
    val rec = lista.filter { it.tipo == TipoLanc.RECEITA }.sumOf { it.valor }
    val des = lista.filter { it.tipo == TipoLanc.DESPESA }.sumOf { it.valor }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(
                value = busca, onValueChange = { busca = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text("Buscar em todos os lançamentos") },
            )
        }
        item { Chips(FiltroTipo.entries, tipo, { it.rotulo }) { tipo = it } }
        item { Chips(FiltroStatus.entries, status, { it.rotulo }) { status = it } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mostrar todos os meses", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = todosMeses, onCheckedChange = { todosMeses = it })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Receitas " + Money.format(rec), color = fin.verde, style = MaterialTheme.typography.labelLarge)
                Text("Despesas " + Money.format(des), color = fin.vermelho, style = MaterialTheme.typography.labelLarge)
                Text("${lista.size} itens", color = fin.texto2, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (lista.isEmpty()) item { Vazio("Nada por aqui", "Use os botões + para registrar receitas e despesas.") }
        items(lista, key = { it.id }) { l -> ItemLancamento(l, vm, mostrarAno = todosMeses || busca.length >= 2, onClick = { onEditar(l) }) }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
fun ItemLancamento(l: Lancamento, vm: MainViewModel, mostrarAno: Boolean = false, onClick: () -> Unit) {
    val fin = LocalFin.current
    val receita = l.tipo == TipoLanc.RECEITA
    val cor = if (receita) fin.verde else fin.vermelho
    val corStatus = when (l.status) {
        StatusLanc.REALIZADO -> fin.texto2
        StatusLanc.PENDENTE -> fin.ambar
        StatusLanc.PREVISTO -> fin.azul
    }
    val atrasado = !l.realizado && l.dia.isBefore(LocalDate.now())
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(fin.card).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(cor.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Text(l.categoria.take(1).uppercase(), color = cor, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                l.descricao + if (l.totalParcelas > 0) " (${l.parcela}/${l.totalParcelas})" else "",
                style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val data = if (mostrarAno) l.dia.format(br.pascoalltech.financecontrol.ui.components.FMT_DATA) else l.dia.format(FMT_CURTA)
            Text(
                listOfNotNull(data, l.categoria, l.formaPagamento.ifBlank { null }, l.status.rotulo(l.tipo) + if (atrasado) " · atrasado" else "").joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = if (atrasado) fin.vermelho else corStatus, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text((if (receita) "+ " else "− ") + Money.format(l.valor), color = if (l.realizado) cor else cor.copy(alpha = 0.6f), style = MaterialTheme.typography.labelLarge)
            if (!l.realizado) {
                TextButton(onClick = { vm.marcarRealizado(l) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) {
                    Icon(Icons.Filled.Check, null, Modifier.size(16.dp))
                    Text(if (receita) " Recebi" else " Paguei", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Calendario(snap: Snapshot, vm: MainViewModel, mes: YearMonth, onEditar: (Lancamento) -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    val doMes = f.doMes(mes)
    var dia by remember(mes) { mutableIntStateOf(if (YearMonth.now() == mes) LocalDate.now().dayOfMonth else 1) }
    val primeiro = mes.atDay(1)
    val offset = primeiro.dayOfWeek.value % 7 // domingo = 0
    val celulas = offset + mes.lengthOfMonth()
    val linhas = (celulas + 6) / 7
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth()) {
                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = fin.texto2, style = MaterialTheme.typography.labelMedium) }
            }
        }
        items(linhas) { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - offset + 1
                    if (n < 1 || n > mes.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val doDia = doMes.filter { it.dia.dayOfMonth == n }
                        val hoje = mes == YearMonth.now() && n == LocalDate.now().dayOfMonth
                        Column(
                            Modifier.weight(1f).aspectRatio(0.85f).clip(RoundedCornerShape(10.dp))
                                .background(if (n == dia) MaterialTheme.colorScheme.primaryContainer else fin.card)
                                .then(if (hoje) Modifier.border(1.5.dp, fin.azul, RoundedCornerShape(10.dp)) else Modifier)
                                .clickable { dia = n }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$n", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (doDia.any { it.tipo == TipoLanc.RECEITA }) Ponto(fin.verde)
                                if (doDia.any { it.tipo == TipoLanc.DESPESA && it.realizado }) Ponto(fin.vermelho)
                                if (doDia.any { it.tipo == TipoLanc.DESPESA && !it.realizado }) Ponto(fin.ambar)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ponto(fin.verde); Text("Receita", style = MaterialTheme.typography.labelMedium)
                Ponto(fin.vermelho); Text("Despesa paga", style = MaterialTheme.typography.labelMedium)
                Ponto(fin.ambar); Text("Conta a pagar", style = MaterialTheme.typography.labelMedium)
            }
        }
        val sel = doMes.filter { it.dia.dayOfMonth == dia }
        item { Text("Dia $dia", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        if (sel.isEmpty()) item { Text("Nenhum lançamento neste dia.", color = fin.texto2) }
        items(sel, key = { it.id }) { ItemLancamento(it, vm) { onEditar(it) } }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
private fun Ponto(c: Color) = Box(Modifier.size(7.dp).clip(CircleShape).background(c))

@Composable
private fun OrcamentoTab(snap: Snapshot, vm: MainViewModel, mes: YearMonth) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    var editarOrc by remember { mutableStateOf(false) }
    var editarCat by remember { mutableStateOf<Categoria?>(null) }
    var novaCat by remember { mutableStateOf(false) }
    var editarLimites by remember { mutableStateOf(false) }
    val usos = f.usoCategorias(mes).associateBy { it.nome }
    val cats = snap.cats.filter { it.tipo == TipoLanc.DESPESA }
    val orc = f.orcamento(mes)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Secao("Orçamento de ${mes.month.getDisplayName(java.time.format.TextStyle.FULL, Money.BR)}", acao = { TextButton(onClick = { editarOrc = true }) { Text("Alterar") } }) {
                Text(if (orc > 0) Money.format(orc) else "Não definido", style = MaterialTheme.typography.headlineSmall)
                Text(if (f.orcamentoProprio(mes)) "Valor específico deste mês" else "Usando o orçamento padrão", color = fin.texto2, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                val gasto = f.doMes(mes).filter { it.tipo == TipoLanc.DESPESA }
                LinhaValor("Pago", Money.format(gasto.filter { it.realizado }.sumOf { it.valor }))
                LinhaValor("Pendente/previsto", Money.format(gasto.filter { !it.realizado }.sumOf { it.valor }), fin.ambar)
            }
        }
        item {
            Secao("Limites e proteção", acao = { TextButton(onClick = { editarLimites = true }) { Text("Editar") } }) {
                LinhaValor("Limite semanal", if (snap.cfg.limiteSemanal > 0) Money.format(snap.cfg.limiteSemanal) else "—")
                LinhaValor("Teto diário", if (snap.cfg.limiteDiario > 0) Money.format(snap.cfg.limiteDiario) else "Automático")
                LinhaValor("Reserva protegida", Money.format(snap.cfg.reserva))
                LinhaValor("Modo economia", if (snap.cfg.modoEconomia) "Ligado · guardar ${Money.format(snap.cfg.metaEconomia)}" else "Desligado", if (snap.cfg.modoEconomia) fin.verde else fin.texto2)
            }
        }
        item {
            Secao("Limites por categoria", acao = { TextButton(onClick = { novaCat = true }) { Text("Nova categoria") } }) {
                Text("Toque numa categoria para definir o limite mensal ou renomear.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(6.dp))
                val max = usos.values.maxOfOrNull { it.gasto } ?: 1
                cats.forEachIndexed { i, c ->
                    val u = usos[c.nome]
                    Box(Modifier.clickable { editarCat = c }) {
                        BarraValor(c.nome + if (c.personalizada) " ★" else "", u?.gasto ?: 0, max, fin.paleta[i % fin.paleta.size], c.limite)
                    }
                }
            }
        }
        item {
            val receitas = snap.cats.filter { it.tipo == TipoLanc.RECEITA }
            Secao("Categorias de receita") {
                receitas.forEach { c ->
                    Text(c.nome + if (c.personalizada) " ★" else "", Modifier.fillMaxWidth().clickable { editarCat = c }.padding(vertical = 8.dp))
                }
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
    if (editarOrc) DialogoOrcamento(vm, mes, orc, snap.orcs.firstOrNull { o -> o.mes == 0 }?.valor ?: 0) { editarOrc = false }
    if (editarLimites) DialogoLimites(snap, vm) { editarLimites = false }
    if (novaCat) DialogoCategoria(null, vm) { novaCat = false }
    editarCat?.let { DialogoCategoria(it, vm) { editarCat = null } }
}

@Composable
private fun DialogoOrcamento(vm: MainViewModel, mes: YearMonth, atual: Long, padrao: Long, onFechar: () -> Unit) {
    var texto by remember { mutableStateOf(if (atual > 0) Money.plain(atual) else "") }
    var soEste by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Orçamento mensal") },
        text = {
            Column {
                CampoValor("Quanto pode gastar no mês", texto, { texto = it })
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Só para este mês", Modifier.weight(1f))
                    Switch(checked = soEste, onCheckedChange = { soEste = it })
                }
                Text(
                    if (soEste) "Os outros meses continuam com o padrão (${Money.format(padrao)})." else "Vale como padrão para todos os meses sem valor próprio.",
                    style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = Money.parse(texto)
                if (v != null) {
                    if (soEste) vm.salvarOrcamento(mesKey(mes), v) else {
                        vm.salvarOrcamento(0, v)
                        vm.removerOrcamentoDoMes(mesKey(mes))
                    }
                    onFechar()
                } else vm.aviso("Informe um valor válido")
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
}

@Composable
fun DialogoLimites(snap: Snapshot, vm: MainViewModel, onFechar: () -> Unit) {
    val c = snap.cfg
    var semanal by remember { mutableStateOf(if (c.limiteSemanal > 0) Money.plain(c.limiteSemanal) else "") }
    var diario by remember { mutableStateOf(if (c.limiteDiario > 0) Money.plain(c.limiteDiario) else "") }
    var reserva by remember { mutableStateOf(if (c.reserva > 0) Money.plain(c.reserva) else "") }
    var economia by remember { mutableStateOf(c.modoEconomia) }
    var meta by remember { mutableStateOf(if (c.metaEconomia > 0) Money.plain(c.metaEconomia) else "") }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Limites e proteção") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoValor("Limite semanal (opcional)", semanal, { semanal = it })
                CampoValor("Teto diário (opcional)", diario, { diario = it })
                CampoValor("Reserva protegida", reserva, { reserva = it })
                Text("A reserva não entra no dinheiro disponível para gastar.", style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Modo economia", Modifier.weight(1f))
                    Switch(checked = economia, onCheckedChange = { economia = it })
                }
                if (economia) CampoValor("Quanto guardar por mês", meta, { meta = it })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.config {
                    it.copy(
                        limiteSemanal = Money.parse(semanal) ?: 0, limiteDiario = Money.parse(diario) ?: 0, reserva = Money.parse(reserva) ?: 0,
                        modoEconomia = economia, metaEconomia = Money.parse(meta) ?: 0,
                    )
                }
                vm.aviso("Limites salvos")
                onFechar()
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
}

@Composable
fun DialogoCategoria(cat: Categoria?, vm: MainViewModel, tipoNovo: TipoLanc = TipoLanc.DESPESA, onCriada: (String) -> Unit = {}, onFechar: () -> Unit) {
    var nome by remember { mutableStateOf(cat?.nome ?: "") }
    var limite by remember { mutableStateOf(if ((cat?.limite ?: 0) > 0) Money.plain(cat!!.limite) else "") }
    var tipo by remember { mutableStateOf(cat?.tipo ?: tipoNovo) }
    var apagar by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(if (cat == null) "Nova categoria" else "Editar categoria") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cat == null) Chips(listOf(TipoLanc.DESPESA, TipoLanc.RECEITA), tipo, { if (it == TipoLanc.DESPESA) "Despesa" else "Receita" }) { tipo = it }
                CampoTexto("Nome", nome, { nome = it })
                if (tipo == TipoLanc.DESPESA) CampoValor("Limite mensal (opcional)", limite, { limite = it })
                if (cat?.personalizada == true) FilledTonalButton(onClick = { apagar = true }) { Text("Remover categoria") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (nome.isBlank()) return@TextButton
                val lim = Money.parse(limite) ?: 0
                if (cat == null) {
                    vm.novaCategoria(nome, tipo, lim)
                    onCriada(nome.trim())
                } else vm.salvarCategoria(cat, cat.copy(nome = nome.trim(), limite = lim))
                onFechar()
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
    if (apagar && cat != null) {
        AlertDialog(
            onDismissRequest = { apagar = false },
            title = { Text("Remover ${cat.nome}?") },
            text = { Text("Os lançamentos antigos continuam com o nome desta categoria.") },
            confirmButton = { TextButton(onClick = { vm.apagarCategoria(cat); apagar = false; onFechar() }) { Text("Remover") } },
            dismissButton = { TextButton(onClick = { apagar = false }) { Text("Cancelar") } },
        )
    }
}

