@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.data.Meta
import br.pascoalltech.financecontrol.domain.Desafio
import br.pascoalltech.financecontrol.domain.Divida
import br.pascoalltech.financecontrol.domain.DividaCalc
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.PlanoDividas
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.Veredito
import br.pascoalltech.financecontrol.domain.cortar
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.CampoNumero
import br.pascoalltech.financecontrol.ui.components.CampoTexto
import br.pascoalltech.financecontrol.ui.components.CampoValor
import br.pascoalltech.financecontrol.ui.components.Chips
import br.pascoalltech.financecontrol.ui.components.Confirmar
import br.pascoalltech.financecontrol.ui.components.Etiqueta
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.Vazio
import br.pascoalltech.financecontrol.ui.components.br
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.LocalDate

@Composable
private fun Tela(titulo: String, onVoltar: () -> Unit, conteudo: @Composable ColumnScope.() -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(titulo) }, navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } })
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            conteudo()
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun Nota(t: String) = Text(t, style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2)

@Composable
fun ContasScreen(snap: Snapshot, vm: MainViewModel, onAbrir: (Lancamento) -> Unit, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    var tipo by rememberSaveable { mutableStateOf(TipoLanc.DESPESA) }
    val lista = f.contas(tipo)
    val h = f.hoje.toEpochDay()
    Tela("Contas", onVoltar) {
        Chips(listOf(TipoLanc.DESPESA, TipoLanc.RECEITA), tipo, { if (it == TipoLanc.DESPESA) "A pagar" else "A receber" }) { tipo = it }
        Secao("Próximos 30 dias") {
            LinhaValor(if (tipo == TipoLanc.DESPESA) "Total a pagar" else "Total a receber", Money.format(lista.sumOf { it.valor }), destaque = true)
            LinhaValor("Saldo em conta", Money.format(f.saldo))
            if (tipo == TipoLanc.DESPESA) {
                val sobra = f.saldo - lista.sumOf { it.valor }
                LinhaValor("Saldo depois de pagar tudo", Money.format(sobra), if (sobra >= 0) fin.verde else fin.vermelho)
            }
        }
        if (lista.isEmpty()) Vazio("Tudo em dia", "Nenhuma conta pendente. Para aparecer aqui, lance com o status Pendente ou Previsto.")
        listOf(
            "Atrasadas" to lista.filter { it.data < h }, "Nos próximos 7 dias" to lista.filter { it.data in h..(h + 7) }, "Mais para a frente" to lista.filter { it.data > h + 7 },
        ).filter { it.second.isNotEmpty() }.forEach { (t, l) ->
            Secao(t, acao = { Text(Money.format(l.sumOf { it.valor }), style = MaterialTheme.typography.labelLarge, color = if (t == "Atrasadas") fin.vermelho else fin.texto2) }) {
                l.forEach { LinhaConta(it, f.hoje, Money.format(it.valor), { onAbrir(it) }) { vm.marcarRealizado(it) } }
            }
        }
    }
}

@Composable
fun ComprarScreen(snap: Snapshot, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    var valor by rememberSaveable { mutableStateOf("") }
    var vezes by rememberSaveable { mutableStateOf("1") }
    Tela("Posso comprar?", onVoltar) {
        Nota("Simule antes de gastar. Nada é lançado.")
        CampoValor("Preço total", valor, { valor = it })
        CampoNumero("Parcelas (sem juros)", vezes, { vezes = it.filter(Char::isDigit).take(2) }, sufixo = "x")
        val v = Money.parse(valor) ?: 0
        if (v > 0) {
            val a = f.analisarCompra(v, vezes.toIntOrNull() ?: 1)
            val cor = when (a.veredito) { Veredito.SIM -> fin.verde; Veredito.CUIDADO -> fin.ambar; Veredito.NAO -> fin.vermelho }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cor.copy(alpha = 0.14f)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(a.veredito.titulo, style = MaterialTheme.typography.headlineMedium, color = cor)
                a.motivos.forEach { Text("• $it") }
            }
            Secao("Na prática") {
                if ((vezes.toIntOrNull() ?: 1) > 1) LinhaValor("Parcela", Money.format(a.parcela))
                LinhaValor("Livre depois da compra e das contas", Money.format(a.livreDepois), if (a.livreDepois >= 0) fin.verde else fin.vermelho)
                a.horasTrabalho?.let { LinhaValor("Custa em trabalho", String.format(Money.BR, "%.1f horas", it)) }
                f.investTotal().let { if (it.atual > 0) LinhaValor("Parte do que você tem investido", Money.formatPct(Money.pct(v, it.atual))) }
            }
            Nota("Horas calculadas com 220 horas por mês. Estimativa baseada no que está lançado no app.")
        }
    }
}

