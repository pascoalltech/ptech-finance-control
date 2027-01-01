@file:OptIn(ExperimentalMaterial3Api::class)

package br.pascoalltech.financecontrol

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.screens.AtualizacoesScreen
import br.pascoalltech.financecontrol.ui.screens.Calculadora
import br.pascoalltech.financecontrol.ui.screens.ConfigScreen
import br.pascoalltech.financecontrol.ui.screens.ComprarScreen
import br.pascoalltech.financecontrol.ui.screens.ContasScreen
import br.pascoalltech.financecontrol.ui.screens.DesafioScreen
import br.pascoalltech.financecontrol.ui.screens.DividasScreen
import br.pascoalltech.financecontrol.ui.screens.FixasScreen
import br.pascoalltech.financecontrol.ui.screens.RaioXScreen
import br.pascoalltech.financecontrol.ui.screens.ReservaScreen
import br.pascoalltech.financecontrol.ui.screens.GastosScreen
import br.pascoalltech.financecontrol.ui.screens.HomeScreen
import br.pascoalltech.financecontrol.ui.screens.InvestDetalhe
import br.pascoalltech.financecontrol.ui.screens.InvestForm
import br.pascoalltech.financecontrol.ui.screens.InvestScreen
import br.pascoalltech.financecontrol.ui.screens.LancamentoForm
import br.pascoalltech.financecontrol.ui.screens.LockScreen
import br.pascoalltech.financecontrol.ui.screens.MetasScreen
import br.pascoalltech.financecontrol.ui.screens.RelatoriosScreen
import br.pascoalltech.financecontrol.ui.theme.FinanceTheme
import br.pascoalltech.financecontrol.update.AtualizacaoViewModel

private data class Aba(val rota: String, val nome: String, val icone: ImageVector)

private val ABAS = listOf(
    Aba("inicio", "Início", Icons.Filled.Home),
    Aba("gastos", "Gastos", Icons.AutoMirrored.Filled.ReceiptLong),
    Aba("invest", "Investir", Icons.AutoMirrored.Filled.TrendingUp),
    Aba("metas", "Metas", Icons.Filled.Flag),
    Aba("relatorios", "Relatórios", Icons.Filled.BarChart),
)

