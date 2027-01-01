package br.pascoalltech.financecontrol.domain

import java.text.Normalizer
import java.time.LocalDate
import kotlin.math.roundToLong

/** Dívida: saldo e parcela em centavos, juros em % ao mês. */
data class Divida(val nome: String, val saldo: Long, val jurosMes: Double, val parcela: Long)

data class PlanoDividas(val meses: Int, val juros: Long, val ordem: List<Pair<String, Int>>)

object DividaCalc {
    private const val LIMITE = 600

    /**
     * Simula mês a mês: paga a parcela de todas e põe o extra (mais as parcelas já liberadas) em uma só.
     * Avalanche: maior juro primeiro. Bola de neve: menor saldo primeiro. Null se nunca quita.
     */
    fun simular(dividas: List<Divida>, extra: Long, avalanche: Boolean): PlanoDividas? {
        val lista = dividas.filter { it.saldo > 0 }
        if (lista.isEmpty()) return PlanoDividas(0, 0, emptyList())
        val ordem = lista.indices.sortedWith(
            if (avalanche) compareByDescending<Int> { lista[it].jurosMes }.thenBy { lista[it].saldo }
            else compareBy<Int> { lista[it].saldo }.thenByDescending { lista[it].jurosMes }
        )
        val saldo = LongArray(lista.size) { lista[it].saldo }
        val total = lista.sumOf { it.parcela } + extra
        val fim = mutableListOf<Pair<String, Int>>()
        var juros = 0L
        for (mes in 1..LIMITE) {
            for (i in saldo.indices) if (saldo[i] > 0) {
                val j = (saldo[i] * lista[i].jurosMes / 100).roundToLong()
                saldo[i] += j
                juros += j
                if (saldo[i] > 1_000_000_000_000_00L) return null
            }
            var caixa = total
            fun pagar(i: Int, quanto: Long) {
                val p = minOf(quanto, saldo[i], caixa)
                if (p <= 0) return
                saldo[i] -= p
                caixa -= p
                if (saldo[i] == 0L) fim += lista[i].nome to mes
            }
            for (i in ordem) pagar(i, lista[i].parcela)
            for (i in ordem) pagar(i, caixa)
            if (saldo.all { it == 0L }) return PlanoDividas(mes, juros, fim)
        }
        return null
    }
}

/** Desafio das 52 semanas: guarda passo × número da semana. */
data class Desafio(val inicio: Long, val passo: Long, val feitas: Set<Int> = emptySet()) {
    fun valor(semana: Int): Long = passo * semana
    val guardado: Long get() = feitas.sumOf { valor(it) }
    val total: Long get() = passo * SEMANAS * (SEMANAS + 1) / 2
    fun semanaAtual(hoje: LocalDate): Int = (((hoje.toEpochDay() - inicio) / 7) + 1).toInt().coerceIn(1, SEMANAS)

    companion object {
        const val SEMANAS = 52
    }
}

/** Divisão 50-30-20 da renda do mês. */
data class RaioX(val renda: Long, val essenciais: Long, val estilo: Long, val futuro: Long) {
    val sobra: Long get() = renda - essenciais - estilo - futuro
    val metaEssenciais: Long get() = renda * 50 / 100
    val metaEstilo: Long get() = renda * 30 / 100
    val metaFuturo: Long get() = renda * 20 / 100
}

object Essenciais {
    val PADRAO = setOf("Moradia", "Alimentação", "Transporte", "Saúde", "Educação")
}

enum class Veredito(val titulo: String) { SIM("Pode comprar"), CUIDADO("Dá, mas com cuidado"), NAO("Melhor não agora") }

data class AnaliseCompra(val veredito: Veredito, val parcela: Long, val livreDepois: Long, val horasTrabalho: Double?, val motivos: List<String>)

object CompraCalc {
    private const val HORAS_MES = 220.0

