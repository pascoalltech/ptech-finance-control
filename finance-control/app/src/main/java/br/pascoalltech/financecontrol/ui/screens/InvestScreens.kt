@file:OptIn(ExperimentalMaterial3Api::class)

package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Investimento
import br.pascoalltech.financecontrol.data.Padroes
import br.pascoalltech.financecontrol.domain.Cenario
import br.pascoalltech.financecontrol.domain.InvestCalc
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.PeriodoTaxa
import br.pascoalltech.financecontrol.domain.ProjectionCalc
import br.pascoalltech.financecontrol.domain.ProjectionInput
import br.pascoalltech.financecontrol.domain.TipoRendimento
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.CampoData
import br.pascoalltech.financecontrol.ui.components.CampoNumero
import br.pascoalltech.financecontrol.ui.components.CampoTexto
import br.pascoalltech.financecontrol.ui.components.CampoValor
import br.pascoalltech.financecontrol.ui.components.Chips
import br.pascoalltech.financecontrol.ui.components.Etiqueta
import br.pascoalltech.financecontrol.ui.components.Fatia
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Linhas
import br.pascoalltech.financecontrol.ui.components.Lista
import br.pascoalltech.financecontrol.ui.components.Rosca
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.Serie
import br.pascoalltech.financecontrol.ui.components.Vazio
import br.pascoalltech.financecontrol.ui.components.br
import br.pascoalltech.financecontrol.ui.components.curto
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private fun taxaTexto(i: Investimento): String =
    if (i.rendimento == TipoRendimento.VARIAVEL) "Renda variável"
    else if (i.taxa > 0) String.format(Money.BR, "%.2f%% %s", i.taxa, i.periodoTaxa.rotulo) else "Sem taxa informada"

private fun dec(t: String): Double =
    (if (t.contains(',')) t.replace(".", "").replace(',', '.') else t).toDoubleOrNull() ?: 0.0
private fun decTxt(v: Double): String = if (v == 0.0) "" else String.format(Money.BR, "%.2f", v)