class MainActivity : FragmentActivity() {
    private val vm: MainViewModel by viewModels()
    private var bloqueado = mutableStateOf(true)
    private var saiuEm = 0L
    private var configLida = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) bloqueado.value = savedInstanceState.getBoolean("bloqueado", true)
        // Usado no teste automático de telas: abre com dados de demonstração e numa rota específica.
        val demo = intent.getBooleanExtra("demo", false)
        val rotaInicial = intent.getStringExtra("rota")
        if (demo) vm.carregarDemo()
        setContent {
            val snap by vm.snapshot.collectAsState()
            FinanceTheme(snap.cfg.tema) {
                if (!snap.carregado) {
                    Box(Modifier.fillMaxSize()) {}
                    return@FinanceTheme
                }
                LaunchedEffect(Unit) {
                    if (!configLida) {
                        configLida = true
                        if (!snap.cfg.temPin && savedInstanceState == null) bloqueado.value = false
                    }
                }
                if (snap.cfg.temPin && bloqueado.value) {
                    LockScreen(
                        biometria = snap.cfg.biometria,
                        onBiometria = { pedirBiometria() },
                        verificar = { vm.pinCorreto(it) },
                        onOk = { bloqueado.value = false },
                    )
                } else {
                    App(vm, rotaInicial)
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("bloqueado", bloqueado.value)
    }

    override fun onStop() {
        super.onStop()
        saiuEm = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        val cfg = vm.snapshot.value.cfg
        if (saiuEm > 0 && cfg.temPin && SystemClock.elapsedRealtime() - saiuEm >= cfg.bloqueioMin * 60_000L) bloqueado.value = true
    }

    private fun pedirBiometria() {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                bloqueado.value = false
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Ptech Finance Control")
            .setSubtitle("Confirme sua identidade")
            .setNegativeButtonText("Usar PIN")
            .build()
        try {
            prompt.authenticate(info)
        } catch (_: Exception) {
        }
    }
}

@Composable
private fun App(vm: MainViewModel, rotaInicial: String?) {
    val nav = rememberNavController()
    val at: AtualizacaoViewModel = viewModel()
    val snap by vm.snapshot.collectAsState()
    val mes by vm.mes.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var abaGastos by rememberSaveable { mutableIntStateOf(0) }
    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) pedirPermissao.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (rotaInicial != null && rotaInicial != "inicio") nav.navigate(rotaInicial)
    }
    LaunchedEffect(Unit) { at.procurarDoDia { vm.aviso("Versão ${it.nome} disponível em Configurações › Atualizações") } }
    LaunchedEffect(Unit) { vm.mensagens.collect { snackbar.showSnackbar(it) } }
    val atual = nav.currentBackStackEntryAsState().value?.destination?.route
    val principal = ABAS.any { it.rota == atual }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (principal) NavigationBar {
                ABAS.forEach { a ->
                    NavigationBarItem(
                        selected = atual == a.rota,
                        onClick = {
                            nav.navigate(a.rota) {
                                popUpTo("inicio") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(a.icone, null) },
                        label = { Text(a.nome, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (atual == "gastos") FloatingActionButton(onClick = { nav.navigate("lanc/DESPESA/0") }) { Icon(Icons.Filled.Add, "Novo lançamento") }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            NavHost(nav, startDestination = "inicio") {
                composable("inicio") {
                    HomeScreen(
                        snap, vm,
                        onNovo = { t -> nav.navigate("lanc/${t.name}/0") },
                        onAporte = { if (snap.invs.isEmpty()) nav.navigate("invest_form/0") else nav.irPara("invest") },
                        onOrcamento = { abaGastos = 2; nav.irPara("gastos") },
                        onLancamento = { l -> nav.navigate("lanc/${l.tipo.name}/${l.id}") },
                        ir = { r -> if (ABAS.any { it.rota == r }) nav.irPara(r) else nav.navigate(r) },
                    )
                }
                composable("contas") { ContasScreen(snap, vm, { l -> nav.navigate("lanc/${l.tipo.name}/${l.id}") }) { nav.popBackStack() } }
                composable("comprar") { ComprarScreen(snap) { nav.popBackStack() } }
                composable("raiox") { RaioXScreen(snap, vm) { nav.popBackStack() } }
                composable("reserva") { ReservaScreen(snap, vm) { nav.popBackStack() } }
                composable("dividas") { DividasScreen(snap, vm) { nav.popBackStack() } }
                composable("desafio") { DesafioScreen(snap, vm) { nav.popBackStack() } }
                composable("fixas") { FixasScreen(snap) { nav.popBackStack() } }
                composable("gastos") {
                    GastosScreen(snap, vm, mes, { vm.mes.value = it }, abaGastos, { abaGastos = it }) { l -> nav.navigate("lanc/${l.tipo.name}/${l.id}") }
                }
                composable("invest") { InvestScreen(snap, onNovo = { nav.navigate("invest_form/0") }, onAbrir = { nav.navigate("invest/$it") }, onCalc = { nav.navigate("calc") }) }
                composable("metas") { MetasScreen(snap, vm) }
                composable("relatorios") { RelatoriosScreen(snap, vm) }
                composable("config") { ConfigScreen(snap, vm, onAtualizacoes = { nav.navigate("atualizacoes") }) { nav.popBackStack() } }
                composable("atualizacoes") { AtualizacoesScreen(vm, at) { nav.popBackStack() } }
                composable("calc") { Calculadora { nav.popBackStack() } }
                composable("lanc") { LancamentoForm(snap, vm, 0, TipoLanc.DESPESA) { nav.popBackStack() } }
                composable(
                    "lanc/{tipo}/{id}",
                    arguments = listOf(navArgument("tipo") { type = NavType.StringType }, navArgument("id") { type = NavType.LongType }),
                ) { e ->
                    val tipo = runCatching { TipoLanc.valueOf(e.arguments?.getString("tipo") ?: "DESPESA") }.getOrDefault(TipoLanc.DESPESA)
                    LancamentoForm(snap, vm, e.arguments?.getLong("id") ?: 0, tipo) { nav.popBackStack() }
                }
                composable("invest_form/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    InvestForm(snap, vm, e.arguments?.getLong("id") ?: 0) { nav.popBackStack() }
                }
                composable("invest/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    val id = e.arguments?.getLong("id") ?: 0
                    InvestDetalhe(snap, vm, id, onEditar = { nav.navigate("invest_form/$id") }) { nav.popBackStack() }
                }
            }
        }
    }
}

private fun NavHostController.irPara(rota: String) = navigate(rota) {
    popUpTo("inicio") { saveState = true }
    launchSingleTop = true
    restoreState = true
}