    /**
     * livre: saldo menos reserva. aPagar: contas pendentes do mês. sobraMes: quanto costuma sobrar por mês.
     * restoOrcamento: quanto ainda cabe no orçamento (null = sem orçamento).
     */
    fun analisar(valor: Long, parcelas: Int, livre: Long, aPagar: Long, sobraMes: Long, restoOrcamento: Long?, renda: Long): AnaliseCompra {
        val n = parcelas.coerceAtLeast(1)
        val parcela = Money.split(valor, n).first()
        val depois = livre - aPagar - parcela
        val nao = mutableListOf<String>()
        val cuidado = mutableListOf<String>()
        if (depois < 0) nao += "Faltariam ${Money.format(-depois)} para pagar as contas do mês sem usar a reserva."
        if (n > 1 && parcela > sobraMes) nao += "A parcela de ${Money.format(parcela)} é maior que os ${Money.format(sobraMes.coerceAtLeast(0))} que costumam sobrar por mês."
        if (restoOrcamento != null && parcela > restoOrcamento) cuidado += "Passa do que ainda cabe no orçamento do mês (${Money.format(restoOrcamento.coerceAtLeast(0))})."
        if (n > 1 && parcela * 2 > sobraMes) cuidado += "A parcela usa mais da metade do que costuma sobrar por mês."
        if (n > 1) cuidado += "Compromete $n meses."
        val v = when {
            nao.isNotEmpty() -> Veredito.NAO
            cuidado.any { !it.startsWith("Compromete") } -> Veredito.CUIDADO
            else -> Veredito.SIM
        }
        val motivos = nao + cuidado + if (v == Veredito.SIM) listOf("Cabe no dinheiro livre, já descontadas as contas do mês e a reserva.") else emptyList()
        return AnaliseCompra(v, parcela, depois, if (renda > 0) valor / (renda / HORAS_MES) else null, motivos)
    }
}

data class Rapido(val tipo: TipoLanc, val descricao: String, val valor: Long, val data: LocalDate, val categoria: String)

/**
 * Entende frases curtas como "mercado 45,90", "uber 23 ontem" e "recebi 200 freela".
 * Na dúvida sobre o valor, ou se for parcela ou data futura, devolve null: melhor não lançar do que lançar errado.
 */
object LancamentoRapido {
    private val NUMERO = Regex("""(r\$\s*)?(?<![\w.,])(\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)(?![.,]?\d)(\s*mil\b)?(\s*(?:reais|real|contos?)\b)?(?!\w)""", RegexOption.IGNORE_CASE)
    private val DATA = Regex("""\b(\d{1,2})/(\d{1,2})(?:/(\d{4}|\d{2}))?\b|\bdia\s+(\d{1,2})\b(?![.,]\d)""", RegexOption.IGNORE_CASE)
    private val NAO_SEI = Regex("""\d\s*x\b|\bparcel|\bvezes\b|centavo|\bmilh|\d\s+\d{3}(?!\d)|amanha|\d/\d|\bmes que vem\b|passad[oa]\b|\bproxim|\b(segunda|terca|quarta|quinta|sexta|sabado|domingo)\b""")
    private val SAIDA = Regex("""\b(paguei|gastei|comprei)\b""")
    private val SALARIO = Regex("""\bsalario\b""")

    /** Número ou "e ..." logo depois do valor: "2 mil e 500", "5 reais e 50". */
    private val RESTO = Regex("""^\s*(e\s|\d)""", RegexOption.IGNORE_CASE)
    private val ENTRADA = Regex("""\b(receb\w*|ganhei|vendi|vendas?|entrou|reembolso|me pagaram|me pagou)\b""")
    private val SOLTAS = setOf("gastei", "paguei", "comprei", "recebi", "ganhei", "entrou", "no", "na", "de", "do", "da", "em", "com", "hoje", "ontem", "anteontem", "um", "uma", "o", "a")
    private val PALAVRAS = listOf(
        "Alimentação" to listOf("mercado", "supermercado", "ifood", "lanche", "almoco", "jantar", "restaurante", "padaria", "pizza", "cafe", "acougue", "feira", "hamburguer", "comida", "acai"),
        "Transporte" to listOf("uber", "99", "gasolina", "combustivel", "onibus", "metro", "estacionamento", "pedagio", "etanol", "oficina", "taxi"),
        "Moradia" to listOf("aluguel", "luz", "energia", "agua", "gas", "condominio", "iptu"),
        "Saúde" to listOf("farmacia", "remedio", "medico", "consulta", "dentista", "exame", "academia"),
        "Assinaturas" to listOf("netflix", "spotify", "internet", "celular", "prime", "disney", "assinatura", "youtube"),
        "Lazer" to listOf("cinema", "show", "bar", "cerveja", "viagem", "jogo", "festa", "praia"),
        "Educação" to listOf("curso", "livro", "escola", "faculdade"),
        "Compras" to listOf("roupa", "tenis", "sapato", "shopee", "amazon", "presente", "loja"),
        "Salário" to listOf("salario"),
        "Vendas" to listOf("vendi", "venda"),
        "Comissões" to listOf("comissao"),
        "Renda extra" to listOf("freela", "freelance", "bico", "extra"),
    )

