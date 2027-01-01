package br.pascoalltech.financecontrol.data

import androidx.room.withTransaction
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.PeriodoTaxa
import br.pascoalltech.financecontrol.domain.Recorrencia
import br.pascoalltech.financecontrol.domain.Recurrence
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.TipoRendimento
import java.time.LocalDate
import java.util.UUID

object Padroes {
    val DESPESAS = listOf("Moradia", "Alimentação", "Transporte", "Saúde", "Lazer", "Compras", "Educação", "Assinaturas", "Outros")
    val RECEITAS = listOf("Salário", "Renda extra", "Serviços", "Comissões", "Vendas", "Outros recebimentos")
    val FORMAS = listOf("Pix", "Débito", "Crédito", "Dinheiro", "Boleto", "Transferência")
    val TIPOS_INVEST = listOf("CDB", "Tesouro Direto", "Poupança", "Fundos de investimento", "Renda variável", "Ações", "Fundos imobiliários", "Outros")
}

class Repository(private val db: AppDatabase, val settings: SettingsStore) {
    val lancDao = db.lancamentos()
    val catDao = db.categorias()
    val orcDao = db.orcamentos()
    val invDao = db.investimentos()
    val metaDao = db.metas()

    suspend fun garantirCategorias() {
        if (catDao.todas().isEmpty()) {
            catDao.inserirTodas(
                Padroes.DESPESAS.map { Categoria(nome = it, tipo = TipoLanc.DESPESA) } +
                    Padroes.RECEITAS.map { Categoria(nome = it, tipo = TipoLanc.RECEITA) }
            )
        }
    }

    suspend fun existeIgual(l: Lancamento): Boolean =
        lancDao.contarIguais(l.tipo, l.valor, l.data, l.descricao, l.id) > 0

    /**
     * Salva um lançamento novo, gerando as ocorrências da recorrência ou as parcelas.
     * A primeira ocorrência usa o status escolhido; as futuras ficam como "previsto" (receita) ou "pendente" (despesa).
     */
    suspend fun adicionar(base: Lancamento, repeticoes: Int, parcelas: Int) {
        val futuro = if (base.tipo == TipoLanc.RECEITA) StatusLanc.PREVISTO else StatusLanc.PENDENTE
        val inicio = base.dia
        when {
            parcelas > 1 -> {
                val g = UUID.randomUUID().toString()
                val valores = Money.split(base.valor, parcelas)
                val datas = Recurrence.installmentDates(inicio, parcelas)
                lancDao.inserirTodas(datas.mapIndexed { i, d ->
                    base.copy(
                        id = 0, valor = valores[i], data = d.toEpochDay(), grupo = g, parcela = i + 1, totalParcelas = parcelas,
                        recorrencia = Recorrencia.UNICA, status = if (i == 0) base.status else futuro,
                    )
                })
            }
            base.recorrencia != Recorrencia.UNICA -> {
                val g = UUID.randomUUID().toString()
                val datas = Recurrence.dates(inicio, base.recorrencia, repeticoes)
                lancDao.inserirTodas(datas.mapIndexed { i, d ->
                    base.copy(id = 0, data = d.toEpochDay(), grupo = g, status = if (i == 0) base.status else futuro)
                })
            }
            else -> lancDao.inserir(base.copy(id = 0))
        }
    }

    private suspend fun LancamentoDao.inserirTodas(l: List<Lancamento>) = inserirTodos(l)

    suspend fun atualizar(l: Lancamento) = lancDao.atualizar(l)

    suspend fun apagar(l: Lancamento, futurosDoGrupo: Boolean) {
        if (futurosDoGrupo && l.grupo != null) lancDao.apagarGrupoAPartirDe(l.grupo, l.data) else lancDao.apagar(l)
    }

    suspend fun marcarRealizado(l: Lancamento) = lancDao.atualizar(l.copy(status = StatusLanc.REALIZADO))

    // Categorias
    suspend fun novaCategoria(nome: String, tipo: TipoLanc, limite: Long) {
        catDao.inserir(Categoria(nome = nome.trim(), tipo = tipo, limite = limite, personalizada = true))
    }

    suspend fun salvarCategoria(antiga: Categoria, nova: Categoria) {
        catDao.atualizar(nova)
        if (antiga.nome != nova.nome) {
            lancDao.renomearCategoria(antiga.nome, nova.nome, nova.tipo)
            if (nova.tipo == TipoLanc.DESPESA && antiga.nome in settings.atual().essenciaisAtuais) {
                settings.alterar { it.copy(essenciais = it.essenciaisAtuais - antiga.nome + nova.nome) }
            }
        }
    }

    suspend fun apagarCategoria(c: Categoria) = catDao.apagar(c)

    // Orçamento
    suspend fun salvarOrcamento(mes: Int, valor: Long) = orcDao.salvar(Orcamento(mes, valor))
    suspend fun removerOrcamentoDoMes(mes: Int) = orcDao.apagar(mes)

