@file:OptIn(ExperimentalMaterial3Api::class)

package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.data.Padroes
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.Recorrencia
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.CampoData
import br.pascoalltech.financecontrol.ui.components.CampoNumero
import br.pascoalltech.financecontrol.ui.components.CampoTexto
import br.pascoalltech.financecontrol.ui.components.CampoValor
import br.pascoalltech.financecontrol.ui.components.Chips
import br.pascoalltech.financecontrol.ui.components.Lista
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun LancamentoForm(snap: Snapshot, vm: MainViewModel, id: Long, tipoInicial: TipoLanc, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val escopo = rememberCoroutineScope()
    var original by remember { mutableStateOf<Lancamento?>(null) }
    var carregado by remember { mutableStateOf(id == 0L) }
    var tipo by remember { mutableStateOf(tipoInicial) }
    var descricao by remember { mutableStateOf("") }
    var valor by remember { mutableStateOf("") }
    var data by remember { mutableStateOf(LocalDate.now()) }
    var categoria by remember { mutableStateOf("") }
    var forma by remember { mutableStateOf(Padroes.FORMAS.first()) }
    var status by remember { mutableStateOf(StatusLanc.REALIZADO) }
    var recorrencia by remember { mutableStateOf(Recorrencia.UNICA) }
    var repeticoes by remember { mutableStateOf("12") }
    var parcelado by remember { mutableStateOf(false) }
    var parcelas by remember { mutableStateOf("2") }
    var obs by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf(false) }
    var duplicado by remember { mutableStateOf<Lancamento?>(null) }
    var apagar by remember { mutableStateOf(false) }
    var novaCat by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) {
            vm.lancamento(id)?.let { l ->
                original = l; tipo = l.tipo; descricao = l.descricao; valor = Money.plain(l.valor); data = l.dia; categoria = l.categoria
                forma = l.formaPagamento.ifBlank { Padroes.FORMAS.first() }; status = l.status; recorrencia = l.recorrencia; obs = l.observacao
            }
            carregado = true
        }
    }
    val cats = snap.cats.filter { it.tipo == tipo }.map { it.nome }
    if (carregado && categoria.isBlank() && cats.isNotEmpty()) categoria = cats.first()
    val editando = id != 0L

    fun montar(): Lancamento? {
        val v = Money.parse(valor)
        if (v == null || v == 0L || descricao.isBlank() || categoria.isBlank()) {
            erro = true
            return null
        }
        val base = original ?: Lancamento(tipo = tipo, descricao = "", valor = 0, data = 0, categoria = "", status = status)
        return base.copy(
            tipo = tipo, descricao = descricao.trim(), valor = v, data = data.toEpochDay(), categoria = categoria,
            formaPagamento = if (tipo == TipoLanc.DESPESA) forma else "", observacao = obs.trim(), status = status,
            recorrencia = if (editando) base.recorrencia else if (parcelado) Recorrencia.UNICA else recorrencia,
        )
    }

    fun gravar(l: Lancamento) {
        val rep = repeticoes.toIntOrNull()?.coerceIn(2, 120) ?: 12
        val parc = if (parcelado && tipo == TipoLanc.DESPESA && !editando) (parcelas.toIntOrNull() ?: 1).coerceIn(1, 120) else 1
        vm.salvarLancamento(l, rep, parc)
        onVoltar()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editando) "Editar lançamento" else if (tipo == TipoLanc.RECEITA) "Nova receita" else "Nova despesa") },
                navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = { if (editando) IconButton(onClick = { apagar = true }) { Icon(Icons.Filled.Delete, "Apagar") } },
            )
        },
    ) { pad ->
        if (!carregado) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!editando) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(TipoLanc.DESPESA, TipoLanc.RECEITA).forEachIndexed { i, t ->
                        SegmentedButton(selected = tipo == t, onClick = { tipo = t; status = StatusLanc.REALIZADO; categoria = "" }, shape = SegmentedButtonDefaults.itemShape(i, 2)) {
                            Text(if (t == TipoLanc.DESPESA) "Despesa" else "Receita")
                        }
                    }
                }
            }
            CampoTexto("Descrição", descricao, { descricao = it; erro = false }, erro = erro && descricao.isBlank())
            CampoValor(if (parcelado) "Valor total da compra" else "Valor", valor, { valor = it; erro = false }, erro = erro && (Money.parse(valor) ?: 0) == 0L)
            CampoData("Data", data, { if (it != null) data = it })
            Lista("Categoria", categoria, cats, { categoria = it }, extra = "+ Nova categoria" to { novaCat = true })
            if (tipo == TipoLanc.DESPESA) Lista("Forma de pagamento", forma, Padroes.FORMAS, { forma = it })
            Text("Status", style = MaterialTheme.typography.labelLarge)
            Chips(StatusLanc.entries, status, { it.rotulo(tipo) }) { status = it }
            Text(
                when (status) {
                    StatusLanc.REALIZADO -> if (tipo == TipoLanc.RECEITA) "Já está na conta: entra no saldo." else "Já saiu da conta: sai do saldo e conta no orçamento."
                    StatusLanc.PENDENTE -> if (tipo == TipoLanc.RECEITA) "A receber: não entra no saldo até ser marcada como recebida." else "Conta a pagar: já reduz o limite diário."
                    StatusLanc.PREVISTO -> if (tipo == TipoLanc.RECEITA) "Previsão: usada no planejamento, nunca como dinheiro disponível." else "Gasto previsto: já reduz o limite diário."
                },
                style = MaterialTheme.typography.labelMedium, color = fin.texto2,
            )
            if (!editando) {
                Text("Recorrência", style = MaterialTheme.typography.labelLarge)
                Chips(Recorrencia.entries, recorrencia, { it.rotulo }) { recorrencia = it; if (it != Recorrencia.UNICA) parcelado = false }
                if (recorrencia != Recorrencia.UNICA) {
                    CampoNumero("Quantas vezes lançar", repeticoes, { repeticoes = it.filter { c -> c.isDigit() } }, sufixo = if (recorrencia == Recorrencia.MENSAL) "meses" else "semanas")
                    Text("As próximas ocorrências entram como ${if (tipo == TipoLanc.RECEITA) "previstas" else "pendentes"}.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                }
                if (tipo == TipoLanc.DESPESA && recorrencia == Recorrencia.UNICA) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Compra parcelada", Modifier.weight(1f))
                        Switch(checked = parcelado, onCheckedChange = { parcelado = it })
                    }
                    if (parcelado) {
                        CampoNumero("Número de parcelas", parcelas, { parcelas = it.filter { c -> c.isDigit() } }, sufixo = "x")
                        val v = Money.parse(valor) ?: 0
                        val n = parcelas.toIntOrNull()?.coerceIn(1, 120) ?: 1
                        if (v > 0) Text("$n parcelas de ${Money.format(Money.split(v, n).last())} (uma por mês)", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                    }
                }
            } else if (original?.grupo != null) {
                Text(
                    if ((original?.totalParcelas ?: 0) > 0) "Parcela ${original?.parcela} de ${original?.totalParcelas}. A alteração vale só para esta parcela."
                    else "Lançamento recorrente. A alteração vale só para esta ocorrência.",
                    style = MaterialTheme.typography.labelMedium, color = fin.texto2,
                )
            }
            OutlinedTextField(value = obs, onValueChange = { obs = it }, label = { Text("Observação (opcional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (erro) Text("Preencha descrição, valor e categoria.", color = fin.vermelho)
            Button(
                onClick = {
                    val l = montar() ?: return@Button
                    escopo.launch { if (vm.duplicado(l)) duplicado = l else gravar(l) }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Salvar") }
            Spacer(Modifier.height(40.dp))
        }
    }

    duplicado?.let { l ->
        AlertDialog(
            onDismissRequest = { duplicado = null },
            title = { Text("Possível duplicidade") },
            text = { Text("Já existe um lançamento \"${l.descricao}\" de ${Money.format(l.valor)} nesta data. Salvar mesmo assim?") },
            confirmButton = { TextButton(onClick = { duplicado = null; gravar(l) }) { Text("Salvar mesmo assim") } },
            dismissButton = { TextButton(onClick = { duplicado = null }) { Text("Cancelar") } },
        )
    }
    if (apagar) {
        val o = original
        AlertDialog(
            onDismissRequest = { apagar = false },
            title = { Text("Apagar lançamento?") },
            text = { Text(if (o?.grupo != null) "Este lançamento faz parte de uma série. O que deseja apagar?" else "Esta ação não pode ser desfeita.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { o?.let { vm.apagarLancamento(it, false) }; apagar = false; onVoltar() }) { Text(if (o?.grupo != null) "Só este" else "Apagar") }
                    if (o?.grupo != null) TextButton(onClick = { vm.apagarLancamento(o, true); apagar = false; onVoltar() }) { Text("Este e os próximos") }
                }
            },
            dismissButton = { TextButton(onClick = { apagar = false }) { Text("Cancelar") } },
        )
    }
    if (novaCat) DialogoCategoria(null, vm, tipoNovo = tipo, onCriada = { categoria = it }) { novaCat = false }
}
