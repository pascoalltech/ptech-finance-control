package br.pascoalltech.financecontrol.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.pascoalltech.financecontrol.FinanceApp
import br.pascoalltech.financecontrol.MainActivity
import br.pascoalltech.financecontrol.R
import br.pascoalltech.financecontrol.data.Meta
import br.pascoalltech.financecontrol.data.SettingsStore
import br.pascoalltech.financecontrol.domain.BudgetCalc
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.ui.Fin
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.mesKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object Alertas {
    const val CANAL = "alertas"
    private const val PERIODICO = "verificacao-periodica"
    private const val AGORA = "verificacao-agora"

    fun criarCanal(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Alertas financeiros", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Orçamento, contas a vencer, metas e resumos"
        })
    }

    fun agendar(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<VerificacaoWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODICO, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun agendarAgora(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<VerificacaoWorker>().setInitialDelay(2, TimeUnit.SECONDS).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(AGORA, ExistingWorkPolicy.REPLACE, req)
    }

    fun notificar(ctx: Context, id: Int, titulo: String, texto: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val abrir = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    suspend fun progressoMeta(ctx: Context, settings: SettingsStore, antes: Meta, depois: Meta) {
        if (!settings.atual().notifMetas || depois.alvo <= 0) return
        val pa = antes.acumulado * 100 / depois.alvo
        val pd = depois.acumulado * 100 / depois.alvo
        val marco = listOf(25L, 50L, 75L, 100L).lastOrNull { pd >= it && pa < it } ?: return
        val txt = if (marco == 100L) "Parabéns! Você concluiu a meta \"${depois.nome}\" (${Money.format(depois.alvo)})."
        else "Você chegou a $marco% da meta \"${depois.nome}\": ${Money.format(depois.acumulado)} de ${Money.format(depois.alvo)}."
        notificar(ctx, 4000 + depois.id.toInt(), "Meta: $marco%", txt)
    }

    /** Verifica tudo e notifica só o que ainda não foi avisado (marcadores no DataStore). */
    suspend fun verificar(ctx: Context) {
        val app = ctx.applicationContext as FinanceApp
        val repo = app.repo
        val st = repo.settings
        val cfg = st.atual()
        val snap = Snapshot(
            repo.lancDao.todos(), repo.catDao.todas(), repo.orcDao.todos(), repo.invDao.todos(), repo.invDao.todosAportes(),
            repo.invDao.todoHistorico(), repo.metaDao.todas(), cfg, true,
        )
        val f = Fin(snap)
        val hoje = f.hoje
        val mk = mesKey(f.mesAtual)
        // Orçamento: 50, 70, 85, 100%
        val orc = f.orcamento(f.mesAtual)
        if (cfg.notifOrcamento && orc > 0) {
            val b = f.budget()
            val nivel = BudgetCalc.alertLevel(b.spent + b.committed, orc)
            if (nivel > st.marcador("orc_$mk")) {
                st.marcar("orc_$mk", nivel)
                val texto = if (nivel >= 100) "Orçamento do mês ultrapassado: ${Money.format(b.spent + b.committed)} de ${Money.format(orc)}."
                else "Você já usou $nivel% do orçamento (${Money.format(b.spent + b.committed)} de ${Money.format(orc)}). Limite diário agora: ${Money.format(b.dailyFromTomorrow)}."
                notificar(ctx, 1000, "Orçamento: $nivel% utilizado", texto)
            }
        }
        if (cfg.notifVencimentos) {
            // Categorias acima do limite
            f.usoCategorias(f.mesAtual).filter { it.excedido }.forEach { u ->
                val chave = "cat_${mk}_${u.nome.hashCode()}"
                if (st.marcador(chave) == 0) {
                    st.marcar(chave, 1)
                    notificar(ctx, 2000 + (u.nome.hashCode() and 0xfff), "Limite de ${u.nome} ultrapassado", "${Money.format(u.gasto)} de ${Money.format(u.limite)} neste mês.")
                }
            }
            // Contas que vencem hoje ou nos próximos 2 dias
            val chave = "venc_${hoje.toEpochDay()}"
            if (st.marcador(chave) == 0) {
                val contas = snap.lancs.filter { it.tipo == TipoLanc.DESPESA && !it.realizado && !it.dia.isBefore(hoje) && !it.dia.isAfter(hoje.plusDays(2)) }
                val atrasadas = snap.lancs.filter { it.tipo == TipoLanc.DESPESA && !it.realizado && it.dia.isBefore(hoje) && it.dia.isAfter(hoje.minusDays(30)) }
                if (contas.isNotEmpty() || atrasadas.isNotEmpty()) {
                    st.marcar(chave, 1)
                    val partes = mutableListOf<String>()
                    if (contas.isNotEmpty()) partes += "${contas.size} conta(s) vencem até ${hoje.plusDays(2).dayOfMonth}/${hoje.plusDays(2).monthValue}: " +
                        contas.take(3).joinToString(", ") { "${it.descricao} ${Money.format(it.valor)}" }
                    if (atrasadas.isNotEmpty()) partes += "${atrasadas.size} conta(s) em atraso."
                    notificar(ctx, 3000, "Contas a pagar", partes.joinToString(" "))
                }
            }
        }
        // Metas com prazo próximo e fora do ritmo (uma vez por mês)
        if (cfg.notifMetas) {
            snap.metas.forEach { m ->
                val prazo = m.prazo?.let { LocalDate.ofEpochDay(it) } ?: return@forEach
                if (m.acumulado < m.alvo && !prazo.isBefore(hoje) && !prazo.isAfter(hoje.plusDays(30))) {
                    val chave = "meta_${mk}_${m.id}"
                    if (st.marcador(chave) == 0) {
                        st.marcar(chave, 1)
                        notificar(ctx, 4500 + m.id.toInt(), "Meta perto do prazo", "\"${m.nome}\": faltam ${Money.format(m.alvo - m.acumulado)} até ${prazo.dayOfMonth}/${prazo.monthValue}.")
                    }
                }
            }
        }
        // Fechamento: último dia do mês
        if (cfg.notifFechamento && hoje.dayOfMonth == hoje.lengthOfMonth() && st.marcador("fech_$mk") == 0) {
            st.marcar("fech_$mk", 1)
            val r = f.resumo(f.mesAtual)
            notificar(
                ctx, 5000, "Fechamento do mês",
                "Entrou ${Money.format(r.receitas)}, saiu ${Money.format(r.despesas)}, investido ${Money.format(r.aportes)}. Sobrou ${Money.formatSigned(r.resultado)}.",
            )
        }
        // Resumo diário (a partir das 19h)
        if (cfg.notifDiario && java.time.LocalTime.now().hour >= 19 && st.marcador("dia_${hoje.toEpochDay()}") == 0) {
            st.marcar("dia_${hoje.toEpochDay()}", 1)
            val b = f.budget()
            notificar(ctx, 6000, "Resumo de hoje", "Gasto hoje: ${Money.format(f.gastoHoje())}. Limite para amanhã: ${Money.format(b.dailyFromTomorrow)}. Saldo: ${Money.format(f.saldo)}.")
        }
        // Resumo semanal (domingo)
        if (cfg.notifSemanal && hoje.dayOfWeek == DayOfWeek.SUNDAY && st.marcador("sem_${hoje.toEpochDay()}") == 0) {
            st.marcar("sem_${hoje.toEpochDay()}", 1)
            notificar(ctx, 7000, "Resumo da semana", "Gasto na semana: ${Money.format(f.gastoSemana())}. Saldo: ${Money.format(f.saldo)}. Investimentos: ${Money.format(f.investTotal().atual)}.")
        }
    }
}

class VerificacaoWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        Alertas.verificar(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}