@Composable
fun InvestScreen(snap: Snapshot, onNovo: () -> Unit, onAbrir: (Long) -> Unit, onCalc: () -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    val tot = remember(snap) { f.investTotal() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Investimentos", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onCalc) { Icon(Icons.Filled.Calculate, "Calculadora") }
            }
        }
        item {
            Secao("Carteira") {
                Text(Money.format(tot.atual), style = MaterialTheme.typography.displaySmall)
                Text("Valor atual${if (tot.temEstimativa) " (inclui estimativas)" else ""}", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(10.dp))
                LinhaValor("Capital aportado", Money.format(tot.aportado), fin.azul)
                LinhaValor("Lucro bruto", Money.formatSigned(tot.lucroBruto), if (tot.lucroBruto >= 0) fin.verde else fin.vermelho)
                LinhaValor("Lucro líquido estimado (após IR)", Money.formatSigned(tot.lucroLiquido), if (tot.lucroLiquido >= 0) fin.verde else fin.vermelho)
                LinhaValor("Rentabilidade sobre aportes", Money.formatPct(tot.rentPct, 2), if (tot.rentPct >= 0) fin.verde else fin.vermelho, destaque = true)
                Text("Aportes são dinheiro seu, não lucro. Lucro = valor atual − aportes.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onNovo, Modifier.weight(1f)) { Text("+ Investimento") }
                OutlinedButton(onClick = onCalc, Modifier.weight(1f)) { Text("Simular rendimento") }
            }
        }
        if (snap.invs.isEmpty()) {
            item { Vazio("Nenhum investimento", "Cadastre CDB, Tesouro, ações, FIIs e acompanhe aportes, rendimentos e lucro.") }
        } else {
            item {
                val dist = remember(snap) { f.distribuicaoCarteira() }
                Secao("Distribuição por tipo") {
                    Rosca(dist.mapIndexed { i, (n, v) -> Fatia(n, v, fin.paleta[i % fin.paleta.size]) }, Money.format(tot.atual), "${snap.invs.size} aplicações")
                }
            }
            item {
                val meses = remember(snap) { (11 downTo 0).map { f.mesAtual.minusMonths(it.toLong()) } }
                val totais = remember(snap) { meses.map { f.investTotal(f.fimDoMes(it)) } }
                Secao("Evolução mensal") {
                    Linhas(meses.map { it.curto() }, listOf(Serie("Valor", fin.verde, totais.map { it.atual }), Serie("Aportado", fin.azul, totais.map { it.aportado })))
                }
            }
            items(snap.invs, key = { it.id }) { i ->
                val r = f.resumoInvest(i)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(fin.card).clickable { onAbrir(i.id) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(i.nome, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${i.tipo} · ${taxaTexto(i)}", style = MaterialTheme.typography.labelMedium, color = fin.texto2, maxLines = 1)
                        if (i.instituicao.isNotBlank()) Text(i.instituicao, style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Money.format(r.atual), style = MaterialTheme.typography.titleMedium)
                        Text(
                            Money.formatSigned(r.lucroBruto) + " (" + Money.formatPct(r.rentabilidadePct) + ")",
                            color = if (r.lucroBruto >= 0) fin.verde else fin.vermelho, style = MaterialTheme.typography.labelMedium,
                        )
                        if (r.estimado) Text("estimado", style = MaterialTheme.typography.labelMedium, color = fin.ambar)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
fun InvestForm(snap: Snapshot, vm: MainViewModel, id: Long, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val orig = snap.invs.firstOrNull { it.id == id }
    var nome by remember { mutableStateOf(orig?.nome ?: "") }
    var tipo by remember { mutableStateOf(orig?.tipo ?: Padroes.TIPOS_INVEST.first()) }
    var outroTipo by remember { mutableStateOf(if (orig != null && orig.tipo !in Padroes.TIPOS_INVEST) orig.tipo else "") }
    var inst by remember { mutableStateOf(orig?.instituicao ?: "") }
    var data by remember { mutableStateOf(orig?.let { LocalDate.ofEpochDay(it.dataInicial) } ?: LocalDate.now()) }
    var capital by remember { mutableStateOf("") }
    var mensal by remember { mutableStateOf(orig?.aporteMensal?.takeIf { it > 0 }?.let { Money.plain(it) } ?: "") }
    var rend by remember { mutableStateOf(orig?.rendimento ?: TipoRendimento.FIXO) }
    var taxa by remember { mutableStateOf(orig?.let { decTxt(it.taxa) } ?: "") }
    var periodo by remember { mutableStateOf(orig?.periodoTaxa ?: PeriodoTaxa.ANO) }
    var liquidez by remember { mutableStateOf(orig?.liquidez ?: "") }
    var ir by remember { mutableStateOf(orig?.let { decTxt(it.ir) } ?: "") }
    var debita by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (orig == null) "Novo investimento" else "Editar investimento") },
            navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
        )
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoTexto("Nome", nome, { nome = it }, erro = erro && nome.isBlank())
            Lista("Tipo", tipo, Padroes.TIPOS_INVEST, { tipo = it; if (it in listOf("Ações", "Renda variável", "Fundos imobiliários")) rend = TipoRendimento.VARIAVEL })
            if (tipo == "Outros") CampoTexto("Nome do tipo (personalizado)", outroTipo, { outroTipo = it })
            CampoTexto("Instituição (banco ou corretora)", inst, { inst = it })
            CampoData("Data da aplicação", data, { if (it != null) data = it })
            if (orig == null) {
                CampoValor("Capital inicial", capital, { capital = it }, erro = erro && Money.parse(capital) == null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Descontar do saldo disponível", Modifier.weight(1f))
                    Switch(checked = debita, onCheckedChange = { debita = it })
                }
            }
            CampoValor("Aporte mensal planejado (opcional)", mensal, { mensal = it })
            Text("Tipo de rendimento", style = MaterialTheme.typography.labelLarge)
            Chips(TipoRendimento.entries, rend, { it.rotulo }) { rend = it }
            if (rend == TipoRendimento.FIXO) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CampoNumero("Rentabilidade", taxa, { taxa = it }, Modifier.weight(1f), sufixo = "%")
                    Chips(PeriodoTaxa.entries, periodo, { it.rotulo }) { periodo = it }
                }
                Text("Ex.: 100% do CDI ≈ informe a taxa anual do CDI. O valor atual será estimado por essa taxa até você informar o valor real.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            } else {
                Text("Renda variável: informe o valor atual sempre que quiser atualizar a carteira.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
            CampoTexto("Liquidez (ex.: diária, D+1, no vencimento)", liquidez, { liquidez = it })
            CampoNumero("Imposto sobre o lucro (IR)", ir, { ir = it }, sufixo = "%")
            val dias = ChronoUnit.DAYS.between(data, LocalDate.now()).coerceAtLeast(0)
            TextButton(onClick = { ir = decTxt(InvestCalc.irRegressivo(dias)) }) { Text("Usar tabela regressiva da renda fixa (${Money.formatPct(InvestCalc.irRegressivo(dias))})") }
            if (erro) Text("Preencha o nome e o capital inicial.", color = fin.vermelho)
            Button(onClick = {
                val cap = Money.parse(capital)
                if (nome.isBlank() || (orig == null && cap == null)) { erro = true; return@Button }
                val tipoFinal = if (tipo == "Outros" && outroTipo.isNotBlank()) outroTipo.trim() else tipo
                val inv = (orig ?: Investimento(nome = "", tipo = "", dataInicial = 0)).copy(
                    nome = nome.trim(), tipo = tipoFinal, instituicao = inst.trim(), dataInicial = data.toEpochDay(), taxa = if (rend == TipoRendimento.FIXO) dec(taxa) else 0.0,
                    periodoTaxa = periodo, rendimento = rend, liquidez = liquidez.trim(), ir = dec(ir), aporteMensal = Money.parse(mensal) ?: 0,
                )
                if (orig == null) vm.novoInvestimento(inv, cap ?: 0, debita) else vm.salvarInvestimento(inv)
                onVoltar()
            }, Modifier.fillMaxWidth().height(52.dp)) { Text("Salvar") }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun InvestDetalhe(snap: Snapshot, vm: MainViewModel, id: Long, onEditar: () -> Unit, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val inv = snap.invs.firstOrNull { it.id == id }
    val f = remember(snap) { Fin(snap) }
    var mov by remember { mutableStateOf<Boolean?>(null) } // true = aporte, false = resgate
    var atualizar by remember { mutableStateOf(false) }
    var apagar by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(inv?.nome ?: "Investimento", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            actions = {
                IconButton(onClick = onEditar) { Icon(Icons.Filled.Edit, "Editar") }
                IconButton(onClick = { apagar = true }) { Icon(Icons.Filled.Delete, "Excluir") }
            },
        )
    }) { pad ->
        if (inv == null) {
            Text("Investimento não encontrado.", Modifier.padding(pad).padding(16.dp))
            return@Scaffold
        }
        val r = f.resumoInvest(inv)
        val movs = snap.aportes.filter { it.investimentoId == id }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Secao("Resumo", acao = { if (r.estimado) Etiqueta("Valor estimado", fin.ambar) else Etiqueta("Valor informado", fin.verde) }) {
                    Text(Money.format(r.atual), style = MaterialTheme.typography.displaySmall)
                    Text("${inv.tipo} · ${taxaTexto(inv)}", color = fin.texto2, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    LinhaValor("Total aportado", Money.format(r.aportado), fin.azul)
                    LinhaValor("Aportes", Money.format(movs.filter { it.valor > 0 }.sumOf { it.valor }))
                    LinhaValor("Resgates", Money.format(-movs.filter { it.valor < 0 }.sumOf { it.valor }))
                    LinhaValor("Lucro bruto", Money.formatSigned(r.lucroBruto), if (r.lucroBruto >= 0) fin.verde else fin.vermelho)
                    LinhaValor("Lucro líquido estimado (IR ${Money.formatPct(inv.ir)})", Money.formatSigned(r.lucroLiquido), if (r.lucroLiquido >= 0) fin.verde else fin.vermelho)
                    LinhaValor("Rentabilidade", Money.formatPct(r.rentabilidadePct, 2), destaque = true)
                    if (inv.instituicao.isNotBlank()) LinhaValor("Instituição", inv.instituicao)
                    if (inv.liquidez.isNotBlank()) LinhaValor("Liquidez", inv.liquidez)
                    LinhaValor("Aplicado em", LocalDate.ofEpochDay(inv.dataInicial).br())
                    inv.valorAtualData?.let { LinhaValor("Valor informado em", LocalDate.ofEpochDay(it).br()) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { mov = true }, Modifier.weight(1f)) { Text("Aporte") }
                    FilledTonalButton(onClick = { mov = false }, Modifier.weight(1f)) { Text("Resgate") }
                    OutlinedButton(onClick = { atualizar = true }, Modifier.weight(1f)) { Text("Valor atual") }
                }
            }
            item {
                val mensal = Money.fromCents(inv.aporteMensal)
                val taxa = if (inv.rendimento == TipoRendimento.FIXO) inv.taxa else 0.0
                if (taxa > 0) {
                    Secao("Projeção desta aplicação") {
                        Text("Com ${Money.format(inv.aporteMensal)}/mês a ${taxaTexto(inv)} (estimativa, sem garantia):", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                        listOf(12, 24, 60).forEach { m ->
                            val p = ProjectionCalc.project(ProjectionInput(Money.fromCents(r.atual), mensal, taxa, inv.periodoTaxa, m, taxPct = inv.ir))
                            LinhaValor("Em $m meses", Money.format(Money.toCents(p.netTotal)) + " líquido")
                        }
                    }
                }
            }
            val hist = snap.hist.filter { it.investimentoId == id }
            if (hist.size >= 2) item {
                Secao("Histórico de valores informados") {
                    Linhas(hist.map { LocalDate.ofEpochDay(it.data).format(br.pascoalltech.financecontrol.ui.components.FMT_CURTA) }, listOf(Serie("Valor", fin.verde, hist.map { it.valor })))
                }
            }
            item { Text("Movimentações", style = MaterialTheme.typography.titleMedium) }
            items(movs, key = { it.id }) { a ->
                var confirmar by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(fin.card).clickable { confirmar = true }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (a.valor >= 0) "Aporte" else "Resgate")
                        Text(LocalDate.ofEpochDay(a.data).br() + if (a.debitaSaldo) " · mexe no saldo" else "", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                    }
                    Text(Money.formatSigned(a.valor), color = if (a.valor >= 0) fin.azul else fin.ambar, style = MaterialTheme.typography.labelLarge)
                }
                if (confirmar) AlertDialog(
                    onDismissRequest = { confirmar = false },
                    title = { Text("Remover movimentação?") },
                    text = { Text("${if (a.valor >= 0) "Aporte" else "Resgate"} de ${Money.format(kotlin.math.abs(a.valor))} em ${LocalDate.ofEpochDay(a.data).br()}.") },
                    confirmButton = { TextButton(onClick = { vm.apagarMovimento(a); confirmar = false }) { Text("Remover") } },
                    dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } },
                )
            }
            item { Spacer(Modifier.height(60.dp)) }
        }
    }
    mov?.let { aporte ->
        DialogoValorData(
            titulo = if (aporte) "Novo aporte" else "Resgate", rotulo = "Valor", mostrarDebita = true,
            onFechar = { mov = null },
        ) { v, d, debita -> vm.movimentar(id, if (aporte) v else -v, d, debita) }
    }
    if (atualizar && inv != null) {
        DialogoValorData(titulo = "Valor atual", rotulo = "Quanto vale hoje (conforme extrato)", mostrarDebita = false, onFechar = { atualizar = false }) { v, d, _ -> vm.informarValor(inv, v, d) }
    }
    if (apagar) AlertDialog(
        onDismissRequest = { apagar = false },
        title = { Text("Excluir investimento?") },
        text = { Text("Remove a aplicação, os aportes e o histórico. Não pode ser desfeito.") },
        confirmButton = { TextButton(onClick = { vm.apagarInvestimento(id); apagar = false; onVoltar() }) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { apagar = false }) { Text("Cancelar") } },
    )
}

