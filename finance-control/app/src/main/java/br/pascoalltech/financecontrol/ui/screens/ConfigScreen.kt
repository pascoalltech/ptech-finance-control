@file:OptIn(ExperimentalMaterial3Api::class)

package br.pascoalltech.financecontrol.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.BuildConfig
import br.pascoalltech.financecontrol.data.BackupJson
import br.pascoalltech.financecontrol.domain.Money
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.Snapshot
import br.pascoalltech.financecontrol.ui.components.CampoValor
import br.pascoalltech.financecontrol.ui.components.Chips
import br.pascoalltech.financecontrol.ui.components.Confirmar
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun ConfigScreen(snap: Snapshot, vm: MainViewModel, onAtualizacoes: () -> Unit, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val c = snap.cfg
    var saldoDlg by remember { mutableStateOf(false) }
    var pinDlg by remember { mutableStateOf(false) }
    var apagarTudo by remember { mutableStateOf(false) }
    var restaurar by remember { mutableStateOf<br.pascoalltech.financecontrol.data.BackupData?>(null) }
    var limites by remember { mutableStateOf(false) }
    val bioDisponivel = remember { BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) escopo.launch {
            val ok = runCatching {
                val json = BackupJson.exportar(vm.backup())
                withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
            }.isSuccess
            vm.aviso(if (ok) "Backup salvo" else "Não foi possível salvar o backup")
        }
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) escopo.launch {
            runCatching {
                val txt = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } } ?: error("vazio")
                BackupJson.importar(txt)
            }.onSuccess { restaurar = it }.onFailure { vm.aviso("Arquivo de backup inválido") }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Configurações") }, navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } })
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Secao("Conta", acao = { TextButton(onClick = { saldoDlg = true }) { Text("Alterar") } }) {
                LinhaValor("Saldo inicial (quando começou a usar)", Money.format(c.saldoInicial))
                LinhaValor("Reserva protegida", Money.format(c.reserva))
                Text("O saldo disponível é o saldo inicial + o que foi recebido − o que foi pago − aportes.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
            Secao("Orçamento e limites", acao = { TextButton(onClick = { limites = true }) { Text("Editar") } }) {
                LinhaValor("Limite semanal", if (c.limiteSemanal > 0) Money.format(c.limiteSemanal) else "—")
                LinhaValor("Teto diário", if (c.limiteDiario > 0) Money.format(c.limiteDiario) else "Automático")
                LinhaValor("Modo economia", if (c.modoEconomia) "Guardar ${Money.format(c.metaEconomia)}/mês" else "Desligado")
                Text("O orçamento mensal e os limites por categoria ficam em Gastos › Orçamento.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
            Secao("Aparência") {
                Chips(listOf("escuro", "claro", "sistema"), c.tema, { it.replaceFirstChar { ch -> ch.uppercase() } }) { t -> vm.config { it.copy(tema = t) } }
            }
            Secao("Segurança") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (c.temPin) "PIN ativado" else "Sem PIN", Modifier.weight(1f))
                    if (c.temPin) TextButton(onClick = { vm.removerPin() }) { Text("Remover") }
                    TextButton(onClick = { pinDlg = true }) { Text(if (c.temPin) "Trocar" else "Criar PIN") }
                }
                if (c.temPin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Desbloquear com biometria")
                            if (!bioDisponivel) Text("Não disponível neste aparelho", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                        }
                        Switch(checked = c.biometria && bioDisponivel, enabled = bioDisponivel, onCheckedChange = { b -> vm.config { it.copy(biometria = b) } })
                    }
                    Text("Bloquear depois de sair do app por", style = MaterialTheme.typography.labelLarge)
                    Chips(listOf(0, 1, 5, 15), c.bloqueioMin, { if (it == 0) "Na hora" else "$it min" }) { m -> vm.config { it.copy(bloqueioMin = m) } }
                }
                Text("Os dados ficam só neste aparelho, na área privada do app. Nenhuma senha bancária é pedida ou guardada.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
            }
            Secao("Notificações") {
                Alternar("Orçamento (50%, 70%, 85% e 100%)", c.notifOrcamento) { b -> vm.config { it.copy(notifOrcamento = b) } }
                Alternar("Contas perto do vencimento e limites de categoria", c.notifVencimentos) { b -> vm.config { it.copy(notifVencimentos = b) } }
                Alternar("Progresso das metas", c.notifMetas) { b -> vm.config { it.copy(notifMetas = b) } }
                Alternar("Fechamento do mês", c.notifFechamento) { b -> vm.config { it.copy(notifFechamento = b) } }
                Alternar("Resumo diário", c.notifDiario) { b -> vm.config { it.copy(notifDiario = b) } }
                Alternar("Resumo semanal (domingo)", c.notifSemanal) { b -> vm.config { it.copy(notifSemanal = b) } }
            }
            Secao("Atualizações", acao = { TextButton(onClick = onAtualizacoes) { Text("Abrir") } }) {
                LinhaValor("Versão instalada", BuildConfig.VERSION_NAME)
            }
            Secao("Backup e dados") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { exportar.launch("ptech-finance-backup-${LocalDate.now()}.json") }, Modifier.weight(1f)) { Text("Fazer backup") }
                    OutlinedButton(onClick = { importar.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.weight(1f)) { Text("Restaurar") }
                }
                Text("Guarde o arquivo de backup no Google Drive ou envie para você mesmo. Relatórios em PDF e Excel ficam na aba Relatórios.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { vm.carregarDemo() }, Modifier.weight(1f)) { Text("Carregar demo") }
                    FilledTonalButton(onClick = { vm.removerDemo() }, Modifier.weight(1f)) { Text("Remover demo") }
                }
                Text("Os dados demonstrativos ficam marcados e podem ser removidos sem afetar os seus.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { apagarTudo = true }) { Text("Excluir todos os dados", color = fin.vermelho) }
            }
            Text("Ptech Finance Control ${BuildConfig.VERSION_NAME} · funciona offline", style = MaterialTheme.typography.labelMedium, color = fin.texto2, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(30.dp))
        }
    }
    if (saldoDlg) {
        var saldo by remember { mutableStateOf(Money.plain(c.saldoInicial)) }
        var reserva by remember { mutableStateOf(Money.plain(c.reserva)) }
        AlertDialog(
            onDismissRequest = { saldoDlg = false },
            title = { Text("Conta") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoValor("Saldo inicial", saldo, { saldo = it })
                    CampoValor("Reserva protegida", reserva, { reserva = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.config { it.copy(saldoInicial = Money.parse(saldo) ?: 0, reserva = Money.parse(reserva) ?: 0, boasVindas = true) }
                    saldoDlg = false
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { saldoDlg = false }) { Text("Cancelar") } },
        )
    }
    if (limites) DialogoLimites(snap, vm) { limites = false }
    if (pinDlg) {
        var p1 by remember { mutableStateOf("") }
        var p2 by remember { mutableStateOf("") }
        val ok = p1.length in 4..6 && p1 == p2
        AlertDialog(
            onDismissRequest = { pinDlg = false },
            title = { Text("Criar PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoPin("PIN (4 a 6 números)", p1) { p1 = it }
                    CampoPin("Repita o PIN", p2) { p2 = it }
                    if (p2.isNotEmpty() && p1 != p2) Text("Os PINs não conferem", color = fin.vermelho)
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = { vm.definirPin(p1); pinDlg = false }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { pinDlg = false }) { Text("Cancelar") } },
        )
    }
    if (apagarTudo) Confirmar(
        "Excluir todos os dados?", "Apaga lançamentos, investimentos, metas e configurações deste aparelho. Faça um backup antes. Não pode ser desfeito.",
        "Excluir tudo", { vm.apagarTudo() }, { apagarTudo = false },
    )
    restaurar?.let { b ->
        Confirmar(
            "Restaurar backup?", "Os dados atuais serão substituídos por ${b.lancamentos.size} lançamentos, ${b.investimentos.size} investimentos e ${b.metas.size} metas do arquivo.",
            "Restaurar", { vm.restaurar(b) }, { restaurar = null },
        )
    }
}

@Composable
private fun Alternar(texto: String, valor: Boolean, onMudar: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = valor, onCheckedChange = onMudar)
    }
}

@Composable
fun CampoPin(rotulo: String, valor: String, onValor: (String) -> Unit) {
    OutlinedTextField(
        value = valor, onValueChange = { t -> onValor(t.filter { it.isDigit() }.take(6)) }, label = { Text(rotulo) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth(),
    )
}
