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
import br.pascoalltech.financecontrol.domain.Desafio
import br.pascoalltech.financecontrol.domain.Divida
import br.pascoalltech.financecontrol.domain.Essenciais
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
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
    val ocultarValores: Boolean = false,
    /** Categorias essenciais do 50-30-20 (null = padrão). */
    val essenciais: Set<String>? = null,
    val dividas: List<Divida> = emptyList(),
    val extraDividas: Long = 0,
    val desafio: Desafio? = null,
) {
    val temPin: Boolean get() = pinHash.isNotEmpty()
    val essenciaisAtuais: Set<String> get() = essenciais ?: Essenciais.PADRAO
}

/** Dados das ferramentas dentro das configurações. Usado também no backup; campos ausentes ficam no padrão. */
object FerramentasJson {
    fun escrever(c: Config): JSONObject = JSONObject().put("ocultarValores", c.ocultarValores).put("extraDividas", c.extraDividas).also { o ->
        c.essenciais?.let { o.put("essenciais", JSONArray(it.sorted())) }
        o.put("dividas", JSONArray().also { a ->
            c.dividas.forEach { a.put(JSONObject().put("nome", it.nome).put("saldo", it.saldo).put("jurosMes", it.jurosMes).put("parcela", it.parcela)) }
        })
        c.desafio?.let { o.put("desafio", JSONObject().put("inicio", it.inicio).put("passo", it.passo).put("feitas", JSONArray(it.feitas.sorted()))) }
    }

    fun ler(c: Config, o: JSONObject): Config = c.copy(
        ocultarValores = o.optBoolean("ocultarValores"),
        extraDividas = o.optLong("extraDividas"),
        essenciais = o.optJSONArray("essenciais")?.let { a -> List(a.length()) { a.getString(it) }.toSet() },
        dividas = o.optJSONArray("dividas")?.let { a ->
            List(a.length()) { a.getJSONObject(it) }.map { Divida(it.getString("nome"), it.getLong("saldo"), it.optDouble("jurosMes", 0.0), it.optLong("parcela")) }
        } ?: emptyList(),
        desafio = o.optJSONObject("desafio")?.let { d ->
            val f = d.optJSONArray("feitas") ?: JSONArray()
            Desafio(d.getLong("inicio"), d.getLong("passo"), List(f.length()) { f.getInt(it) }.toSet())
        },
    )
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
        val ferramentas = stringPreferencesKey("ferramentas")
    }

    val config: Flow<Config> = context.dataStore.data.map { ler(it) }

    private fun ler(p: Preferences): Config =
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
        ).let { c -> p[K.ferramentas]?.let { FerramentasJson.ler(c, JSONObject(it)) } ?: c }

    suspend fun atual(): Config = config.first()

    suspend fun salvar(c: Config) = alterar { c }

    /** Lê e grava na mesma transação: toques rápidos não se sobrescrevem. */
    suspend fun alterar(f: (Config) -> Config) {
        context.dataStore.edit { p ->
            val c = f(ler(p))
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
            p[K.ferramentas] = FerramentasJson.escrever(c).toString()
        }
    }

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
