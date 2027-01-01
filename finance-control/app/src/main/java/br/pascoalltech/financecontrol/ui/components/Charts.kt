package br.pascoalltech.financecontrol.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class Serie(val nome: String, val cor: Color, val valores: List<Long>)
data class Fatia(val nome: String, val valor: Long, val cor: Color)

@Composable
fun Legenda(itens: List<Pair<String, Color>>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        itens.forEach { (n, c) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c))
                Spacer(Modifier.width(6.dp))
                Text(n, style = MaterialTheme.typography.labelMedium, color = LocalFin.current.texto2)
            }
        }
    }
}

/** Barras agrupadas; toque numa coluna para ver os valores. */
@Composable
fun BarrasAgrupadas(rotulos: List<String>, series: List<Serie>, altura: Int = 170) {
    val fin = LocalFin.current
    var sel by remember(rotulos) { mutableIntStateOf(rotulos.lastIndex) }
    val maxV = max(1L, series.flatMap { it.valores }.maxOfOrNull { abs(it) } ?: 1L)
    Column {
        Legenda(series.map { it.nome to it.cor })
        Spacer(Modifier.height(8.dp))
        if (sel in rotulos.indices) {
            Text(
                rotulos[sel].ifBlank { "Dia ${sel + 1}" } + ": " + series.joinToString("  ·  ") { it.nome + " " + Money.format(it.valores.getOrElse(sel) { 0 }) },
                style = MaterialTheme.typography.labelMedium, maxLines = 2,
            )
            Spacer(Modifier.height(6.dp))
        }
        Canvas(
            Modifier.fillMaxWidth().height(altura.dp).pointerInput(rotulos) {
                detectTapGestures { p ->
                    if (rotulos.isNotEmpty()) sel = ((p.x / size.width) * rotulos.size).toInt().coerceIn(0, rotulos.lastIndex)
                }
            }
        ) {
            val n = rotulos.size
            if (n == 0) return@Canvas
            val grupo = size.width / n
            val pad = grupo * 0.18f
            val bw = (grupo - pad * 2) / max(1, series.size)
            for (k in 0..3) {
                val y = size.height * k / 4f
                drawLine(fin.linha, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            for (i in 0 until n) {
                if (i == sel) drawRoundRect(fin.cardAlto, Offset(grupo * i, 0f), Size(grupo, size.height), CornerRadius(8f, 8f))
                series.forEachIndexed { si, s ->
                    val v = abs(s.valores.getOrElse(i) { 0 })
                    val h = size.height * (v.toFloat() / maxV)
                    if (h > 0f) drawRoundRect(s.cor, Offset(grupo * i + pad + bw * si + 1f, size.height - h), Size(bw - 2f, h), CornerRadius(5f, 5f))
                }
            }
        }
        if (rotulos.size <= 12) {
            Row(Modifier.fillMaxWidth()) {
                rotulos.forEachIndexed { i, r ->
                    Text(
                        r, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Clip,
                        style = MaterialTheme.typography.labelMedium, color = if (i == sel) MaterialTheme.colorScheme.onSurface else fin.texto2,
                    )
                }
            }
        } else {
            // Muitas colunas (dias do mês): mostra só alguns rótulos, espaçados.
            val marcas = rotulos.indices.filter { rotulos[it].isNotBlank() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                marcas.forEach { Text(rotulos[it], style = MaterialTheme.typography.labelMedium, color = fin.texto2, maxLines = 1) }
            }
        }
    }
}

/** Linhas (ex.: patrimônio); toque para ver o valor de um ponto. */
@Composable
fun Linhas(rotulos: List<String>, series: List<Serie>, altura: Int = 160, area: Boolean = true) {
    val fin = LocalFin.current
    var sel by remember(rotulos) { mutableIntStateOf(rotulos.lastIndex) }
    val todos = series.flatMap { it.valores }
    val minV = min(0L, todos.minOrNull() ?: 0L)
    val maxV = max(minV + 1, todos.maxOrNull() ?: 1L)
    Column {
        Legenda(series.map { it.nome to it.cor })
        Spacer(Modifier.height(8.dp))
        if (sel in rotulos.indices) {
            Text(rotulos[sel] + ": " + series.joinToString("  ·  ") { it.nome + " " + Money.format(it.valores.getOrElse(sel) { 0 }) }, style = MaterialTheme.typography.labelMedium, maxLines = 2)
            Spacer(Modifier.height(6.dp))
        }
        Canvas(
            Modifier.fillMaxWidth().height(altura.dp).pointerInput(rotulos) {
                detectTapGestures { p ->
                    if (rotulos.size > 1) sel = ((p.x / size.width) * (rotulos.size - 1) + 0.5f).toInt().coerceIn(0, rotulos.lastIndex)
                }
            }
        ) {
            val n = rotulos.size
            if (n == 0) return@Canvas
            fun x(i: Int) = if (n == 1) size.width / 2 else size.width * i / (n - 1)
            fun y(v: Long) = size.height - size.height * ((v - minV).toFloat() / (maxV - minV)) * 0.94f
            for (k in 0..3) {
                val yy = size.height * k / 4f
                drawLine(fin.linha, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            if (minV < 0) drawLine(fin.texto2, Offset(0f, y(0)), Offset(size.width, y(0)), strokeWidth = 1.5f)
            series.forEachIndexed { si, s ->
                val path = Path()
                s.valores.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
                if (area && si == 0 && s.valores.size > 1) {
                    val fill = Path().apply {
                        addPath(path)
                        lineTo(x(s.valores.lastIndex), size.height)
                        lineTo(x(0), size.height)
                        close()
                    }
                    drawPath(fill, s.cor.copy(alpha = 0.15f))
                }
                drawPath(path, s.cor, style = Stroke(width = 5f))
                if (sel in s.valores.indices) drawCircle(s.cor, 9f, Offset(x(sel), y(s.valores[sel])))
            }
            if (sel in 0 until n) drawLine(fin.texto2.copy(alpha = 0.5f), Offset(x(sel), 0f), Offset(x(sel), size.height), strokeWidth = 1.5f)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val passo = max(1, rotulos.size / 6)
            rotulos.forEachIndexed { i, r ->
                if (i % passo == 0 || i == rotulos.lastIndex) Text(r, style = MaterialTheme.typography.labelMedium, color = fin.texto2, maxLines = 1)
            }
        }
    }
}

/** Rosca com a lista de fatias ao lado. */
@Composable
fun Rosca(fatias: List<Fatia>, centro: String, subtitulo: String) {
    val fin = LocalFin.current
    val total = fatias.sumOf { it.valor }.coerceAtLeast(1)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(140.dp)) {
                var ini = -90f
                val stroke = 30f
                drawArc(fin.cardAlto, 0f, 360f, false, topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                fatias.forEach { f ->
                    val ang = 360f * f.valor / total
                    drawArc(f.cor, ini, max(0f, ang - 1.5f), false, topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                    ini += ang
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centro, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(subtitulo, style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fatias.take(7).forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(f.cor))
                    Spacer(Modifier.width(6.dp))
                    Text(f.nome, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Money.formatPct(f.valor * 100.0 / total, 0), style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                }
            }
        }
    }
}

/** Barra horizontal com rótulo, valor e limite opcional. */
@Composable
fun BarraValor(nome: String, valor: Long, maximo: Long, cor: Color, limite: Long = 0, detalhe: String? = null) {
    val fin = LocalFin.current
    val excedido = limite > 0 && valor > limite
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(nome, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                detalhe ?: (Money.format(valor) + if (limite > 0) " / " + Money.format(limite) else ""),
                style = MaterialTheme.typography.labelLarge, color = if (excedido) fin.vermelho else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(5.dp))
        val ref = if (limite > 0) max(limite, valor) else max(1L, maximo)
        Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)).background(fin.cardAlto)) {
            Box(Modifier.fillMaxWidth((valor.toFloat() / ref).coerceIn(0f, 1f)).height(9.dp).clip(RoundedCornerShape(5.dp)).background(if (excedido) fin.vermelho else cor))
        }
    }
}

/** Barra de progresso do orçamento: pago + comprometido. */
@Composable
fun BarraOrcamento(gasto: Long, comprometido: Long, orcamento: Long) {
    val fin = LocalFin.current
    val ref = max(1L, max(orcamento, gasto + comprometido)).toFloat()
    val corGasto = if (gasto + comprometido > orcamento && orcamento > 0) fin.vermelho else fin.azul
    Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(fin.cardAlto)) {
        Row(Modifier.fillMaxWidth()) {
            val g = (gasto / ref).coerceIn(0f, 1f)
            val c = (comprometido / ref).coerceIn(0f, 1f - g)
            if (g > 0f) Box(Modifier.weight(g).height(14.dp).background(corGasto))
            if (c > 0f) Box(Modifier.weight(c).height(14.dp).background(fin.ambar))
            if (1f - g - c > 0.001f) Spacer(Modifier.weight(1f - g - c))
        }
    }
}
