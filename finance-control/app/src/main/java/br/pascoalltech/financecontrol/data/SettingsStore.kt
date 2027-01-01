package br.pascoalltech.financecontrol.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "configuracoes")

data class Config(
    val saldoInicial: Long = 0,
    val reserva: Long = 0,
    val modoEconomia: Boolean = false,
    val metaEconomia: Long = 0,
    val limiteSemanal: Long = 0,
    val limiteDiario: Long = 0,
    val tema: String = "escuro",
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometria: Boolean = false,
    val bloqueioMin: Int = 1,
    val notifOrcamento: Boolean = true,
    val notifVencimentos: Boolean = true,
    val notifMetas: Boolean = true,
    val notifFechamento: Boolean = true,
    val notifDiario: Boolean = false,
    val notifSemanal: Boolean = false,
    val boasVindas: Boolean = false,
) {
    val temPin: Boolean get() = pinHash.isNotEmpty()
}

class SettingsStore(private val context: Context) {
    private object K {
        val saldoInicial = longPreferencesKey("saldo_inicial")
        val reserva = longPreferencesKey("reserva")
        val modoEconomia = booleanPreferencesKey("modo_economia")
        val metaEconomia = longPreferencesKey("meta_economia")
        val limiteSemanal = longPreferencesKey("limite_semanal")
        val limiteDiario = longPreferencesKey("limite_diario")
        val tema = stringPreferencesKey("tema")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinSalt = stringPreferencesKey("pin_salt")
        val biometria = booleanPreferencesKey("biometria")
        val bloqueioMin = intPreferencesKey("bloqueio_min")
        val nOrc = booleanPreferencesKey("n_orcamento")
        val nVenc = booleanPreferencesKey("n_vencimentos")
        val nMetas = booleanPreferencesKey("n_metas")
        val nFech = booleanPreferencesKey("n_fechamento")
        val nDia = booleanPreferencesKey("n_diario")
        val nSem = booleanPreferencesKey("n_semanal")
        val boasVindas = booleanPreferencesKey("boas_vindas")
    }

    val config: Flow<Config> = context.dataStore.data.map { p ->
        Config(
            saldoInicial = p[K.saldoInicial] ?: 0,
            reserva = p[K.reserva] ?: 0,
            modoEconomia = p[K.modoEconomia] ?: false,
            metaEconomia = p[K.metaEconomia] ?: 0,
            limiteSemanal = p[K.limiteSemanal] ?: 0,
            limiteDiario = p[K.limiteDiario] ?: 0,
            tema = p[K.tema] ?: "escuro",
            pinHash = p[K.pinHash] ?: "",
            pinSalt = p[K.pinSalt] ?: "",
            biometria = p[K.biometria] ?: false,
            bloqueioMin = p[K.bloqueioMin] ?: 1,
            notifOrcamento = p[K.nOrc] ?: true,
            notifVencimentos = p[K.nVenc] ?: true,
            notifMetas = p[K.nMetas] ?: true,
            notifFechamento = p[K.nFech] ?: true,
            notifDiario = p[K.nDia] ?: false,
            notifSemanal = p[K.nSem] ?: false,
            boasVindas = p[K.boasVindas] ?: false,
        )
    }

    suspend fun atual(): Config = config.first()

    suspend fun salvar(c: Config) {
        context.dataStore.edit { p ->
            p[K.saldoInicial] = c.saldoInicial
            p[K.reserva] = c.reserva
            p[K.modoEconomia] = c.modoEconomia
            p[K.metaEconomia] = c.metaEconomia
            p[K.limiteSemanal] = c.limiteSemanal
            p[K.limiteDiario] = c.limiteDiario
            p[K.tema] = c.tema
            p[K.pinHash] = c.pinHash
            p[K.pinSalt] = c.pinSalt
            p[K.biometria] = c.biometria
            p[K.bloqueioMin] = c.bloqueioMin
            p[K.nOrc] = c.notifOrcamento
            p[K.nVenc] = c.notifVencimentos
            p[K.nMetas] = c.notifMetas
            p[K.nFech] = c.notifFechamento
            p[K.nDia] = c.notifDiario
            p[K.nSem] = c.notifSemanal
            p[K.boasVindas] = c.boasVindas
        }
    }

    suspend fun alterar(f: (Config) -> Config) = salvar(f(atual()))

    /** Marcadores para não repetir notificações (ex.: "orc_202612" = 85). */
    suspend fun marcador(chave: String): Int = context.dataStore.data.first()[intPreferencesKey("mk_$chave")] ?: 0

    suspend fun marcar(chave: String, valor: Int) {
        context.dataStore.edit { it[intPreferencesKey("mk_$chave")] = valor }
    }

    suspend fun limparTudo() {
        context.dataStore.edit { it.clear() }
    }

    companion object {
        fun hashPin(pin: String, salt: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            var bytes = (salt + pin).toByteArray()
            repeat(10_000) { bytes = md.digest(bytes) }
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun novoSalt(): String {
            val b = ByteArray(16)
            SecureRandom().nextBytes(b)
            return b.joinToString("") { "%02x".format(it) }
        }
    }
}
