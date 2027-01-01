package br.pascoalltech.financecontrol.update

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.pascoalltech.financecontrol.FinanceApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface Etapa {
    data object Parado : Etapa
    data object Procurando : Etapa
    data object EmDia : Etapa
    data class Disponivel(val v: Versao) : Etapa
    data class Baixando(val v: Versao, val progresso: Float) : Etapa
    data class Pronto(val v: Versao, val apk: File) : Etapa
    data class Falha(val texto: String, val v: Versao?) : Etapa
}

class AtualizacaoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as FinanceApp).repo
    private val prefs = app.getSharedPreferences("atualizacao", Context.MODE_PRIVATE)
    private val copias = CopiaAutomatica(CopiaAutomatica.pastaDe(app))
    val atualizador = Atualizador(app)

    private val _etapa = MutableStateFlow<Etapa>(Etapa.Parado)
    val etapa = _etapa.asStateFlow()
    private val _ultimaCopia = MutableStateFlow(copias.listar().firstOrNull())
    val ultimaCopia = _ultimaCopia.asStateFlow()

    private val ocupado get() = _etapa.value is Etapa.Procurando || _etapa.value is Etapa.Baixando

    fun procurar() {
        if (ocupado) return
        _etapa.value = Etapa.Procurando
        viewModelScope.launch {
            _etapa.value = try {
                val v = withContext(Dispatchers.IO) { atualizador.procurar() }
                prefs.edit().putLong("procurou", System.currentTimeMillis()).apply()
                if (v == null) Etapa.EmDia else Etapa.Disponivel(v)
            } catch (e: Exception) {
                Etapa.Falha(explicar(e), null)
            }
        }
    }

    /** Procura sozinho no máximo uma vez por dia; sem internet, não mostra erro. */
    fun procurarDoDia(avisar: (Versao) -> Unit) {
        if (ocupado || System.currentTimeMillis() - prefs.getLong("procurou", 0) in 0 until UM_DIA) return
        viewModelScope.launch {
            val v = try {
                withContext(Dispatchers.IO) { atualizador.procurar() }
            } catch (_: Exception) {
                return@launch
            }
            prefs.edit().putLong("procurou", System.currentTimeMillis()).apply()
            if (v != null && !ocupado && _etapa.value !is Etapa.Pronto) {
                _etapa.value = Etapa.Disponivel(v)
                avisar(v)
            }
        }
    }

    /** Baixa e confere a versão. Não mexe nos dados. */
    fun baixar(v: Versao) {
        if (ocupado) return
        _etapa.value = Etapa.Baixando(v, 0f)
        viewModelScope.launch {
            _etapa.value = try {
                val apk = withContext(Dispatchers.IO) { atualizador.baixar(v) { p -> _etapa.value = Etapa.Baixando(v, p) } }
                Etapa.Pronto(v, apk)
            } catch (e: Exception) {
                Etapa.Falha(explicar(e), v)
            }
        }
    }

    /** Copia os dados e só então libera a instalação. Se a cópia falhar, não instala. */
    fun copiarEInstalar(p: Etapa.Pronto, instalar: (File) -> Unit) {
        viewModelScope.launch {
            try {
                check(p.apk.exists()) { "o arquivo baixado não está mais no aparelho; baixe de novo" }
                _ultimaCopia.value = withContext(Dispatchers.IO) { copias.gravar(repo.backup(), atualizador.instalada) }
            } catch (e: Exception) {
                _etapa.value = Etapa.Falha("Não instalei: a cópia dos dados falhou (${e.message ?: "erro"}).", p.v)
                return@launch
            }
            try {
                instalar(p.apk)
            } catch (e: Exception) {
                _etapa.value = Etapa.Falha("Não foi possível abrir a instalação.", p.v)
            }
        }
    }

    fun recarregarCopias() {
        _ultimaCopia.value = copias.listar().firstOrNull()
    }

    suspend fun lerCopia(f: File) = withContext(Dispatchers.IO) { copias.ler(f) }

    private fun explicar(e: Exception): String = when (e) {
        is IOException -> "Sem conexão com o servidor de atualizações. Verifique a internet e tente de novo."
        else -> "Não foi possível atualizar: ${e.message ?: "erro desconhecido"}."
    }

    private companion object {
        const val UM_DIA = 24 * 60 * 60 * 1000L
    }
}
