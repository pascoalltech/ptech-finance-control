package br.pascoalltech.financecontrol.update

import br.pascoalltech.financecontrol.data.BackupData
import br.pascoalltech.financecontrol.data.BackupJson
import br.pascoalltech.financecontrol.data.Config
import java.io.File

/**
 * Cópia dos dados feita antes de cada atualização, na área privada do app.
 * Sobrevive à atualização, mas não à desinstalação.
 */
class CopiaAutomatica(private val pasta: File) {
    fun listar(): List<File> =
        pasta.listFiles { f -> f.name.startsWith(PREFIXO) && f.name.endsWith(".json") }.orEmpty().sortedByDescending { it.name }

    /** Grava, lê de volta e compara. Lança erro se a cópia não for idêntica aos dados. */
    fun gravar(dados: BackupData, versao: Long, agora: Long = System.currentTimeMillis()): File {
        check(pasta.isDirectory || pasta.mkdirs()) { "sem acesso à pasta de cópias" }
        val tmp = File(pasta, "gravando.tmp")
        tmp.writeText(BackupJson.exportar(dados))
        check(semSegredos(BackupJson.importar(tmp.readText())) == semSegredos(dados)) { "a cópia não confere com os dados" }
        val destino = File(pasta, "$PREFIXO${agora.toString().padStart(15, '0')}-v$versao.json")
        check(tmp.renameTo(destino)) { "não foi possível salvar a cópia" }
        listar().drop(MANTER).forEach { it.delete() }
        return destino
    }

    fun apagarTodas() {
        pasta.deleteRecursively()
    }

    fun ler(f: File): BackupData = BackupJson.importar(f.readText())

    /** O backup não leva PIN nem biometria; o restante precisa ser igual. */
    private fun semSegredos(b: BackupData) = b.copy(config = (b.config ?: Config()).copy(pinHash = "", pinSalt = "", biometria = false, boasVindas = true))

    companion object {
        fun pastaDe(ctx: android.content.Context) = File(ctx.filesDir, "copias")

        private const val PREFIXO = "antes-de-atualizar-"
        private const val MANTER = 5

        fun quando(f: File): Long = f.name.removePrefix(PREFIXO).substringBefore("-").toLongOrNull() ?: f.lastModified()
    }
}