    // Investimentos
    suspend fun novoInvestimento(i: Investimento, capitalInicial: Long, debitaSaldo: Boolean): Long = db.withTransaction {
        val id = invDao.inserir(i)
        if (capitalInicial > 0) invDao.inserirAporte(Aporte(investimentoId = id, valor = capitalInicial, data = i.dataInicial, debitaSaldo = debitaSaldo, demo = i.demo))
        id
    }

    suspend fun atualizarInvestimento(i: Investimento) = invDao.atualizar(i)

    suspend fun apagarInvestimento(id: Long) = db.withTransaction {
        invDao.apagarAportesDe(id)
        invDao.apagarHistoricoDe(id)
        invDao.apagar(id)
    }

    suspend fun movimentar(invId: Long, valor: Long, data: LocalDate, debitaSaldo: Boolean) {
        invDao.inserirAporte(Aporte(investimentoId = invId, valor = valor, data = data.toEpochDay(), debitaSaldo = debitaSaldo))
    }

    suspend fun apagarMovimento(a: Aporte) = invDao.apagarAporte(a)

    suspend fun informarValorAtual(inv: Investimento, valor: Long, data: LocalDate) = db.withTransaction {
        invDao.atualizar(inv.copy(valorAtual = valor, valorAtualData = data.toEpochDay()))
        invDao.inserirHistorico(HistoricoInvest(investimentoId = inv.id, data = data.toEpochDay(), valor = valor))
    }

    // Metas
    suspend fun salvarMeta(m: Meta) = if (m.id == 0L) metaDao.inserir(m) else { metaDao.atualizar(m); m.id }
    suspend fun apagarMeta(id: Long) = metaDao.apagar(id)

    // Dados demonstrativos
    suspend fun temDemo(): Boolean = lancDao.contarDemo() > 0

    suspend fun carregarDemo() = db.withTransaction {
        if (lancDao.contarDemo() > 0) return@withTransaction
        garantirCategorias()
        val hoje = LocalDate.now()
        val ini = hoje.withDayOfMonth(1)
        val lista = mutableListOf<Lancamento>()
        fun add(tipo: TipoLanc, desc: String, reais: Int, d: LocalDate, cat: String, forma: String = "Pix", rec: Recorrencia = Recorrencia.UNICA) {
            val st = if (d.isAfter(hoje)) (if (tipo == TipoLanc.RECEITA) StatusLanc.PREVISTO else StatusLanc.PENDENTE) else StatusLanc.REALIZADO
            lista.add(Lancamento(tipo = tipo, descricao = desc, valor = reais * 100L, data = d.toEpochDay(), categoria = cat, formaPagamento = forma, status = st, recorrencia = rec, demo = true))
        }
        for (m in 5 downTo 0) {
            val base = ini.minusMonths(m.toLong())
            fun dia(n: Int) = base.withDayOfMonth(minOf(n, base.lengthOfMonth()))
            val v = (m * 37) % 120
            add(TipoLanc.RECEITA, "Salário", 5200, dia(5), "Salário", "Transferência", Recorrencia.MENSAL)
            if (m % 2 == 0) add(TipoLanc.RECEITA, "Projeto freelance", 800 + v, dia(18), "Renda extra")
            add(TipoLanc.DESPESA, "Aluguel", 1400, dia(10), "Moradia", "Boleto", Recorrencia.MENSAL)
            add(TipoLanc.DESPESA, "Energia e água", 210 + v / 3, dia(12), "Moradia", "Boleto", Recorrencia.MENSAL)
            add(TipoLanc.DESPESA, "Internet e streaming", 140, dia(15), "Assinaturas", "Crédito", Recorrencia.MENSAL)
            add(TipoLanc.DESPESA, "Mercado", 380 + v, dia(3), "Alimentação", "Débito")
            add(TipoLanc.DESPESA, "Mercado", 290 + v / 2, dia(17), "Alimentação", "Débito")
            add(TipoLanc.DESPESA, "Combustível", 220, dia(8), "Transporte", "Crédito")
            add(TipoLanc.DESPESA, "Restaurante", 95 + v / 4, dia(21), "Alimentação", "Crédito")
            add(TipoLanc.DESPESA, "Cinema", 70, dia(24), "Lazer", "Pix")
            if (m == 2) add(TipoLanc.DESPESA, "Consulta médica", 250, dia(14), "Saúde")
            if (m == 1) add(TipoLanc.DESPESA, "Tênis", 330, dia(26), "Compras", "Crédito")
        }
        val proxMes = ini.plusMonths(1)
        add(TipoLanc.RECEITA, "Salário", 5200, proxMes.withDayOfMonth(5), "Salário", "Transferência", Recorrencia.MENSAL)
        add(TipoLanc.DESPESA, "Aluguel", 1400, proxMes.withDayOfMonth(10), "Moradia", "Boleto", Recorrencia.MENSAL)
        lancDao.inserirTodos(lista)
        if (orcDao.todos().none { it.mes == 0 }) orcDao.salvar(Orcamento(0, 300000))
        val cdb = invDao.inserir(Investimento(nome = "CDB Banco Digital", tipo = "CDB", instituicao = "Banco Digital", dataInicial = ini.minusMonths(6).toEpochDay(), taxa = 11.5, periodoTaxa = PeriodoTaxa.ANO, rendimento = TipoRendimento.FIXO, liquidez = "Diária (D+0)", ir = 17.5, aporteMensal = 50000, demo = true))
        for (m in 6 downTo 0) invDao.inserirAporte(Aporte(investimentoId = cdb, valor = if (m == 6) 300000 else 50000, data = ini.minusMonths(m.toLong()).plusDays(5).toEpochDay(), demo = true))
        val tes = invDao.inserir(Investimento(nome = "Tesouro Selic", tipo = "Tesouro Direto", instituicao = "Corretora", dataInicial = ini.minusMonths(10).toEpochDay(), taxa = 0.9, periodoTaxa = PeriodoTaxa.MES, rendimento = TipoRendimento.FIXO, liquidez = "D+1", ir = 15.0, demo = true))
        invDao.inserirAporte(Aporte(investimentoId = tes, valor = 400000, data = ini.minusMonths(10).toEpochDay(), demo = true))
        val acoes = invDao.inserir(Investimento(nome = "Carteira de ações", tipo = "Ações", instituicao = "Corretora", dataInicial = ini.minusMonths(4).toEpochDay(), rendimento = TipoRendimento.VARIAVEL, liquidez = "D+2", ir = 15.0, demo = true))
        invDao.inserirAporte(Aporte(investimentoId = acoes, valor = 200000, data = ini.minusMonths(4).toEpochDay(), demo = true))
        invDao.inserirHistorico(HistoricoInvest(investimentoId = acoes, data = ini.minusMonths(2).toEpochDay(), valor = 191000, demo = true))
        invDao.inserirHistorico(HistoricoInvest(investimentoId = acoes, data = hoje.minusDays(3).toEpochDay(), valor = 213500, demo = true))
        invDao.atualizar(invDao.porId(acoes)!!.copy(valorAtual = 213500, valorAtualData = hoje.minusDays(3).toEpochDay()))
        metaDao.inserir(Meta(nome = "Viagem de férias", alvo = 800000, acumulado = 250000, prazo = hoje.plusMonths(10).toEpochDay(), criadaEm = hoje.minusMonths(5).toEpochDay(), demo = true))
        metaDao.inserir(Meta(nome = "Reserva de emergência", alvo = 1800000, acumulado = 700000, prazo = hoje.plusMonths(18).toEpochDay(), criadaEm = hoje.minusMonths(8).toEpochDay(), demo = true))
        metaDao.inserir(Meta(nome = "Notebook novo", alvo = 450000, acumulado = 120000, prazo = hoje.plusMonths(4).toEpochDay(), criadaEm = hoje.minusMonths(2).toEpochDay(), demo = true))
        val cfg = settings.atual()
        if (cfg.saldoInicial == 0L) settings.salvar(cfg.copy(saldoInicial = 350000, reserva = 100000))
    }

