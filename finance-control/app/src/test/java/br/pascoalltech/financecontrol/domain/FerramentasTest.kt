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
        assertEquals(Rapido(TipoLanc.DESPESA, "2 pizzas", 8000, hoje.minusDays(2), "Outros"), ler("2 pizzas 80 anteontem"))
        assertEquals(1050L, ler("café 10.50")!!.valor)
        assertEquals("Despesa", ler("30")!!.descricao)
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
