package br.pascoalltech.financecontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FerramentasTest {
    private val hoje = LocalDate.of(2027, 1, 10)
    private val cats = mapOf(
        TipoLanc.DESPESA to listOf("Moradia", "Alimentação", "Transporte", "Lazer", "Outros"),
        TipoLanc.RECEITA to listOf("Salário", "Renda extra", "Vendas", "Outros recebimentos"),
    )
    private fun ler(t: String) = LancamentoRapido.ler(t, hoje, cats)

    @Test
    fun rapidoEntendeFrasesComuns() {
        assertEquals(Rapido(TipoLanc.DESPESA, "Mercado", 4590, hoje, "Alimentação"), ler("mercado 45,90"))
        assertEquals(Rapido(TipoLanc.DESPESA, "Uber", 2300, hoje.minusDays(1), "Transporte"), ler("uber 23 ontem"))
        assertEquals(Rapido(TipoLanc.DESPESA, "Aluguel", 123456, hoje, "Moradia"), ler("paguei aluguel R$ 1.234,56"))
        assertEquals(Rapido(TipoLanc.RECEITA, "Freela", 20000, hoje, "Renda extra"), ler("recebi 200 de freela"))
        assertEquals(Rapido(TipoLanc.DESPESA, "2 pizzas", 8000, hoje.minusDays(2), "Outros"), ler("2 pizzas R$ 80 anteontem"))
        assertEquals(1050L, ler("café 10.50")!!.valor)
        assertEquals("Despesa", ler("30")!!.descricao)
    }

    @Test
    fun rapidoNaoConfundePrecoComApp99() {
        val c = mapOf(TipoLanc.DESPESA to listOf("Transporte", "Compras", "Saúde", "Assinaturas", "Lazer", "Outros"))
        fun cat(t: String) = LancamentoRapido.ler(t, hoje, c)!!.categoria
        assertEquals("Compras", cat("roupa 59,99"))
        assertEquals("Assinaturas", cat("netflix 39,99"))
        assertEquals("Saúde", cat("remédio 15,99"))
        assertEquals("Lazer", cat("cinema 99"))
        assertEquals("Transporte", cat("99 pop 18,50"))
    }

    @Test
    fun rapidoPreferePararAErrarOValor() {
        for (t in listOf("tv 1200 em 10x", "tv 10 x 120", "mercado 50 2 pizzas", "mercado 1 234,56", "cafe 5 reais e 50 centavos", "aluguel 1200 dia 25", "aluguel 1200 12/01", "casa 1 milhão",
            "boleto 34191790010104351004791020150008291070026000", "x 92233720368547758", "x 99999999999999999", "luz 80 amanhã", "x 10 31/02", "a 1,50 b 2,50")) assertNull(t, ler(t))
        assertEquals(120_000L to LocalDate.of(2027, 1, 5), ler("aluguel 1200 dia 5")!!.let { it.valor to it.data })
        assertEquals(LocalDate.of(2026, 12, 28), ler("aluguel 1200 28/12")!!.data)
        assertEquals(200_000L, ler("carro 2 mil")!!.valor)
        assertEquals(150_000L, ler("carro 1,5 mil reais")!!.valor)
        assertEquals(5_000L, ler("lanche 50reais")!!.valor)
        assertEquals(120_000L, ler("iphone15 1200")!!.valor)
        assertEquals(TipoLanc.DESPESA, ler("paguei salario da faxineira 200")!!.tipo)
        assertEquals(TipoLanc.RECEITA, ler("salário 3000")!!.tipo)
    }

    @Test
    fun rapidoSeparaEntradaDeSaida() {
        for ((t, v) in listOf("recebi pagamento 500" to 50_000L, "recebi pagamento do cliente R$ 1.500,00" to 150_000L, "pagamento recebido 500" to 50_000L,
            "recebi 300 pra pagar a luz" to 30_000L, "me pagaram 100" to 10_000L, "reembolso 50" to 5_000L, "venda 50" to 5_000L, "salário 3000" to 300_000L)) {
            assertEquals(t, TipoLanc.RECEITA to v, ler(t)!!.let { it.tipo to it.valor })
        }
        for (t in listOf("paguei 50 de luz", "gastei 20 no bar", "pagamento da luz 80", "comprei pão 10")) assertEquals(t, TipoLanc.DESPESA, ler(t)!!.tipo)
        assertNull(ler("paguei 50 e recebi"))
        assertNull(ler("recebi e paguei 50"))
    }

    @Test
    fun rapidoNaoCortaValorPorExtenso() {
        for (t in listOf("carro 2 mil e 500", "carro 2 mil 500", "carro 2 mil e quinhentos", "café 5 reais e 50", "x 5 conto e 50", "R$ 2 e 50 pão", "luz 80 mês que vem", "luz 80 mês passado", "bar 30 sexta")) assertNull(t, ler(t))
        assertEquals(2_590L, ler("almoço do dia 25,90")!!.valor)
    }

    @Test
    fun valorAbsurdoNaoDerrubaOApp() {
        assertNull(Money.parse("9".repeat(60)))
        assertNull(Money.parse("99999999999999999"))
        assertEquals(1_000_000_000_000L, Money.parse("10000000000"))
    }

    @Test
    fun corteNaoParteEmoji() {
        assertEquals("a", "a🍧".cortar(2))
        assertEquals("a🍧", "a🍧b".cortar(3))
    }

    @Test
    fun rapidoRecusaSemValor() {
        assertNull(ler("mercado"))
        assertNull(ler("mercado 0"))
        assertNull(ler(""))
    }

    @Test
    fun rapidoAprendeCategoriaAnterior() {
        val r = LancamentoRapido.ler("padoca do zé 12", hoje, cats, mapOf((TipoLanc.DESPESA to "padoca do ze") to "Lazer"))
        assertEquals("Lazer", r!!.categoria)
    }

    @Test
    fun dividaSemJurosTemContaExata() {
        val p = DividaCalc.simular(listOf(Divida("A", 100_000, 0.0, 10_000)), 15_000, true)!!
        assertEquals(4, p.meses)
        assertEquals(0L, p.juros)
    }

    @Test
    fun avalancheEconomizaJurosEBolaDeNeveComecaPelaMenor() {
        val d = listOf(Divida("Cartão", 500_000, 12.0, 65_000), Divida("Loja", 80_000, 2.0, 10_000), Divida("Banco", 300_000, 4.0, 20_000))
        val av = DividaCalc.simular(d, 30_000, true)!!
        val bn = DividaCalc.simular(d, 30_000, false)!!
        assertTrue(av.juros <= bn.juros)
        assertEquals("Loja", bn.ordem.first().first)
        assertEquals(3, av.ordem.size)
        assertEquals(av.meses, av.ordem.last().second)
    }

    @Test
    fun dividaQueSoCresceNaoQuita() {
        assertNull(DividaCalc.simular(listOf(Divida("X", 100_000, 10.0, 5_000)), 0, true))
        assertNotNull(DividaCalc.simular(listOf(Divida("X", 100_000, 10.0, 5_000)), 10_000, true))
        assertEquals(0, DividaCalc.simular(emptyList(), 0, true)!!.meses)
    }

    @Test
    fun desafioClassicoSoma1378() {
        val d = Desafio(hoje.toEpochDay(), 100, setOf(1, 2, 52))
        assertEquals(137_800L, d.total)
        assertEquals(5_500L, d.guardado)
        assertEquals(1, d.semanaAtual(hoje.plusDays(6)))
        assertEquals(2, d.semanaAtual(hoje.plusDays(7)))
        assertEquals(52, d.semanaAtual(hoje.plusYears(3)))
        assertEquals(1, d.semanaAtual(hoje.minusDays(3)))
    }

    @Test
    fun compraRespeitaContasReservaESobra() {
        fun a(v: Long, n: Int = 1, livre: Long = 200_000, pagar: Long = 50_000, sobra: Long = 40_000, orc: Long? = 100_000) = CompraCalc.analisar(v, n, livre, pagar, sobra, orc, 220_000)
        assertEquals(Veredito.SIM, a(20_000).veredito)
        assertEquals(10.0, a(10_000).horasTrabalho!!, 0.001)
        assertEquals(Veredito.NAO, a(160_000).veredito)
        assertEquals(Veredito.CUIDADO, a(120_000).veredito)
        assertEquals(Veredito.NAO, a(500_000, 10).veredito)
        assertEquals(Veredito.CUIDADO, a(250_000, 10).veredito)
        assertEquals(Veredito.SIM, a(100_000, 10).veredito)
    }
}