    suspend fun removerDemo() = db.withTransaction {
        lancDao.apagarDemo()
        invDao.apagarAportesDemo()
        invDao.apagarHistoricoDemo()
        invDao.apagarDemo()
        metaDao.apagarDemo()
    }

    suspend fun apagarTudo() {
        db.withTransaction {
            lancDao.limpar(); catDao.limpar(); orcDao.limpar(); invDao.limparAportes(); invDao.limparHistorico(); invDao.limpar(); metaDao.limpar()
        }
        settings.limparTudo()
        garantirCategorias()
    }

    suspend fun restaurar(b: BackupData) {
        db.withTransaction {
            lancDao.limpar(); catDao.limpar(); orcDao.limpar(); invDao.limparAportes(); invDao.limparHistorico(); invDao.limpar(); metaDao.limpar()
            lancDao.inserirTodos(b.lancamentos)
            catDao.inserirTodas(b.categorias)
            b.orcamentos.forEach { orcDao.salvar(it) }
            b.investimentos.forEach { invDao.inserir(it) }
            b.aportes.forEach { invDao.inserirAporte(it) }
            b.historico.forEach { invDao.inserirHistorico(it) }
            b.metas.forEach { metaDao.inserir(it) }
        }
        b.config?.let { c ->
            val atual = settings.atual()
            // PIN e biometria do aparelho atual são mantidos.
            settings.salvar(c.copy(pinHash = atual.pinHash, pinSalt = atual.pinSalt, biometria = atual.biometria))
        }
        garantirCategorias()
    }

    suspend fun backup(): BackupData = BackupData(
        lancamentos = lancDao.todos(),
        categorias = catDao.todas(),
        orcamentos = orcDao.todos(),
        investimentos = invDao.todos(),
        aportes = invDao.todosAportes(),
        historico = invDao.todoHistorico(),
        metas = metaDao.todas(),
        config = settings.atual(),
    )
}
