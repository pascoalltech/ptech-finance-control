@file:OptIn(ExperimentalMaterial3Api::class)

package br.pascoalltech.financecontrol.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

val FMT_DATA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
val FMT_CURTA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

fun LocalDate.br(): String = format(FMT_DATA)

fun YearMonth.nome(): String =
    month.getDisplayName(TextStyle.FULL, Money.BR).replaceFirstChar { it.uppercase() } + " de " + year

fun YearMonth.curto(): String =
    month.getDisplayName(TextStyle.SHORT, Money.BR).replace(".", "").replaceFirstChar { it.uppercase() }

@Composable
fun Secao(titulo: String, modifier: Modifier = Modifier, acao: (@Composable () -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = LocalFin.current.card),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                acao?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            conteudo()
        }
    }
}

@Composable
fun Indicador(rotulo: String, valor: String, modifier: Modifier = Modifier, cor: Color = MaterialTheme.colorScheme.onSurface, nota: String? = null) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = LocalFin.current.card)) {
        Column(Modifier.padding(14.dp)) {
            Text(rotulo, style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(valor, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = cor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (nota != null) Text(nota, style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2, maxLines = 2)
        }
    }
}

@Composable
fun LinhaValor(rotulo: String, valor: String, cor: Color = MaterialTheme.colorScheme.onSurface, destaque: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(rotulo, style = MaterialTheme.typography.bodyMedium, color = LocalFin.current.texto2, modifier = Modifier.weight(1f))
        Text(valor, style = if (destaque) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, color = cor)
    }
}

@Composable
fun SeletorMes(mes: YearMonth, onMudar: (YearMonth) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMudar(mes.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior") }
        Text(mes.nome(), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = { onMudar(mes.plusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês") }
    }
}

@Composable
fun <T> Chips(opcoes: List<T>, selecionado: T, rotulo: (T) -> String, onSel: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opcoes.forEach { o -> FilterChip(selected = o == selecionado, onClick = { onSel(o) }, label = { Text(rotulo(o)) }) }
    }
}

@Composable
fun CampoValor(rotulo: String, texto: String, onTexto: (String) -> Unit, modifier: Modifier = Modifier, erro: Boolean = false) {
    OutlinedTextField(
        value = texto,
        onValueChange = { t -> onTexto(t.filter { it.isDigit() || it == ',' || it == '.' }) },
        label = { Text(rotulo) },
        prefix = { Text("R$ ") },
        isError = erro,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun CampoNumero(rotulo: String, texto: String, onTexto: (String) -> Unit, modifier: Modifier = Modifier, sufixo: String? = null) {
    OutlinedTextField(
        value = texto,
        onValueChange = { t -> onTexto(t.filter { it.isDigit() || it == ',' || it == '.' }) },
        label = { Text(rotulo) },
        suffix = if (sufixo != null) { { Text(sufixo) } } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun CampoTexto(rotulo: String, texto: String, onTexto: (String) -> Unit, modifier: Modifier = Modifier, erro: Boolean = false) {
    OutlinedTextField(value = texto, onValueChange = onTexto, label = { Text(rotulo) }, isError = erro, singleLine = true, modifier = modifier.fillMaxWidth())
}

/** Campo de data com calendário. */
@Composable
fun CampoData(rotulo: String, data: LocalDate?, onData: (LocalDate?) -> Unit, modifier: Modifier = Modifier, opcional: Boolean = false) {
    var aberto by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = data?.br() ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(rotulo) },
            trailingIcon = { Icon(Icons.Filled.DateRange, null) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(4.dp)).clickable { aberto = true })
    }
    if (aberto) {
        val st = rememberDatePickerState(initialSelectedDateMillis = (data ?: LocalDate.now()).toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { aberto = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let { onData(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) }
                    aberto = false
                }) { Text("OK") }
            },
            dismissButton = {
                Row {
                    if (opcional) TextButton(onClick = { onData(null); aberto = false }) { Text("Sem data") }
                    TextButton(onClick = { aberto = false }) { Text("Cancelar") }
                }
            },
        ) { DatePicker(state = st) }
    }
}

/** Lista suspensa simples (sem APIs experimentais de âncora). */
@Composable
fun Lista(rotulo: String, valor: String, opcoes: List<String>, onSel: (String) -> Unit, modifier: Modifier = Modifier, extra: Pair<String, () -> Unit>? = null) {
    var aberto by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = valor, onValueChange = {}, readOnly = true, label = { Text(rotulo) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) }, modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { aberto = true })
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            opcoes.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { onSel(o); aberto = false }) }
            if (extra != null) DropdownMenuItem(text = { Text(extra.first, color = MaterialTheme.colorScheme.primary) }, onClick = { aberto = false; extra.second() })
        }
    }
}

@Composable
fun Confirmar(titulo: String, texto: String, confirmar: String, onConfirmar: () -> Unit, onFechar: () -> Unit, extra: Pair<String, () -> Unit>? = null) {
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = { onConfirmar(); onFechar() }) { Text(confirmar) } },
        dismissButton = {
            Row {
                if (extra != null) TextButton(onClick = { extra.second(); onFechar() }) { Text(extra.first) }
                TextButton(onClick = onFechar) { Text("Cancelar") }
            }
        },
    )
}

@Composable
fun Etiqueta(texto: String, cor: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(cor.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(texto, color = cor, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Vazio(titulo: String, texto: String, acoes: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LocalFin.current.card).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = LocalFin.current.texto2)
        Spacer(Modifier.height(12.dp))
        acoes()
    }
}

@Composable
fun Espaco(h: Int = 12) = Spacer(Modifier.height(h.dp))

@Composable
fun EspacoL(w: Int = 12) = Spacer(Modifier.width(w.dp))
