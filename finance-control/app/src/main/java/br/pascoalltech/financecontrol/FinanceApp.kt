package br.pascoalltech.financecontrol

import android.app.Application
import br.pascoalltech.financecontrol.data.AppDatabase
import br.pascoalltech.financecontrol.data.Repository
import br.pascoalltech.financecontrol.data.SettingsStore
import br.pascoalltech.financecontrol.work.Alertas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FinanceApp : Application() {
    val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.criar(this), SettingsStore(this))
        escopo.launch { repo.garantirCategorias() }
        runCatching { Alertas.criarCanal(this) }
        runCatching { Alertas.agendar(this) }
    }
}
