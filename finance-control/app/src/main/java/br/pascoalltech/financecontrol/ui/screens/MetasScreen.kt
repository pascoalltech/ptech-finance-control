@file:OptIn(ExperimentalMaterial3Api::class)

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.data.Meta
import br.pascoalltech.financecontrol.domain.GoalCalc
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.CampoData
import br.pascoalltech.financecontrol.ui.components.CampoTexto
import br.pascoalltech.financecontrol.ui.components.CampoValor
import br.pascoalltech.financecontrol.ui.components.Etiqueta
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.components.Vazio
import br.pascoalltech.financecontrol.ui.components.br
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun MetasScreen(snap: Snapshot, vm: MainViewModel) {
    val fin = LocalFin.current
    var editar by remember { mutableStateOf<Meta?>(null) }
    var nova by remember { mutableStateOf(false) }
    var somar by remember { mutableStateOf<Pair<Meta, Boolean>?>(null) }
    val hoje = LocalDate.now()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Metas", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                Button(onClick = { nova = true }) { Text("+ Meta") }
            }
        }
        if (snap.metas.isNotEmpty()) item {
            val alvo = snap.metas.sumOf { it.alvo }
            val acc = snap.metas.sumOf { minOf(it.acumulado, it.alvo) }
            Secao("Todas as metas") {
                Text(Money.format(acc) + " de " + Money.format(alvo), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Progresso(if (alvo == 0L) 0f else acc.toFloat() / alvo, fin.verde)
                val mensal = snap.metas.mapNotNull { m -> m.prazo?.let { GoalCalc.compute(m.alvo, m.acumulado, LocalDate.ofEpochDay(it), LocalDate.ofEpochDay(m.criadaEm), hoje).mensalNecessario } }.sum()
                if (mensal > 0) LinhaValor("Para cumprir os prazos, guarde por mês", Money.format(mensal), fin.azul)
            }
        }
        if (snap.metas.isEmpty()) item {
            Vazio("Nenhuma meta ainda", "Crie objetivos como reserva de emergência, viagem ou um computador novo e acompanhe o progresso.") {
                Button(onClick = { nova = true }) { Text("Criar meta") }
            }
        }
        items(snap.metas, key = { it.id }) { m ->
            val st = GoalCalc.compute(m.alvo, m.acumulado, m.prazo?.let { LocalDate.ofEpochDay(it) }, LocalDate.ofEpochDay(m.criadaEm), hoje)
            Secao(m.nome, acao = {
                when {
                    st.concluida -> Etiqueta("Concluída", fin.verde)
                    st.atrasada -> Etiqueta("Fora do ritmo", fin.ambar)
                    m.prazo != null -> Etiqueta("No ritmo", fin.azul)
                }
            }) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Money.format(m.acumulado), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(Money.formatPct(st.pct, 0), style = MaterialTheme.typography.titleLarge, color = fin.verde)
                }
                Text("de " + Money.format(m.alvo), style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(8.dp))
                Progresso((st.pct / 100).toFloat(), if (st.concluida) fin.verde else fin.azul)
                Spacer(Modifier.height(8.dp))
                if (!st.concluida) {
                    LinhaValor("Falta", Money.format(st.falta))
                    m.prazo?.let { LinhaValor("Prazo", LocalDate.ofEpochDay(it).br() + " (${st.mesesRestantes} meses)") }
                    st.mensalNecessario?.let { LinhaValor("Necessário por mês", Money.format(it), fin.azul) }
                    LinhaValor("Previsão de conclusão", st.previsaoConclusao?.let { YearMonth.from(it).let { ym -> ym.monthValue.toString().padStart(2, '0') + "/" + ym.year } } ?: "sem ritmo ainda")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { somar = m to true }, Modifier.weight(1f)) { Text("Guardar") }
                    FilledTonalButton(onClick = { somar = m to false }, Modifier.weight(1f)) { Text("Retirar") }
                    TextButton(onClick = { editar = m }) { Text("Editar") }
                }
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
    if (nova) MetaDialog(null, vm) { nova = false }
    editar?.let { MetaDialog(it, vm) { editar = null } }
    somar?.let { (m, add) ->
        var v by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { somar = null },
            title = { Text(if (add) "Guardar na meta" else "Retirar da meta") },
            text = { CampoValor("Valor", v, { v = it }) },
            confirmButton = {
                TextButton(onClick = {
                    val x = Money.parse(v)
                    if (x != null && x > 0) { vm.somarMeta(m, if (add) x else -x); somar = null }
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { somar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Progresso(p: Float, cor: androidx.compose.ui.graphics.Color) {
    Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(LocalFin.current.cardAlto)) {
        Box(Modifier.fillMaxWidth(p.coerceIn(0f, 1f)).height(12.dp).clip(RoundedCornerShape(6.dp)).background(cor))
    }
}

@Composable
private fun MetaDialog(m: Meta?, vm: MainViewModel, onFechar: () -> Unit) {
    var nome by remember { mutableStateOf(m?.nome ?: "") }
    var alvo by remember { mutableStateOf(m?.alvo?.let { Money.plain(it) } ?: "") }
    var acc by remember { mutableStateOf(m?.acumulado?.let { Money.plain(it) } ?: "") }
    var prazo by remember { mutableStateOf<LocalDate?>(m?.prazo?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now().plusMonths(12)) }
    var apagar by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(if (m == null) "Nova meta" else "Editar meta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto("Nome", nome, { nome = it })
                CampoValor("Valor desejado", alvo, { alvo = it })
                CampoValor("Já guardado", acc, { acc = it })
                CampoData("Prazo", prazo, { prazo = it }, opcional = true)
                if (m != null) TextButton(onClick = { apagar = true }) { Text("Excluir meta", color = LocalFin.current.vermelho) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = Money.parse(alvo)
                if (nome.isBlank() || a == null || a == 0L) return@TextButton
                val base = m ?: Meta(nome = "", alvo = 0, acumulado = 0, criadaEm = LocalDate.now().toEpochDay())
                vm.salvarMeta(base.copy(nome = nome.trim(), alvo = a, acumulado = Money.parse(acc) ?: 0, prazo = prazo?.toEpochDay()))
                onFechar()
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
    if (apagar && m != null) AlertDialog(
        onDismissRequest = { apagar = false },
        title = { Text("Excluir ${m.nome}?") },
        text = { Text("Esta ação não pode ser desfeita.") },
        confirmButton = { TextButton(onClick = { vm.apagarMeta(m.id); apagar = false; onFechar() }) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { apagar = false }) { Text("Cancelar") } },
    )
}
