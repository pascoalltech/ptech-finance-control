package br.pascoalltech.financecontrol.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Valores monetários são guardados em centavos (Long) para evitar erros de ponto flutuante. */
object Money {
    val BR: Locale = Locale("pt", "BR")

    /** Acima disso é engano de digitação (R$ 10 bilhões). */
    private val MAXIMO = BigDecimal("10000000000")

    fun format(cents: Long): String {
        val nf = NumberFormat.getCurrencyInstance(BR)
        return nf.format(BigDecimal.valueOf(cents, 2)).replace('\u00A0', ' ')
    }

    fun formatSigned(cents: Long): String =
        (if (cents > 0) "+ " else if (cents < 0) "− " else "") + format(abs(cents))

    /** Valor sem símbolo, para preencher campos: 1234.5 -> "1.234,50". */
    fun plain(cents: Long): String {
        val nf = NumberFormat.getNumberInstance(BR)
        nf.minimumFractionDigits = 2
        nf.maximumFractionDigits = 2
        return nf.format(BigDecimal.valueOf(cents, 2))
    }

    /** Aceita "1.234,56", "1234,56", "1234.56", "R$ 10". Retorna null se inválido ou negativo. */
    fun parse(text: String): Long? {
        var s = text.replace("R$", "").replace(" ", "").replace("\u00A0", "").trim()
        if (s.isEmpty()) return null
        if (s.contains(',')) {
            s = s.replace(".", "").replace(',', '.')
        } else if (s.count { it == '.' } > 1) {
            s = s.replace(".", "")
        } else if (s.contains('.')) {
            val dec = s.substringAfter('.')
            if (dec.length == 3) s = s.replace(".", "")
        }
        return try {
            val v = BigDecimal(s)
            if (v.signum() < 0 || v > MAXIMO) null else toCents(v)
        } catch (e: NumberFormatException) {
            null
        }
    }

    fun toCents(v: BigDecimal): Long = v.setScale(2, RoundingMode.HALF_EVEN).movePointRight(2).longValueExact()

    fun fromCents(c: Long): BigDecimal = BigDecimal.valueOf(c, 2)

    /** Divide um total em parcelas; a diferença de centavos fica na primeira. */
    fun split(total: Long, n: Int): List<Long> {
        require(n >= 1)
        val base = total / n
        val resto = total - base * n
        return List(n) { if (it == 0) base + resto else base }
    }

    fun pct(part: Long, total: Long): Double = if (total == 0L) 0.0 else part.toDouble() / total.toDouble() * 100.0

    fun formatPct(v: Double, casas: Int = 1): String =
        String.format(BR, "%.${casas}f%%", v)
}