@Composable
fun RaioXScreen(snap: Snapshot, vm: MainViewModel, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    val r = f.raioX()
    Tela("Raio-X 50-30-20", onVoltar) {
        Nota("O método divide a renda em 50% para o essencial, 30% para o estilo de vida e 20% para o futuro. É uma referência, não uma regra.")
        if (r.renda <= 0) Vazio("Falta a renda", "Lance uma receita do mês para ver a divisão.")
        else {
            Secao("Renda considerada: ${Money.format(r.renda)}") {
                Parte("Essenciais", r.essenciais, r.metaEssenciais, r.renda, fin.azul, true)
                Parte("Estilo de vida", r.estilo, r.metaEstilo, r.renda, fin.roxo, true)
                Parte("Futuro (aportes do mês)", r.futuro, r.metaFuturo, r.renda, fin.verde, false)
                LinhaValor(if (r.sobra >= 0) "Ainda sem destino" else "Acima da renda", Money.format(r.sobra), if (r.sobra >= 0) fin.texto2 else fin.vermelho)
            }
            val txt = when {
                r.sobra < 0 -> "Os gastos do mês passam da renda em ${Money.format(-r.sobra)}. Comece cortando em estilo de vida."
                r.futuro < r.metaFuturo && r.sobra > 0 -> "Dá para guardar mais ${Money.format(minOf(r.sobra, r.metaFuturo - r.futuro))} agora e chegar mais perto dos 20%."
                r.essenciais > r.metaEssenciais -> "Os essenciais passam de 50%. Vale renegociar aluguel, contas ou transporte."
                else -> "Sua divisão está dentro da referência."
            }
            Secao("O que fazer") { Text(txt) }
        }
        Secao("O que é essencial para você?") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                snap.cats.filter { it.tipo == TipoLanc.DESPESA }.forEach { c ->
                    val on = c.nome in snap.cfg.essenciaisAtuais
                    FilterChip(on, { vm.config { it.copy(essenciais = if (on) it.essenciaisAtuais - c.nome else it.essenciaisAtuais + c.nome) } }, { Text(c.nome) })
                }
            }
            Nota("As marcadas entram nos 50%. As outras, nos 30%. Inclui contas ainda não pagas. A renda usa a média dos últimos meses quando a deste mês ainda é menor.")
        }
    }
}

