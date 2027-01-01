package br.pascoalltech.financecontrol

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.pascoalltech.financecontrol.domain.Desafio
import br.pascoalltech.financecontrol.domain.Divida
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Abre cada tela com dados de demonstração e salva um PNG (tela alta para mostrar o conteúdo inteiro). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h2000dp-xhdpi", application = FinanceApp::class)
class TelasTest {
    private val dir = File(System.getProperty("telas.dir") ?: "telas").apply { mkdirs() }

    private fun esperar(ms: Long) {
        val fim = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < fim) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
    }

    @Test
    fun telas() {
        val ctx = ApplicationProvider.getApplicationContext<FinanceApp>()
        val erros = StringBuilder()
        kotlinx.coroutines.runBlocking {
            ctx.repo.settings.alterar {
                it.copy(
                    dividas = listOf(Divida("Cartão", 250000, 12.0, 40000), Divida("Loja", 60000, 3.0, 12000), Divida("Empréstimo", 800000, 2.5, 45000)),
                    extraDividas = 20000, desafio = Desafio(java.time.LocalDate.now().minusWeeks(5).toEpochDay(), 500, setOf(1, 2, 3, 5)),
                )
            }
        }
        for (rota in listOf("inicio", "gastos", "invest", "metas", "relatorios", "config", "atualizacoes", "contas", "comprar", "raiox", "reserva", "dividas", "desafio", "fixas", "calc", "lanc")) {
            try {
                val intent = Intent(ctx, MainActivity::class.java).putExtra("demo", true).putExtra("rota", rota)
                ActivityScenario.launch<MainActivity>(intent).use { sc ->
                    esperar(4000)
                    sc.onActivity { act ->
                        val v = act.window.decorView
                        val bmp = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        v.draw(Canvas(bmp))
                        FileOutputStream(File(dir, "$rota.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    }
                }
            } catch (t: Throwable) {
                erros.append("== $rota ==\n").append(t.stackTraceToString().take(4000)).append("\n")
            }
        }
        File(dir, "erros.txt").writeText(if (erros.isEmpty()) "sem erros\n" else erros.toString())
        if (erros.isNotEmpty()) throw AssertionError(erros.toString())
    }
}
