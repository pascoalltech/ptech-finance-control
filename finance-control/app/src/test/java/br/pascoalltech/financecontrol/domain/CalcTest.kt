package br.pascoalltech.financecontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipInputStream

class MoneyTest {
    @Test fun parse() {
        assertEquals(123456L, Money.parse("1.234,56"))
        assertEquals(123456L, Money.parse("1234,56"))
        assertEquals(123456L, Money.parse("1234.56"))
        assertEquals(123400000L, Money.parse("1.234.000"))
        assertEquals(500000L, Money.parse("5.000"))
        assertEquals(1000L, Money.parse("R$ 10"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-5"))
    }

    @Test fun format() {
        assertEquals("R$ 1.234,56", Money.format(123456))
        assertEquals("1.234,50", Money.plain(123450))
    }

    @Test fun splitInstallments() {
        val p = Money.split(10000, 3)
        assertEquals(listOf(3334L, 3333L, 3333L), p)
        assertEquals(10000L, p.sum())
    }
}

class BudgetTest {
    @Test fun exemploDaEspecificacao() {
        // Orçamento 3000, gastos 1500, pendentes 600, 15 dias restantes -> 60 por dia
        val hoje = LocalDate.of(2026, 6, 16) // junho tem 30 dias: 16..30 = 15 dias
        val r = BudgetCalc.compute(BudgetInput(hoje, 300000, 150000, 0, 60000))
        assertEquals(15, r.daysLeft)
        assertEquals(6000L, r.dailyLimit)
        assertEquals(90000L, r.remaining)
    }

    @Test fun recalculaDepoisDeGastarHoje() {
        val hoje = LocalDate.of(2026, 6, 16)
        val r = BudgetCalc.compute(BudgetInput(hoje, 300000, 150000, 10000, 60000))
        assertEquals(6000L, r.dailyLimit) // limite de hoje não muda
        assertEquals(-4000L, r.todayLeft) // passou 40 do limite
        assertEquals(5714L, r.dailyFromTomorrow) // (900-100)/14
    }

    @Test fun modoEconomiaReduzLimite() {
        val hoje = LocalDate.of(2026, 6, 16)
        val r = BudgetCalc.compute(BudgetInput(hoje, 300000, 150000, 0, 60000, savingsGoal = 30000))
        assertEquals(4000L, r.dailyLimit)
    }

    @Test fun limitadoPeloSaldo() {
        val hoje = LocalDate.of(2026, 6, 16)
        val r = BudgetCalc.compute(BudgetInput(hoje, 300000, 150000, 0, 60000, availableCash = 75000))
        assertTrue(r.limitedByCash)
        assertEquals(1000L, r.dailyLimit) // (750-600)/15
    }

    @Test fun mesesDeTamanhosDiferentes() {
        assertEquals(28, BudgetCalc.daysLeftInclToday(LocalDate.of(2026, 2, 1)))
        assertEquals(29, BudgetCalc.daysLeftInclToday(LocalDate.of(2028, 2, 1)))
        assertEquals(1, BudgetCalc.daysLeftInclToday(LocalDate.of(2026, 1, 31)))
        assertEquals(1, BudgetCalc.daysLeftInclToday(LocalDate.of(2026, 4, 30)))
    }

    @Test fun ultimoDiaDoMes() {
        val r = BudgetCalc.compute(BudgetInput(LocalDate.of(2026, 4, 30), 100000, 90000, 0, 0))
        assertEquals(10000L, r.dailyLimit)
        assertEquals(0L, r.dailyFromTomorrow)
    }

    @Test fun estourado() {
        val r = BudgetCalc.compute(BudgetInput(LocalDate.of(2026, 6, 10), 100000, 120000, 0, 0))
        assertEquals(0L, r.dailyLimit)
        assertEquals(BudgetStatus.ULTRAPASSADO, r.status)
    }

    @Test fun niveisDeAlerta() {
        assertEquals(0, BudgetCalc.alertLevel(49000, 100000))
        assertEquals(50, BudgetCalc.alertLevel(50000, 100000))
        assertEquals(70, BudgetCalc.alertLevel(84999, 100000))
        assertEquals(85, BudgetCalc.alertLevel(85000, 100000))
        assertEquals(100, BudgetCalc.alertLevel(130000, 100000))
        assertEquals(BudgetStatus.ATENCAO, BudgetCalc.status(70000, 100000))
        assertEquals(BudgetStatus.PROXIMO, BudgetCalc.status(90000, 100000))
        assertEquals(BudgetStatus.DENTRO, BudgetCalc.status(10000, 100000))
    }
}

class ProjectionTest {
    private fun r2(b: BigDecimal) = b.setScale(2, java.math.RoundingMode.HALF_EVEN).toDouble()

    @Test fun exemploDaEspecificacao() {
        val r = ProjectionCalc.project(ProjectionInput(BigDecimal("5000"), BigDecimal("500"), 0.8, PeriodoTaxa.MES, 24))
        assertEquals(19225.30, r2(r.grossTotal), 0.01)
        assertEquals(17000.0, r2(r.invested), 0.001)
        assertEquals(25, r.points.size)
    }

    @Test fun aporteNoInicioRendeMais() {
        val base = ProjectionInput(BigDecimal("0"), BigDecimal("100"), 1.0, PeriodoTaxa.MES, 12)
        val fim = ProjectionCalc.project(base).grossTotal
        val ini = ProjectionCalc.project(base.copy(contribAtStart = true)).grossTotal
        assertEquals(1268.25, r2(fim), 0.01)
        assertEquals(1280.93, r2(ini), 0.01)
    }

    @Test fun taxaAnualEquivalente() {
        val m = ProjectionCalc.monthlyRate(12.0, PeriodoTaxa.ANO)
        assertEquals(0.0094888, m, 1e-6)
        val r = ProjectionCalc.project(ProjectionInput(BigDecimal("1000"), BigDecimal.ZERO, 12.0, PeriodoTaxa.ANO, 12))
        assertEquals(1120.0, r2(r.grossTotal), 0.01)
    }

    @Test fun impostoSoSobreGanho() {
        val r = ProjectionCalc.project(ProjectionInput(BigDecimal("1000"), BigDecimal.ZERO, 12.0, PeriodoTaxa.ANO, 12, taxPct = 15.0))
        assertEquals(18.0, r2(r.tax), 0.01)
        assertEquals(1102.0, r2(r.netTotal), 0.01)
    }

    @Test fun cenarios() {
        val i = ProjectionInput(BigDecimal("1000"), BigDecimal("100"), 1.0, PeriodoTaxa.MES, 24)
        val c = ProjectionCalc.scenario(i, Cenario.CONSERVADOR).grossTotal
        val m = ProjectionCalc.scenario(i, Cenario.MODERADO).grossTotal
        val o = ProjectionCalc.scenario(i, Cenario.OTIMISTA).grossTotal
        assertTrue(c < m && m < o)
    }
}

class InvestTest {
    @Test fun aporteNaoEhLucro() {
        val hoje = LocalDate.of(2026, 12, 1)
        val movs = listOf(Movimento(100000, hoje.minusMonths(1)), Movimento(50000, hoje))
        val s = InvestCalc.summary(movs, 0.0, PeriodoTaxa.MES, 15.0, null, null, hoje)
        assertEquals(150000L, s.aportado)
        assertEquals(0L, s.lucroBruto)
        assertFalse(s.estimado)
    }

    @Test fun valorInformado() {
        val hoje = LocalDate.of(2026, 12, 1)
        val movs = listOf(Movimento(100000, hoje.minusMonths(6)), Movimento(10000, hoje.minusDays(2)))
        val s = InvestCalc.summary(movs, 0.0, PeriodoTaxa.MES, 15.0, 120000, hoje.minusDays(10), hoje)
        assertEquals(110000L, s.aportado)
        assertEquals(130000L, s.atual)
        assertEquals(20000L, s.lucroBruto)
        assertEquals(17000L, s.lucroLiquido)
    }

    @Test fun estimativaPelaTaxa() {
        val ini = LocalDate.of(2025, 1, 1)
        val hoje = LocalDate.of(2026, 1, 1)
        val s = InvestCalc.summary(listOf(Movimento(100000, ini)), 12.0, PeriodoTaxa.ANO, 0.0, null, null, hoje)
        assertTrue(s.estimado)
        assertEquals(112000.0, s.atual.toDouble(), 30.0)
    }

    @Test fun irRegressivo() {
        assertEquals(22.5, InvestCalc.irRegressivo(100), 0.0)
        assertEquals(15.0, InvestCalc.irRegressivo(800), 0.0)
    }
}

class GoalTest {
    @Test fun mensalNecessario() {
        val hoje = LocalDate.of(2026, 1, 1)
        val g = GoalCalc.compute(500000, 100000, LocalDate.of(2026, 11, 1), hoje.minusMonths(2), hoje)
        assertEquals(10, g.mesesRestantes)
        assertEquals(40000L, g.mensalNecessario)
        assertEquals(20.0, g.pct, 0.001)
        assertFalse(g.concluida)
    }

    @Test fun concluida() {
        val hoje = LocalDate.of(2026, 1, 1)
        val g = GoalCalc.compute(1000, 1500, null, hoje, hoje)
        assertTrue(g.concluida)
        assertEquals(100.0, g.pct, 0.0)
    }

    @Test fun atrasada() {
        val hoje = LocalDate.of(2026, 1, 1)
        // 100 em 10 meses = 10/mês; faltam 900 -> 90 meses, prazo em 3 meses
        val g = GoalCalc.compute(100000, 10000, hoje.plusMonths(3), hoje.minusMonths(10), hoje)
        assertTrue(g.atrasada)
    }
}

class RecurrenceTest {
    @Test fun fimDeMes() {
        val d = Recurrence.dates(LocalDate.of(2026, 1, 31), Recorrencia.MENSAL, 3)
        assertEquals(listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)), d)
        assertEquals(LocalDate.of(2028, 2, 29), Recurrence.dates(LocalDate.of(2028, 1, 31), Recorrencia.MENSAL, 2)[1])
    }

    @Test fun semanal() {
        assertEquals(LocalDate.of(2026, 1, 15), Recurrence.dates(LocalDate.of(2026, 1, 1), Recorrencia.SEMANAL, 3)[2])
    }
}

class ForecastTest {
    @Test fun fimDoMes() {
        assertEquals(100000L - 20000 + 50000 - 3000 * 10, Forecast.monthEnd(100000, 50000, 20000, 3000, 10))
        assertEquals(100000L + 5000 * 12, Forecast.future(100000, 5000, 12))
    }
}

class XlsxTest {
    @Test fun gera() {
        val out = ByteArrayOutputStream()
        Xlsx.write(out, listOf(Xlsx.Sheet("Lançamentos", listOf(listOf("Data", "Valor"), listOf("01/01/2026", 12.5)))))
        val names = mutableListOf<String>()
        ZipInputStream(out.toByteArray().inputStream()).use { z ->
            var e = z.nextEntry
            while (e != null) { names.add(e.name); e = z.nextEntry }
        }
        assertTrue(names.contains("xl/worksheets/sheet1.xml"))
        assertTrue(names.contains("[Content_Types].xml"))
    }
}