@Composable
private fun Parte(nome: String, valor: Long, meta: Long, renda: Long, cor: Color, teto: Boolean) {
    val fin = LocalFin.current
    val ok = if (teto) valor <= meta else valor >= meta
    Column(Modifier.padding(vertical = 8.dp)) {
        Row {
            Text(nome, Modifier.weight(1f))
            Text(Money.formatPct(Money.pct(valor, renda), 0), style = MaterialTheme.typography.titleMedium, color = if (ok) fin.verde else fin.ambar)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(progress = { (valor.toFloat() / renda).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp), color = cor, trackColor = fin.cardAlto)
        Nota("${Money.format(valor)} · referência: ${if (teto) "até" else "pelo menos"} ${Money.format(meta)}")
    }
}

@Composable
fun ReservaScreen(snap: Snapshot, vm: MainViewModel, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    var meses by rememberSaveable { mutableIntStateOf(6) }
    var editar by remember { mutableStateOf(false) }
    val custo = f.custoEssencial()
    val alvo = custo * meses
    val tem = snap.cfg.reserva
    Tela("Reserva de emergência", onVoltar) {
        Nota("Dinheiro para imprevistos, guardado onde dá para sacar rápido. A referência comum é de 3 a 6 meses de gastos essenciais; renda variável pede mais.")
        if (custo <= 0) Vazio("Faltam gastos essenciais", "Lance as despesas do mês ou marque o que é essencial no Raio-X 50-30-20.")
        else {
            Chips(listOf(3, 6, 12), meses, { "$it meses" }) { meses = it }
            Secao("Sua reserva") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Anel(if (alvo > 0) tem.toFloat() / alvo else 0f, fin.verde, "${Money.pct(tem, alvo).toInt().coerceAtMost(100)}%", "da meta")
                    Column(Modifier.weight(1f)) {
                        Text(Money.format(tem), style = MaterialTheme.typography.headlineSmall)
                        Nota("Cobre ${f.meses(tem, custo)} de gastos essenciais")
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinhaValor("Gasto essencial por mês", Money.format(custo))
                LinhaValor("Meta de $meses meses", Money.format(alvo), destaque = true)
                LinhaValor("Falta", Money.format((alvo - tem).coerceAtLeast(0)), if (tem >= alvo) fin.verde else fin.ambar)
            }
            if (tem < alvo) Secao("Quanto guardar por mês") {
                listOf(6, 12, 24).forEach { LinhaValor("Para completar em $it meses", Money.format((alvo - tem + it - 1) / it)) }
                Spacer(Modifier.height(8.dp))
                val existe = snap.metas.any { it.nome == NOME_RESERVA }
                Button(
                    onClick = { vm.salvarMeta(Meta(nome = NOME_RESERVA, alvo = alvo, acumulado = tem, prazo = f.hoje.plusMonths(12).toEpochDay(), criadaEm = f.hoje.toEpochDay())) },
                    enabled = !existe, modifier = Modifier.fillMaxWidth(),
                ) { Text(if (existe) "Já está nas suas metas" else "Criar meta para 12 meses") }
            }
        }
        OutlinedButton(onClick = { editar = true }, Modifier.fillMaxWidth()) { Text("Informar quanto já tenho") }
        Nota("É a mesma reserva protegida das Configurações: ela fica separada do saldo livre.")
    }
    if (editar) {
        var t by remember { mutableStateOf(Money.plain(tem)) }
        AlertDialog(
            onDismissRequest = { editar = false }, title = { Text("Minha reserva") }, text = { CampoValor("Valor guardado na conta", t, { t = it }) },
            confirmButton = { TextButton(enabled = Money.parse(t) != null, onClick = { Money.parse(t)?.let { v -> vm.config { it.copy(reserva = v) } }; editar = false }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { editar = false }) { Text("Cancelar") } },
        )
    }
}

private const val NOME_RESERVA = "Reserva de emergência (plano)"

private fun plural(n: Int, um: String, varios: String) = "$n " + if (n == 1) um else varios

private fun tempo(m: Int): String {
    val anos = m / 12
    val meses = m % 12
    return listOfNotNull(if (anos > 0) plural(anos, "ano", "anos") else null, if (meses > 0 || anos == 0) plural(meses, "mês", "meses") else null).joinToString(" e ")
}

@Composable
fun DividasScreen(snap: Snapshot, vm: MainViewModel, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val ds = snap.cfg.dividas
    var editar by remember { mutableStateOf<Int?>(null) }
    var extraDlg by remember { mutableStateOf(false) }
    Tela("Plano para quitar dívidas", onVoltar) {
        if (ds.isEmpty()) Vazio("Nenhuma dívida cadastrada", "Cadastre saldo, juros e parcela para ver em quanto tempo você quita e quanto paga de juros.")
        else {
            val av = remember(snap.cfg) { DividaCalc.simular(ds, snap.cfg.extraDividas, true) }
            val bn = remember(snap.cfg) { DividaCalc.simular(ds, snap.cfg.extraDividas, false) }
            Secao("Você deve ${Money.format(ds.sumOf { it.saldo })}") {
                ds.forEachIndexed { i, x ->
                    Row(Modifier.fillMaxWidth().clickable { editar = i }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(x.nome)
                            Nota("${Money.formatPct(x.jurosMes)} ao mês · parcela ${Money.format(x.parcela)}")
                        }
                        Text(Money.format(x.saldo), style = MaterialTheme.typography.labelLarge, color = fin.vermelho)
                    }
                }
            }
            Secao("Valor extra por mês", acao = { TextButton(onClick = { extraDlg = true }) { Text("Alterar") } }) {
                LinhaValor("Além das parcelas", Money.format(snap.cfg.extraDividas), destaque = true)
            }
            if (av == null || bn == null) Secao("Assim a dívida não acaba") { Text("Com estas parcelas, ela cresce ou leva mais de 50 anos. Aumente o valor extra ou renegocie.", color = fin.vermelho) }
            else {
                Plano("Avalanche", "Ataca primeiro os juros mais altos. Costuma pagar menos juros.", av, fin.azul)
                Plano("Bola de neve", "Quita primeiro a menor dívida. Ajuda a manter o ânimo.", bn, fin.roxo)
                val dif = bn.juros - av.juros
                Secao("Comparando") {
                    Text(if (dif > 0) "A avalanche economiza ${Money.format(dif)} em juros." else "No seu caso, as duas custam praticamente o mesmo. Escolha a que te anima mais.")
                }
                DividaCalc.simular(ds, 0, true).let { sem ->
                    if (snap.cfg.extraDividas > 0) Nota(if (sem == null) "Sem o valor extra, você não quitaria." else "O extra antecipa o fim em ${tempo((sem.meses - av.meses).coerceAtLeast(0))} e evita ${Money.format((sem.juros - av.juros).coerceAtLeast(0))} de juros.")
                }
            }
        }
        Button(onClick = { editar = -1 }, Modifier.fillMaxWidth()) { Text("Adicionar dívida") }
        Nota("Simulação com juros fixos e sem novas compras. Os valores não entram no seu saldo nem nas contas a pagar.")
    }
    editar?.let { i -> DialogoDivida(ds.getOrNull(i), { editar = null }, { n -> vm.config { c -> c.copy(dividas = if (i < 0) c.dividas + n else c.dividas.mapIndexed { k, v -> if (k == i) n else v }) } }) {
        vm.config { c -> c.copy(dividas = c.dividas.filterIndexed { k, _ -> k != i }) }
    } }
    if (extraDlg) {
        var t by remember { mutableStateOf(Money.plain(snap.cfg.extraDividas)) }
        AlertDialog(
            onDismissRequest = { extraDlg = false }, title = { Text("Extra por mês") }, text = { CampoValor("Valor", t, { t = it }) },
            confirmButton = { TextButton(enabled = Money.parse(t) != null, onClick = { Money.parse(t)?.let { v -> vm.config { it.copy(extraDividas = v) } }; extraDlg = false }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { extraDlg = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Plano(nome: String, texto: String, p: PlanoDividas, cor: Color) {
    Secao(nome, acao = { Etiqueta(tempo(p.meses), cor) }) {
        Nota(texto)
        LinhaValor("Juros até quitar", Money.format(p.juros))
        p.ordem.forEachIndexed { i, (n, m) -> LinhaValor("${i + 1}º $n", "em ${tempo(m)}") }
    }
}

@Composable
private fun DialogoDivida(d: Divida?, onFechar: () -> Unit, onSalvar: (Divida) -> Unit, onApagar: () -> Unit) {
    var nome by remember { mutableStateOf(d?.nome ?: "") }
    var saldo by remember { mutableStateOf(d?.let { Money.plain(it.saldo) } ?: "") }
    var juros by remember { mutableStateOf(d?.jurosMes?.toString()?.replace('.', ',') ?: "") }
    var parcela by remember { mutableStateOf(d?.let { Money.plain(it.parcela) } ?: "") }
    val j = if (juros.isBlank()) 0.0 else juros.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
    val s = Money.parse(saldo) ?: 0
    val p = Money.parse(parcela) ?: 0
    AlertDialog(
        onDismissRequest = onFechar, title = { Text(if (d == null) "Nova dívida" else "Editar dívida") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto("Nome (ex.: cartão)", nome, { nome = it.cortar(40) })
                CampoValor("Quanto falta pagar", saldo, { saldo = it })
                CampoNumero("Juros ao mês", juros, { juros = it }, sufixo = "%")
                CampoValor("Parcela ou mínimo por mês", parcela, { parcela = it })
            }
        },
        confirmButton = { TextButton(enabled = nome.isNotBlank() && s > 0 && p > 0 && j != null, onClick = { onSalvar(Divida(nome.trim(), s, j ?: 0.0, p)); onFechar() }) { Text("Salvar") } },
        dismissButton = {
            Row {
                if (d != null) TextButton(onClick = { onApagar(); onFechar() }) { Text("Apagar", color = LocalFin.current.vermelho) }
                TextButton(onClick = onFechar) { Text("Cancelar") }
            }
        },
    )
}

@Composable
fun DesafioScreen(snap: Snapshot, vm: MainViewModel, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val d = snap.cfg.desafio
    var passo by rememberSaveable { mutableStateOf("1,00") }
    var encerrar by remember { mutableStateOf(false) }
    Tela("Desafio das 52 semanas", onVoltar) {
        if (d == null) {
            Nota("Na primeira semana você guarda um valor; na segunda, o dobro dele; na terceira, o triplo, até a semana 52.")
            CampoValor("Valor da primeira semana", passo, { passo = it })
            val v = Money.parse(passo) ?: 0
            if (v in 1..1_000_000_00) {
                val x = Desafio(0, v)
                Secao("Em um ano") {
                    LinhaValor("Você junta", Money.format(x.total), fin.verde, destaque = true)
                    LinhaValor("Última semana", Money.format(x.valor(52)))
                }
                Button(onClick = { vm.config { it.copy(desafio = Desafio(LocalDate.now().toEpochDay(), v)) } }, Modifier.fillMaxWidth()) { Text("Começar hoje") }
            }
        } else {
            val atual = d.semanaAtual(LocalDate.now())
            Secao("Guardado") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Anel(if (d.total > 0) d.guardado.toFloat() / d.total else 0f, fin.verde, "${d.feitas.size}/52", "semanas")
                    Column(Modifier.weight(1f)) {
                        Text(Money.format(d.guardado), style = MaterialTheme.typography.headlineSmall)
                        Nota("de ${Money.format(d.total)}")
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinhaValor("Semana $atual (atual)", Money.format(d.valor(atual)), if (atual in d.feitas) fin.verde else fin.ambar)
                val atrasadas = (1 until atual).filter { it !in d.feitas }
                if (atrasadas.isNotEmpty()) LinhaValor(plural(atrasadas.size, "semana em aberto", "semanas em aberto"), Money.format(atrasadas.sumOf { d.valor(it) }), fin.ambar)
            }
            Secao("Toque na semana quando guardar") {
                (1..52).chunked(6).forEach { linha ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        linha.forEach { n ->
                            val feita = n in d.feitas
                            Box(
                                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (feita) fin.verde.copy(alpha = 0.3f) else if (n == atual) fin.azul.copy(alpha = 0.3f) else fin.cardAlto)
                                    .clickable { vm.config { c -> c.copy(desafio = c.desafio?.let { it.copy(feitas = if (n in it.feitas) it.feitas - n else it.feitas + n) }) } },
                                contentAlignment = Alignment.Center,
                            ) { Text(if (feita) "✓ $n" else "$n", style = MaterialTheme.typography.labelLarge) }
                        }
                        repeat(6 - linha.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Nota("Começou em ${LocalDate.ofEpochDay(d.inicio).br()}. Marcar a semana não mexe no saldo; se tirar o dinheiro da conta, registre um aporte.")
            TextButton(onClick = { encerrar = true }) { Text("Encerrar desafio", color = fin.vermelho) }
        }
    }
    if (encerrar) Confirmar("Encerrar desafio?", "As semanas marcadas serão apagadas.", "Encerrar", { vm.config { it.copy(desafio = null) } }, { encerrar = false })
}

@Composable
fun FixasScreen(snap: Snapshot, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val f = remember(snap) { Fin(snap) }
    val l = f.fixas()
    val mes = l.sumOf { it.second }
    Tela("Gastos fixos", onVoltar) {
        if (l.isEmpty()) Vazio("Nenhum gasto fixo", "Lance contas com recorrência mensal ou semanal, ou na categoria Assinaturas, para ver o peso delas no ano.")
        else {
            Secao("Quanto pesa") {
                LinhaValor("Por mês", Money.format(mes), destaque = true)
                LinhaValor("Por ano", Money.format(mes * 12), fin.vermelho, destaque = true)
                f.renda().let { if (it > 0) LinhaValor("Da sua renda", Money.formatPct(Money.pct(mes, it), 0)) }
            }
            Secao("Do maior para o menor") {
                l.forEach { (x, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(x.descricao)
                            Nota("${x.categoria} · ${Money.format(v * 12)} por ano")
                        }
                        Text(Money.format(v), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Nota("Pergunte em cada um: usei no último mês? Dá para trocar por um plano mais barato?")
        }
    }
}
