package br.pascoalltech.financecontrol

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.pascoalltech.financecontrol.data.BackupData
import br.pascoalltech.financecontrol.data.BackupJson
import br.pascoalltech.financecontrol.data.HistoricoInvest
import br.pascoalltech.financecontrol.data.Lancamento
import br.pascoalltech.financecontrol.domain.Desafio
import br.pascoalltech.financecontrol.domain.Divida
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.update.Atualizador
import br.pascoalltech.financecontrol.update.CopiaAutomatica
import br.pascoalltech.financecontrol.update.Versao
import br.pascoalltech.financecontrol.domain.Recorrencia
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.Snapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = FinanceApp::class)
class AtualizacaoTest {
    private val app get() = ApplicationProvider.getApplicationContext<FinanceApp>()
    private val hash = "a".repeat(64)

    private fun json(codigo: Long = 99, apk: String = "https://exemplo.com/a.apk", sha: String = hash) =
        """{"versionCode":$codigo,"versionName":"9.9","notas":["Uma","Duas"],"apk":"$apk","sha256":"$sha","tamanho":10}"""

    private fun servidor(rotas: Map<String, ByteArray>, usar: (String) -> Unit) {
        val s = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val t = thread(isDaemon = true) {
            while (true) {
                val c = try { s.accept() } catch (_: Exception) { break }
                c.use {
                    val linhas = it.getInputStream().bufferedReader()
                    val corpo = rotas[linhas.readLine().split(" ")[1]]
                    while (!linhas.readLine().isNullOrEmpty()) Unit
                    val out = it.getOutputStream()
                    out.write("HTTP/1.1 ${if (corpo == null) "404 Nao" else "200 OK"}\r\nContent-Length: ${corpo?.size ?: 0}\r\nConnection: close\r\n\r\n".toByteArray())
                    if (corpo != null) out.write(corpo)
                    out.flush()
                }
            }
        }
        try { usar("http://127.0.0.1:${s.localPort}") } finally { s.close(); t.join(1000) }
    }

    /** Dados de demonstração mais casos difíceis: acentos, aspas, quebra de linha, parcelas e campos vazios. */
    private fun dados(): BackupData = runBlocking {
        val r = app.repo
        r.garantirCategorias()
        r.carregarDemo()
        val base = Lancamento(tipo = TipoLanc.DESPESA, descricao = "Açaí \"da\" \\ esquina\n2ª linha 🍧", valor = 10001, data = 20000, categoria = "Lazer", status = StatusLanc.REALIZADO)
        r.adicionar(base, 1, 3)
        r.adicionar(base.copy(descricao = "", observacao = "null"), 1, 1)
        r.salvarOrcamento(202701, 123456789012)
        r.invDao.inserirHistorico(HistoricoInvest(investimentoId = 1, data = 20001, valor = 0))
        r.settings.alterar { it.copy(pinHash = "segredo-do-pin", pinSalt = "sal", saldoInicial = -5, tema = "claro", ocultarValores = true, essenciais = setOf("Lazer", "Saúde"), dividas = listOf(Divida("Cartão \"X\"", 123456, 12.5, 9900)), extraDividas = 777, desafio = Desafio(20000, 500, setOf(1, 3))) }
        r.backup()
    }

    @Test
    fun `le o arquivo de versao`() {
        val v = Versao.ler(json())
        assertEquals(99L, v.codigo)
        assertEquals(listOf("Uma", "Duas"), v.notas)
    }

    @Test
    fun `recusa endereco sem https e sha incompleto`() {
        assertThrows(IllegalArgumentException::class.java) { Versao.ler(json(apk = "http://exemplo.com/a.apk")) }
        assertThrows(IllegalArgumentException::class.java) { Versao.ler(json(sha = "abc")) }
    }

    @Test
    fun `procura so oferece versao mais nova`() {
        val instalada = Atualizador(app).instalada
        servidor(mapOf("/nova" to json(instalada + 1).toByteArray(), "/igual" to json(instalada).toByteArray())) { u ->
            assertNotNull(Atualizador(app, "$u/nova").procurar())
            assertNull(Atualizador(app, "$u/igual").procurar())
            assertNull(Atualizador(app, "$u/nao-existe").procurar())
        }
    }

    @Test
    fun `download alterado e recusado`() {
        val corpo = ByteArray(200_000) { it.toByte() }
        val sha = MessageDigest.getInstance("SHA-256").digest(corpo).joinToString("") { "%02x".format(it) }
        val arq = File(app.cacheDir, "t.apk")
        servidor(mapOf("/a.apk" to corpo)) { u ->
            val v = Versao(99, "9.9", emptyList(), "$u/a.apk", sha, corpo.size.toLong())
            var ultimo = 0f
            Atualizador(app).baixarArquivo(v, arq) { ultimo = it }
            assertEquals(1f, ultimo)
            assertTrue(arq.readBytes().contentEquals(corpo))
            assertThrows(IllegalStateException::class.java) { Atualizador(app).baixarArquivo(v.copy(sha256 = hash), arq) {} }
            // sha certo, mas o conteúdo não é um app: não pode chegar à instalação
            assertThrows(Exception::class.java) { Atualizador(app).baixar(v) {} }
            assertTrue(File(app.cacheDir, "atualizacoes").listFiles().orEmpty().isEmpty())
        }
    }

