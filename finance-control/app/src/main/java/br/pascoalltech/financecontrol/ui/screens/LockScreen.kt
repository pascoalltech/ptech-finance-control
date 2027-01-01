package br.pascoalltech.financecontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import br.pascoalltech.financecontrol.ui.theme.LocalFin

@Composable
fun LockScreen(biometria: Boolean, onBiometria: () -> Unit, verificar: (String) -> Boolean, onOk: () -> Unit) {
    val fin = LocalFin.current
    var pin by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (biometria) onBiometria() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.Lock, null, tint = fin.azul, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text("Ptech Finance Control", style = MaterialTheme.typography.titleLarge)
        Text(if (erro) "PIN incorreto" else "Digite seu PIN", color = if (erro) fin.vermelho else fin.texto2)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(6) { i -> Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) fin.azul else fin.cardAlto)) }
        }
        Spacer(Modifier.height(28.dp))
        val teclas = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "bio", "0", "del")
        teclas.chunked(3).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                linha.forEach { t ->
                    when (t) {
                        "bio" -> Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            if (biometria) IconButton(onClick = onBiometria) { Icon(Icons.Filled.Fingerprint, "Biometria", tint = fin.azul, modifier = Modifier.size(32.dp)) }
                        }
                        "del" -> Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            IconButton(onClick = { pin = pin.dropLast(1); erro = false }) { Icon(Icons.AutoMirrored.Filled.Backspace, "Apagar") }
                        }
                        else -> FilledTonalButton(
                            onClick = {
                                if (pin.length < 6) {
                                    pin += t
                                    erro = false
                                    if (pin.length >= 4 && verificar(pin)) onOk() else if (pin.length == 6) { erro = true; pin = "" }
                                }
                            },
                            modifier = Modifier.size(72.dp), shape = CircleShape,
                        ) { Text(t, style = MaterialTheme.typography.titleLarge) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { erro = pin.isNotEmpty(); pin = "" }) { Text("Limpar") }
    }
}