    fun simples(t: String): String = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    /** categorias: nomes existentes por tipo. anteriores: descrição simplificada -> categoria já usada. */
    fun ler(texto: String, hoje: LocalDate, categorias: Map<TipoLanc, List<String>>, anteriores: Map<Pair<TipoLanc, String>, String> = emptyMap()): Rapido? {
        val d = DATA.find(texto)
        val semData = if (d == null) texto else texto.removeRange(d.range)
        val norm = simples(semData)
        if (NAO_SEI.containsMatchIn(norm)) return null
        val achados = NUMERO.findAll(semData).toList()
        val marcados = achados.filter { m -> listOf(1, 3, 4).any { m.groupValues[it].isNotBlank() } }
        val comCentavos = achados.filter { ',' in it.groupValues[2] || Regex("\\.\\d{1,2}$").containsMatchIn(it.groupValues[2]) }
        val num = when {
            marcados.isNotEmpty() -> marcados.singleOrNull()
            comCentavos.isNotEmpty() -> comCentavos.singleOrNull()
            else -> achados.singleOrNull()
        } ?: return null
        if (RESTO.containsMatchIn(semData.substring(num.range.last + 1))) return null
        val lido = Money.parse(num.groupValues[2]) ?: return null
        val valor = if (num.groupValues[3].isNotBlank()) lido * 1000 else lido
        if (valor <= 0 || valor > 1_000_000_000_00L) return null
        val saiu = SAIDA.containsMatchIn(norm)
        val entrou = ENTRADA.containsMatchIn(norm)
        if (saiu && entrou) return null
        val tipo = if (entrou || (!saiu && SALARIO.containsMatchIn(norm))) TipoLanc.RECEITA else TipoLanc.DESPESA
        val data = when {
            d != null -> dataDita(d, hoje) ?: return null
            Regex("\\banteontem\\b").containsMatchIn(norm) -> hoje.minusDays(2)
            Regex("\\bontem\\b").containsMatchIn(norm) -> hoje.minusDays(1)
            else -> hoje
        }
        var palavras = semData.removeRange(num.range).trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        palavras = palavras.filterNot { simples(it) in setOf("hoje", "ontem", "anteontem") }
        while (palavras.isNotEmpty() && simples(palavras.first()) in SOLTAS) palavras = palavras.drop(1)
        while (palavras.isNotEmpty() && simples(palavras.last()) in SOLTAS) palavras = palavras.dropLast(1)
        val nomes = categorias[tipo].orEmpty()
        if (nomes.isEmpty()) return null
        val descricao = palavras.joinToString(" ").replaceFirstChar { it.uppercase() }.ifBlank { if (tipo == TipoLanc.RECEITA) "Receita" else "Despesa" }
        // Sem o valor: "59,99" não pode virar o app 99.
        val fichas = simples(semData.removeRange(num.range)).split(Regex("[^a-z0-9]+")).toSet()
        val categoria = anteriores[tipo to simples(descricao)]?.takeIf { it in nomes }
            ?: nomes.firstOrNull { simples(it) in fichas }
            ?: PALAVRAS.firstOrNull { (c, p) -> c in nomes && p.any { it in fichas } }?.first
            ?: nomes.firstOrNull { it.startsWith("Outros") } ?: nomes.first()
        return Rapido(tipo, descricao, valor, data, categoria)
    }

    /** Data dita na frase; null se não existe ou ainda não chegou. */
    private fun dataDita(m: MatchResult, hoje: LocalDate): LocalDate? {
        val (dia, mes, ano, soDia) = m.destructured
        val r = runCatching {
            if (soDia.isNotEmpty()) hoje.withDayOfMonth(soDia.toInt())
            else if (ano.isNotEmpty()) LocalDate.of(ano.toInt().let { if (it < 100) 2000 + it else it }, mes.toInt(), dia.toInt())
            else LocalDate.of(hoje.year, mes.toInt(), dia.toInt()).let { if (it.isAfter(hoje.plusMonths(6))) it.minusYears(1) else it }
        }.getOrNull()
        return r?.takeIf { !it.isAfter(hoje) }
    }
}

/** Corta sem partir um emoji ao meio. */
fun String.cortar(n: Int): String = take(n).let { if (it.length == n && it.last().isHighSurrogate()) it.dropLast(1) else it }
