package br.pascoalltech.financecontrol.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.pascoalltech.financecontrol.FinanceApp
import br.pascoalltech.financecontrol.data.Categoria
import br.pascoalltech.financecontrol.data.Config
import br.pascoalltech.financecontrol.data.Investimento
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.data.Meta
import br.pascoalltech.financecontrol.data.Aporte
import br.pascoalltech.financecontrol.data.SettingsStore
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.update.CopiaAutomatica
import br.pascoalltech.financecontrol.work.Alertas
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private data class Parte1(val l: List<Lancamento>, val c: List<Categoria>, val o: List<br.pascoalltech.financecontrol.data.Orcamento>)
private data class Parte2(val i: List<Investimento>, val a: List<Aporte>, val h: List<br.pascoalltech.financecontrol.data.HistoricoInvest>, val m: List<Meta>)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as FinanceApp).repo

    val snapshot: StateFlow<Snapshot> = combine(
        combine(repo.lancDao.observar(), repo.catDao.observar(), repo.orcDao.observar()) { l, c, o -> Parte1(l, c, o) },
        combine(repo.invDao.observar(), repo.invDao.observarAportes(), repo.invDao.observarHistorico(), repo.metaDao.observar()) { i, a, h, m -> Parte2(i, a, h, m) },
        repo.settings.config,
    ) { p1, p2, cfg -> Snapshot(p1.l, p1.c, p1.o, p2.i, p2.a, p2.h, p2.m, cfg, true) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot())

    val mes = MutableStateFlow(YearMonth.now())

    private val _msg = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val mensagens = _msg.asSharedFlow()

    fun aviso(t: String) {
        _msg.tryEmit(t)
    }

    private fun rodar(msg: String? = null, bloco: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                bloco()
                if (msg != null) _msg.emit(msg)
            } catch (e: Exception) {
                _msg.emit("Erro: " + (e.message ?: "não foi possível concluir"))
            }
        }
    }

    private fun verificarAlertas() {
        runCatching { Alertas.agendarAgora(getApplication()) }
    }

    // Lançamentos
    suspend fun duplicado(l: Lancamento) = repo.existeIgual(l)

    fun salvarLancamento(l: Lancamento, repeticoes: Int, parcelas: Int) = rodar(if (l.id == 0L) "Lançamento salvo" else "Alteração salva") {
        if (l.id == 0L) repo.adicionar(l, repeticoes, parcelas) else repo.atualizar(l)
        verificarAlertas()
    }

    fun apagarLancamento(l: Lancamento, futuros: Boolean) = rodar(if (futuros) "Lançamentos apagados" else "Lançamento apagado") { repo.apagar(l, futuros) }

    fun marcarRealizado(l: Lancamento) = rodar(if (l.tipo == TipoLanc.RECEITA) "Marcado como recebido" else "Marcado como pago") {
        repo.marcarRealizado(l)
        verificarAlertas()
    }

    suspend fun lancamento(id: Long) = repo.lancDao.porId(id)

    // Categorias e orçamento
    fun novaCategoria(nome: String, tipo: TipoLanc, limite: Long) = rodar("Categoria criada") { repo.novaCategoria(nome, tipo, limite) }
    fun salvarCategoria(antiga: Categoria, nova: Categoria) = rodar("Categoria salva") { repo.salvarCategoria(antiga, nova) }
    fun apagarCategoria(c: Categoria) = rodar("Categoria removida") { repo.apagarCategoria(c) }
    fun salvarOrcamento(mes: Int, valor: Long) = rodar("Orçamento salvo") {
        repo.salvarOrcamento(mes, valor)
        verificarAlertas()
    }
    fun removerOrcamentoDoMes(mes: Int) = rodar("Este mês volta a usar o orçamento padrão") { repo.removerOrcamentoDoMes(mes) }

    // Configurações
    fun config(f: (Config) -> Config) = rodar { repo.settings.alterar(f) }

    fun definirPin(pin: String) = rodar("PIN definido") {
        val salt = SettingsStore.novoSalt()
        repo.settings.alterar { it.copy(pinSalt = salt, pinHash = SettingsStore.hashPin(pin, salt)) }
    }

    fun removerPin() = rodar("PIN removido") { repo.settings.alterar { it.copy(pinHash = "", pinSalt = "", biometria = false) } }

    fun pinCorreto(pin: String): Boolean {
        val c = snapshot.value.cfg
        return c.temPin && SettingsStore.hashPin(pin, c.pinSalt) == c.pinHash
    }

    // Investimentos
    fun novoInvestimento(i: Investimento, capital: Long, debita: Boolean) = rodar("Investimento cadastrado") { repo.novoInvestimento(i, capital, debita) }
    fun salvarInvestimento(i: Investimento) = rodar("Investimento atualizado") { repo.atualizarInvestimento(i) }
    fun apagarInvestimento(id: Long) = rodar("Investimento removido") { repo.apagarInvestimento(id) }
    fun movimentar(id: Long, valor: Long, data: LocalDate, debita: Boolean) = rodar(if (valor >= 0) "Aporte registrado" else "Resgate registrado") { repo.movimentar(id, valor, data, debita) }
    fun apagarMovimento(a: Aporte) = rodar("Movimento removido") { repo.apagarMovimento(a) }
    fun informarValor(i: Investimento, valor: Long, data: LocalDate) = rodar("Valor atualizado") { repo.informarValorAtual(i, valor, data) }

    // Metas
    fun salvarMeta(m: Meta) = rodar("Meta salva") { repo.salvarMeta(m) }
    fun apagarMeta(id: Long) = rodar("Meta removida") { repo.apagarMeta(id) }
    fun somarMeta(m: Meta, valor: Long) = rodar(if (valor >= 0) "Valor adicionado à meta" else "Valor retirado da meta") {
        val nova = m.copy(acumulado = (m.acumulado + valor).coerceAtLeast(0))
        repo.salvarMeta(nova)
        Alertas.progressoMeta(getApplication(), repo.settings, m, nova)
    }

    // Dados
    fun carregarDemo() = rodar("Dados demonstrativos carregados") { repo.carregarDemo() }
    fun removerDemo() = rodar("Dados demonstrativos removidos") { repo.removerDemo() }
    fun apagarTudo() = rodar("Todos os dados foram apagados") {
        repo.apagarTudo()
        CopiaAutomatica(CopiaAutomatica.pastaDe(getApplication())).apagarTodas()
    }
    suspend fun backup() = repo.backup()
    fun restaurar(b: br.pascoalltech.financecontrol.data.BackupData) = rodar("Backup restaurado") { repo.restaurar(b) }
}
