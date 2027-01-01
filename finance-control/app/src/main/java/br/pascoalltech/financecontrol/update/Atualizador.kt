package br.pascoalltech.financecontrol.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import br.pascoalltech.financecontrol.BuildConfig
import java.io.File
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Procura, baixa e confere novas versões. Nenhum dado do usuário é enviado. */
class Atualizador(private val ctx: Context, private val endereco: String = BuildConfig.URL_VERSAO) {
    val instalada: Long = PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
    private val pasta = File(ctx.cacheDir, "atualizacoes")

    /** Versão mais nova que a instalada, ou null se o app já está em dia. */
    fun procurar(): Versao? {
        val con = abrir(endereco)
        try {
            val txt = con.inputStream.use { entrada -> entrada.readNBytesCompat(LIMITE_JSON) }.decodeToString()
            return Versao.ler(txt).takeIf { it.codigo > instalada }
        } catch (_: FileNotFoundException) {
            return null // ainda não há versão publicada
        } finally {
            con.disconnect()
        }
    }

    /** Baixa o APK e só devolve o arquivo se tamanho, sha256, app, versão e assinatura conferirem. */
    fun baixar(v: Versao, progresso: (Float) -> Unit): File {
        pasta.deleteRecursively()
        check(pasta.mkdirs()) { "sem espaço para baixar" }
        val arq = File(pasta, "PtechFinanceControl-${v.codigo}.apk")
        try {
            baixarArquivo(v, arq, progresso)
            conferirPacote(v, arq)
            return arq
        } catch (e: Exception) {
            arq.delete()
            throw e
        }
    }

    internal fun baixarArquivo(v: Versao, arq: File, progresso: (Float) -> Unit) {
        val md = MessageDigest.getInstance("SHA-256")
        val con = abrir(v.apk)
        try {
            val total = if (v.tamanho > 0) v.tamanho else con.contentLength.toLong()
            var lido = 0L
            con.inputStream.use { entrada ->
                arq.outputStream().use { saida ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = entrada.read(buf)
                        if (n < 0) break
                        lido += n
                        check(lido <= LIMITE_APK) { "arquivo grande demais" }
                        md.update(buf, 0, n)
                        saida.write(buf, 0, n)
                        if (total > 0) progresso((lido.toFloat() / total).coerceAtMost(1f))
                    }
                }
            }
        } finally {
            con.disconnect()
        }
        val hash = md.digest().joinToString("") { "%02x".format(it) }
        check(hash == v.sha256) { "o arquivo baixado está incompleto ou foi alterado" }
    }

    private fun conferirPacote(v: Versao, arq: File) {
        val pm = ctx.packageManager
        val novo = pm.getPackageArchiveInfo(arq.path, lerAssinatura) ?: error("o arquivo não é um app válido")
        check(novo.packageName == ctx.packageName) { "o arquivo é de outro app" }
        check(PackageInfoCompat.getLongVersionCode(novo) == v.codigo && v.codigo > instalada) { "a versão do arquivo não confere" }
        val atual = assinaturas(pm.getPackageInfo(ctx.packageName, lerAssinatura))
        check(assinaturaAceita(atual, assinaturas(novo))) { "a assinatura do arquivo é diferente da deste app" }
    }

    /** Os dois sinais juntos: o Android 9, 10 e 13 só lê o certificado de um arquivo APK com GET_SIGNATURES. */
    @Suppress("DEPRECATION")
    internal val lerAssinatura: Int
        get() = PackageManager.GET_SIGNATURES or (if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0)

    /** Certificados do app. Conjunto vazio significa que este Android não conseguiu ler. */
    @Suppress("DEPRECATION")
    internal fun assinaturas(p: PackageInfo): Set<String> {
        val novas = if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners?.toList().orEmpty() else emptyList()
        return novas.ifEmpty { p.signatures?.toList().orEmpty() }.filterNotNull().map { it.toCharsString() }.toSet()
    }

    /**
     * Diferente: recusa. Ilegível neste Android: segue, porque o sha256 já conferiu e o instalador do sistema
     * nunca troca um app por outro com assinatura diferente.
     */
    internal fun assinaturaAceita(atual: Set<String>, nova: Set<String>) = nova.isEmpty() || atual.isEmpty() || nova == atual

    fun podeInstalar(): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun telaDePermissao() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))

    fun telaDeInstalacao(apk: File): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", apk), "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    private fun abrir(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        useCaches = false
        setRequestProperty("Cache-Control", "no-cache")
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = read(buf)
            if (n < 0) return out.toByteArray()
            check(out.size() + n <= max) { "resposta inesperada do servidor" }
            out.write(buf, 0, n)
        }
    }

    private companion object {
        const val LIMITE_JSON = 64 * 1024
        const val LIMITE_APK = 100L * 1024 * 1024
    }
}