    @Test
    fun `copia automatica devolve exatamente os mesmos dados`() = runBlocking {
        val antes = dados()
        val c = CopiaAutomatica(Files.createTempDirectory("copias").toFile())
        val f = c.gravar(antes, 1)
        assertFalse("o PIN não pode ir para a cópia", f.readText().contains("segredo-do-pin"))
        app.repo.apagarTudo()
        assertTrue(app.repo.backup().lancamentos.isEmpty())
        app.repo.restaurar(c.ler(f))
        val depois = app.repo.backup()
        fun limpa(b: BackupData) = b.copy(config = b.config!!.copy(pinHash = "", pinSalt = "", boasVindas = true))
        assertEquals(limpa(antes), limpa(depois))
    }

    @Test
    fun `backup da versao 1_0_0 continua abrindo`() {
        val b = BackupJson.importar("""{"app":"Ptech Finance Control","versao":1,"lancamentos":[],"config":{"saldoInicial":5000,"tema":"claro"}}""")
        assertEquals(5000L, b.config!!.saldoInicial)
        assertTrue(b.config!!.dividas.isEmpty())
        assertNull(b.config!!.desafio)
    }

    @Test
    fun `alteracoes simultaneas nao se perdem`() = runBlocking {
        val cfg = app.repo.settings
        cfg.alterar { it.copy(desafio = Desafio(20000, 100)) }
        (1..20).map { n -> launch(Dispatchers.IO) { cfg.alterar { c -> c.copy(desafio = c.desafio!!.copy(feitas = c.desafio!!.feitas + n)) } } }.forEach { it.join() }
        assertEquals((1..20).toSet(), cfg.atual().desafio!!.feitas)
    }

    @Test
    fun `apagar copias nao deixa dados para tras`() = runBlocking {
        val c = CopiaAutomatica(CopiaAutomatica.pastaDe(app))
        c.gravar(dados(), 1)
        c.apagarTodas()
        assertTrue(c.listar().isEmpty())
    }

    @Test
    fun `renda parcial usa a media e fixas iguais somam`() {
        val hoje = java.time.LocalDate.of(2027, 1, 10)
        fun l(t: TipoLanc, d: String, v: Long, dia: java.time.LocalDate, g: String? = null) =
            Lancamento(tipo = t, descricao = d, valor = v, data = dia.toEpochDay(), categoria = "X", status = StatusLanc.REALIZADO, grupo = g, recorrencia = if (g != null) Recorrencia.MENSAL else Recorrencia.UNICA)
        val f = Fin(Snapshot(lancs = listOf(
            l(TipoLanc.RECEITA, "Salário", 300_000, hoje.minusMonths(1)), l(TipoLanc.RECEITA, "Bico", 5_000, hoje),
            l(TipoLanc.DESPESA, "Seguro", 10_000, hoje, "a"), l(TipoLanc.DESPESA, "Seguro", 20_000, hoje, "b"), l(TipoLanc.DESPESA, "Seguro", 20_000, hoje.minusMonths(1), "b"),
        )), hoje)
        assertEquals(300_000L, f.renda())
        assertEquals(30_000L, f.fixas().sumOf { it.second })
        val troca = Fin(Snapshot(lancs = listOf(l(TipoLanc.DESPESA, "Internet", 10_000, hoje.minusDays(30), "velha"), l(TipoLanc.DESPESA, "Internet", 12_000, hoje.plusDays(1), "nova"))), hoje)
        assertEquals(12_000L, troca.fixas().sumOf { it.second })
    }

    /** No Android 9, 10 e 13 o certificado do arquivo vem só em signatures, com signingInfo nulo. */
    @Test
    @Suppress("DEPRECATION")
    @Config(sdk = [28, 33, 34], application = FinanceApp::class)
    fun `assinatura em signatures tambem vale`() {
        val at = Atualizador(app)
        fun pacote(s: String) = PackageInfo().apply { signatures = arrayOf(Signature(s)) }
        assertEquals(setOf("0a"), at.assinaturas(pacote("0a")))
        assertTrue(at.assinaturas(PackageInfo()).isEmpty())
        val sinais = PackageManager.GET_SIGNATURES or PackageManager.GET_SIGNING_CERTIFICATES
        assertEquals(sinais, at.lerAssinatura)
        assertTrue(at.assinaturaAceita(setOf("0a"), setOf("0a")))
        assertFalse(at.assinaturaAceita(setOf("0a"), setOf("0b")))
        assertTrue(at.assinaturaAceita(setOf("0a"), emptySet()))
    }

    @Test
    fun `guarda so as cinco copias mais recentes`() = runBlocking {
        val b = dados()
        val c = CopiaAutomatica(Files.createTempDirectory("copias").toFile())
        for (i in 1L..7L) c.gravar(b, 1, 1000 * i)
        assertEquals(listOf(7000L, 6000L, 5000L, 4000L, 3000L), c.listar().map { CopiaAutomatica.quando(it) })
    }

    @Test
    fun `sem onde gravar a copia da erro`() {
        val arquivo = File.createTempFile("nao-e-pasta", null)
        assertThrows(IllegalStateException::class.java) { CopiaAutomatica(arquivo).gravar(BackupJson.importar("""{"lancamentos":[]}"""), 1) }
    }
}
