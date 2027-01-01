@file:OptIn(ExperimentalMaterial3Api::class)

package br.pascoalltech.financecontrol.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.BuildConfig
import br.pascoalltech.financecontrol.data.BackupData
import br.pascoalltech.financecontrol.ui.MainViewModel
import br.pascoalltech.financecontrol.ui.components.Confirmar
import br.pascoalltech.financecontrol.ui.components.LinhaValor
import br.pascoalltech.financecontrol.ui.components.Secao
import br.pascoalltech.financecontrol.ui.theme.LocalFin
import br.pascoalltech.financecontrol.update.AtualizacaoViewModel
import br.pascoalltech.financecontrol.update.CopiaAutomatica
import br.pascoalltech.financecontrol.update.Etapa
import br.pascoalltech.financecontrol.update.Versao
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AtualizacoesScreen(vm: MainViewModel, at: AtualizacaoViewModel, onVoltar: () -> Unit) {
    val fin = LocalFin.current
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val etapa by at.etapa.collectAsState()
    val copia by at.ultimaCopia.collectAsState()
    LaunchedEffect(Unit) { at.recarregarCopias() }
    var restaurar by remember { mutableStateOf<BackupData?>(null) }

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val p = at.etapa.value
        if (p is Etapa.Pronto && at.atualizador.podeInstalar()) at.copiarEInstalar(p) { ctx.startActivity(at.atualizador.telaDeInstalacao(it)) }
    }
    fun instalar(p: Etapa.Pronto) {
        if (at.atualizador.podeInstalar()) at.copiarEInstalar(p) { ctx.startActivity(at.atualizador.telaDeInstalacao(it)) }
        else runCatching { permissao.launch(at.atualizador.telaDePermissao()) }.onFailure { vm.aviso("Permita instalar apps desconhecidos nas configurações do Android") }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Atualizações") }, navigationIcon = { IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } })
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Secao("Versão do app") {
                LinhaValor("Instalada", BuildConfig.VERSION_NAME)
                when (val e = etapa) {
                    Etapa.Parado -> BotaoProcurar(at)
                    Etapa.Procurando -> {
                        Text("Procurando…")
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Etapa.EmDia -> {
                        Text("Você já está com a versão mais recente.", color = fin.texto2)
                        BotaoProcurar(at)
                    }
                    is Etapa.Disponivel -> {
                        Novidades(e.v)
                        Button(onClick = { at.baixar(e.v) }, Modifier.fillMaxWidth()) { Text(rotuloBaixar(e.v)) }
                    }
                    is Etapa.Baixando -> {
                        Text("Baixando a versão ${e.v.nome}… ${(e.progresso * 100).toInt()}%")
                        LinearProgressIndicator(progress = { e.progresso }, modifier = Modifier.fillMaxWidth())
                    }
                    is Etapa.Pronto -> {
                        Novidades(e.v)
                        Text("Arquivo baixado e conferido.", color = fin.texto2)
                        Button(onClick = { instalar(e) }, Modifier.fillMaxWidth()) { Text("Instalar") }
                    }
                    is Etapa.Falha -> {
                        Text(e.texto, color = fin.vermelho)
                        if (e.v != null) OutlinedButton(onClick = { at.baixar(e.v) }, Modifier.fillMaxWidth()) { Text("Tentar de novo") } else BotaoProcurar(at)
                    }
                }
                Text(
                    "Antes de instalar, o app faz uma cópia dos seus dados. O Android pede sua confirmação e, na primeira vez, a permissão para instalar.",
                    style = MaterialTheme.typography.labelMedium, color = fin.texto2,
                )
            }
            copia?.let { f ->
                Secao("Cópia antes da atualização") {
                    LinhaValor("Última cópia", QUANDO.format(Instant.ofEpochMilli(CopiaAutomatica.quando(f)).atZone(ZoneId.systemDefault())))
                    OutlinedButton(
                        onClick = { escopo.launch { runCatching { at.lerCopia(f) }.onSuccess { restaurar = it }.onFailure { vm.aviso("Não foi possível ler a cópia") } } },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Restaurar esta cópia") }
                    Text("Fica só dentro do app e some se ele for desinstalado. Para guardar fora, use Configurações › Fazer backup.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
                }
            }
            Text("Para procurar versões, o app acessa o GitHub. Seus dados financeiros não são enviados.", style = MaterialTheme.typography.labelMedium, color = fin.texto2)
        }
    }
    restaurar?.let { b ->
        Confirmar(
            "Restaurar cópia?", "Os dados atuais serão substituídos por ${b.lancamentos.size} lançamentos, ${b.investimentos.size} investimentos e ${b.metas.size} metas da cópia. O que foi lançado depois dela será perdido.",
            "Restaurar", { vm.restaurar(b) }, { restaurar = null },
        )
    }
}

private val QUANDO: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")

private fun rotuloBaixar(v: Versao) = if (v.tamanho > 0) "Baixar (%.1f MB)".format(br.pascoalltech.financecontrol.domain.Money.BR, v.tamanho / 1_000_000.0) else "Baixar"

@Composable
private fun BotaoProcurar(at: AtualizacaoViewModel) {
    Button(onClick = { at.procurar() }, Modifier.fillMaxWidth()) { Text("Procurar atualização") }
}

@Composable
private fun Novidades(v: Versao) {
    Text("Versão ${v.nome} disponível", style = MaterialTheme.typography.titleMedium)
    v.notas.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
}
