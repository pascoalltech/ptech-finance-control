package br.pascoalltech.financecontrol.update

import org.json.JSONObject

/** Versão publicada, descrita pelo arquivo versao.json da última release. */
data class Versao(
    val codigo: Long,
    val nome: String,
    val notas: List<String>,
    val apk: String,
    val sha256: String,
    val tamanho: Long,
) {
    companion object {
        /** Lê o versao.json. Só aceita APK por HTTPS e com sha256 completo. */
        fun ler(texto: String): Versao {
            val o = JSONObject(texto)
            val notas = o.optJSONArray("notas")
            val v = Versao(
                codigo = o.getLong("versionCode"),
                nome = o.getString("versionName"),
                notas = if (notas == null) emptyList() else List(notas.length()) { notas.getString(it) },
                apk = o.getString("apk"),
                sha256 = o.getString("sha256").lowercase(),
                tamanho = o.optLong("tamanho"),
            )
            require(v.codigo > 0) { "versão inválida" }
            require(v.apk.startsWith("https://")) { "endereço sem HTTPS" }
            require(Regex("[0-9a-f]{64}").matches(v.sha256)) { "sha256 inválido" }
            return v
        }
    }
}