@Composable
fun DialogoValorData(titulo: String, rotulo: String, mostrarDebita: Boolean, onFechar: () -> Unit, onOk: (Long, LocalDate, Boolean) -> Unit) {
    var v by remember { mutableStateOf("") }
    var d by remember { mutableStateOf(LocalDate.now()) }
    var debita by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoValor(rotulo, v, { v = it })
                CampoData("Data", d, { if (it != null) d = it })
                if (mostrarDebita) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mexer no saldo disponível", Modifier.weight(1f))
                    Switch(checked = debita, onCheckedChange = { debita = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val x = Money.parse(v)
                if (x != null && x > 0) { onOk(x, d, debita); onFechar() }
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
}

@Composable
fun Calculadora(onVoltar: () -> Unit) {
    val fin = LocalFin.current
    var inicial by remember { mutableStateOf("5.000,00") }
    var mensal by remember { mutableStateOf("500,00") }
    var taxa by remember { mutableStateOf("0,80") }
    var periodo by remember { mutableStateOf(PeriodoTaxa.MES) }
    var prazo by remember { mutableStateOf("24") }
    var prazoAnos by remember { mutableStateOf(false) }
    var inicio by remember { mutableStateOf(false) }
    var custos by remember { mutableStateOf("") }
    var ir by remember { mutableStateOf("15") }
    val meses = ((prazo.toIntOrNull() ?: 0) * if (prazoAnos) 12 else 1).coerceIn(1, 600)
    val base = ProjectionInput(
        Money.fromCents(Money.parse(inicial) ?: 0), Money.fromCents(Money.parse(mensal) ?: 0), dec(taxa), periodo, meses, inicio, dec(custos), dec(ir),
    )
    val res = remember(base) { Cenario.entries.associateWith { ProjectionCalc.scenario(base, it) } }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Calculadora de rendimentos") },
            navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
        )
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoValor("Investimento inicial", inicial, { inicial = it })
            CampoValor("Aporte mensal", mensal, { mensal = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CampoNumero("Taxa", taxa, { taxa = it }, Modifier.weight(1f), sufixo = "%")
                Chips(PeriodoTaxa.entries, periodo, { it.rotulo }) { periodo = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CampoNumero("Prazo", prazo, { prazo = it.filter { c -> c.isDigit() } }, Modifier.weight(1f))
                Chips(listOf(false, true), prazoAnos, { if (it) "anos" else "meses" }) { prazoAnos = it }
            }
            Text("Aporte no", style = MaterialTheme.typography.labelLarge)
            Chips(listOf(false, true), inicio, { if (it) "Início do mês" else "Fim do mês" }) { inicio = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoNumero("Custos anuais", custos, { custos = it }, Modifier.weight(1f), sufixo = "% a.a.")
                CampoNumero("IR sobre lucro", ir, { ir = it }, Modifier.weight(1f), sufixo = "%")
            }
            val mod = res.getValue(Cenario.MODERADO)
            Secao("Resultado em $meses meses (cenário moderado)") {
                Text(Money.format(Money.toCents(mod.netTotal)), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), color = fin.verde)
                Text("Valor líquido estimado", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(8.dp))
                LinhaValor("Total investido", Money.format(Money.toCents(mod.invested)), fin.azul)
                LinhaValor("Valor bruto", Money.format(Money.toCents(mod.grossTotal)))
                LinhaValor("Rendimento bruto", Money.formatSigned(Money.toCents(mod.grossGain)), fin.verde)
                LinhaValor("Imposto estimado", Money.format(Money.toCents(mod.tax)), fin.vermelho)
            }
            Secao("Três cenários em $meses meses (líquido)") {
                Cenario.entries.forEach { c ->
                    val r = res.getValue(c)
                    LinhaValor(
                        c.rotulo + " · " + String.format(Money.BR, "%.2f%% %s", base.ratePct * c.fator, periodo.rotulo),
                        Money.format(Money.toCents(r.netTotal)),
                        when (c) { Cenario.CONSERVADOR -> fin.ambar; Cenario.MODERADO -> fin.azul; Cenario.OTIMISTA -> fin.verde },
                    )
                }
            }
            Secao("Capital investido x valor projetado") {
                val pts = mod.points
                val passo = maxOf(1, pts.size / 24)
                val sel = pts.filterIndexed { i, _ -> i % passo == 0 || i == pts.lastIndex }
                Linhas(
                    sel.map { "${it.month}m" },
                    listOf(
                        Serie("Otimista", fin.verde, sel.map { Money.toCents(res.getValue(Cenario.OTIMISTA).points[it.month].total) }),
                        Serie("Moderado", fin.azul, sel.map { Money.toCents(it.total) }),
                        Serie("Conservador", fin.ambar, sel.map { Money.toCents(res.getValue(Cenario.CONSERVADOR).points[it.month].total) }),
                        Serie("Investido", fin.texto2, sel.map { Money.toCents(it.invested) }),
                    ),
                    area = false,
                )
            }
            Secao("Projeção por prazo (valor líquido)") {
                Row(Modifier.fillMaxWidth()) {
                    Text("Prazo", Modifier.weight(0.8f), style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                    Cenario.entries.forEach { Text(it.rotulo, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = fin.texto2) }
                }
                ProjectionCalc.HORIZONTES.forEach { h ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text("$h meses", Modifier.weight(0.8f), style = MaterialTheme.typography.labelLarge)
                        Cenario.entries.forEach { c ->
                            val r = ProjectionCalc.scenario(base.copy(months = h), c)
                            Text(Money.format(Money.toCents(r.netTotal)), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
            Text(
                "Simulação com juros compostos e taxa constante. Conservador = 70% da taxa, otimista = 130%. Rentabilidade passada ou informada não é garantia de resultado futuro.",
                style = MaterialTheme.typography.labelMedium, color = fin.texto2,
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}

