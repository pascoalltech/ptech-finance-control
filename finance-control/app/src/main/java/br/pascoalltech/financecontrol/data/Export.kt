package br.pascoalltech.financecontrol.data

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.Xlsx
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Conteúdo de um relatório já filtrado, pronto para virar PDF ou Excel. */
data class Relatorio(
    val titulo: String,
    val periodo: String,
    val lancamentos: List<Lancamento>,
    val resumo: List<Pair<String, Long>>,
    val porCategoria: List<Pair<String, Long>>,
    val investimentos: List<List<String>>,
)

object Exportar {
    private val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun xlsx(out: OutputStream, r: Relatorio) {
        val lanc = listOf(listOf<Any?>("Data", "Tipo", "Descrição", "Categoria", "Forma de pagamento", "Status", "Valor (R$)", "Parcela", "Observação")) +
            r.lancamentos.sortedBy { it.data }.map {
                listOf<Any?>(
                    LocalDate.ofEpochDay(it.data).format(fmt), if (it.tipo == TipoLanc.RECEITA) "Receita" else "Despesa", it.descricao, it.categoria,
                    it.formaPagamento, it.status.rotulo(it.tipo), Money.fromCents(if (it.tipo == TipoLanc.RECEITA) it.valor else -it.valor).toPlainString().toBigDecimal(),
                    if (it.totalParcelas > 0) "${it.parcela}/${it.totalParcelas}" else "", it.observacao,
                )
            }
        val resumo = listOf(listOf<Any?>("Relatório", r.titulo), listOf<Any?>("Período", r.periodo), listOf<Any?>()) +
            r.resumo.map { listOf<Any?>(it.first, Money.fromCents(it.second)) } +
            listOf(listOf<Any?>(), listOf<Any?>("Despesas por categoria", "Valor (R$)")) +
            r.porCategoria.map { listOf<Any?>(it.first, Money.fromCents(it.second)) }
        val inv = listOf(listOf<Any?>("Investimento", "Tipo", "Aportado", "Valor atual", "Lucro bruto", "Rentabilidade")) + r.investimentos.map { it }
        Xlsx.write(out, listOf(Xlsx.Sheet("Resumo", resumo), Xlsx.Sheet("Lançamentos", lanc), Xlsx.Sheet("Investimentos", inv)))
    }

    fun pdf(out: OutputStream, r: Relatorio) {
        val doc = PdfDocument()
        val w = 595
        val h = 842
        val m = 40f
        val titulo = Paint().apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val sub = Paint().apply { textSize = 11f; color = 0xFF555555.toInt(); isAntiAlias = true }
        val txt = Paint().apply { textSize = 10f; isAntiAlias = true }
        val neg = Paint().apply { textSize = 10f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val linha = Paint().apply { color = 0xFFDDDDDD.toInt(); strokeWidth = 0.7f }
        val dir = Paint(txt).apply { textAlign = Paint.Align.RIGHT }
        var num = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun nova() {
            page?.let { doc.finishPage(it) }
            num++
            page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, num).create())
            y = m
            page!!.canvas.drawText("Ptech Finance Control · ${r.titulo} · página $num", m, h - 20f, sub)
        }
        fun precisa(esp: Float) { if (y + esp > h - m) nova() }
        fun c() = page!!.canvas
        nova()
        c().drawText(r.titulo, m, y + 18f, titulo); y += 30f
        c().drawText("Período: ${r.periodo}", m, y + 10f, sub); y += 26f
        c().drawText("Resumo", m, y + 12f, neg); y += 20f
        r.resumo.forEach { (k, v) ->
            precisa(16f)
            c().drawText(k, m, y + 10f, txt); c().drawText(Money.format(v), w - m, y + 10f, dir); y += 16f
        }
        y += 12f
        if (r.porCategoria.isNotEmpty()) {
            precisa(30f)
            c().drawText("Despesas por categoria", m, y + 12f, neg); y += 20f
            val total = r.porCategoria.sumOf { it.second }.coerceAtLeast(1)
            r.porCategoria.forEach { (k, v) ->
                precisa(16f)
                c().drawText(k, m, y + 10f, txt)
                c().drawRect(m + 150f, y + 2f, m + 150f + 220f * v / total, y + 11f, Paint().apply { color = 0xFF3B82F6.toInt() })
                c().drawText(Money.format(v) + "  (" + Money.formatPct(v * 100.0 / total, 0) + ")", w - m, y + 10f, dir)
                y += 16f
            }
            y += 12f
        }
        if (r.investimentos.isNotEmpty()) {
            precisa(30f)
            c().drawText("Investimentos", m, y + 12f, neg); y += 20f
            r.investimentos.forEach { l ->
                precisa(16f)
                c().drawText(l[0].take(30), m, y + 10f, txt)
                c().drawText(l[2], m + 260f, y + 10f, dir)
                c().drawText(l[3], m + 360f, y + 10f, dir)
                c().drawText(l[4], w - m, y + 10f, dir)
                y += 16f
            }
            y += 12f
        }
        precisa(40f)
        c().drawText("Lançamentos (${r.lancamentos.size})", m, y + 12f, neg); y += 20f
        r.lancamentos.sortedBy { it.data }.forEach { l ->
            precisa(15f)
            c().drawText(LocalDate.ofEpochDay(l.data).format(fmt), m, y + 10f, txt)
            c().drawText(l.descricao.take(34), m + 70f, y + 10f, txt)
            c().drawText(l.categoria.take(16), m + 285f, y + 10f, txt)
            c().drawText(l.status.rotulo(l.tipo), m + 380f, y + 10f, txt)
            c().drawText((if (l.tipo == TipoLanc.RECEITA) "+" else "−") + Money.format(l.valor), w - m, y + 10f, dir)
            c().drawLine(m, y + 14f, w - m, y + 14f, linha)
            y += 15f
        }
        page?.let { doc.finishPage(it) }
        doc.writeTo(out)
        doc.close()
    }
}
