package br.pascoalltech.financecontrol.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class FinColors(
    val verde: Color,
    val vermelho: Color,
    val azul: Color,
    val ambar: Color,
    val roxo: Color,
    val ciano: Color,
    val card: Color,
    val cardAlto: Color,
    val texto2: Color,
    val linha: Color,
) {
    val paleta: List<Color> get() = listOf(azul, verde, ambar, vermelho, roxo, ciano, Color(0xFFF472B6), Color(0xFFA3E635), Color(0xFF94A3B8), Color(0xFFFB923C))
}

val Escuro = FinColors(
    verde = Color(0xFF22C55E), vermelho = Color(0xFFF05252), azul = Color(0xFF3B82F6), ambar = Color(0xFFF5B83D),
    roxo = Color(0xFFA78BFA), ciano = Color(0xFF22D3EE), card = Color(0xFF111A2E), cardAlto = Color(0xFF18233D),
    texto2 = Color(0xFF94A3B8), linha = Color(0xFF233150),
)

val Claro = FinColors(
    verde = Color(0xFF15803D), vermelho = Color(0xFFDC2626), azul = Color(0xFF2563EB), ambar = Color(0xFFB45309),
    roxo = Color(0xFF7C3AED), ciano = Color(0xFF0E7490), card = Color(0xFFFFFFFF), cardAlto = Color(0xFFEFF3FA),
    texto2 = Color(0xFF52607A), linha = Color(0xFFDCE3EF),
)

val LocalFin = staticCompositionLocalOf { Escuro }

private val tipografia = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun FinanceTheme(tema: String, content: @Composable () -> Unit) {
    val escuro = when (tema) {
        "claro" -> false
        "sistema" -> isSystemInDarkTheme()
        else -> true
    }
    val fin = if (escuro) Escuro else Claro
    val scheme = if (escuro) {
        darkColorScheme(
            primary = fin.azul, onPrimary = Color.White, secondary = fin.verde, onSecondary = Color.White,
            tertiary = fin.ambar, error = fin.vermelho, background = Color(0xFF070C18), onBackground = Color(0xFFE8EDF7),
            surface = Color(0xFF070C18), onSurface = Color(0xFFE8EDF7), surfaceVariant = fin.cardAlto, onSurfaceVariant = fin.texto2,
            surfaceContainer = fin.card, surfaceContainerHigh = fin.cardAlto, surfaceContainerHighest = Color(0xFF1F2B48),
            surfaceContainerLow = fin.card, outline = fin.linha, outlineVariant = fin.linha,
            primaryContainer = Color(0xFF1E3A70), onPrimaryContainer = Color(0xFFDCE7FF),
            secondaryContainer = Color(0xFF173B2A), onSecondaryContainer = Color(0xFFCFF7DD),
        )
    } else {
        lightColorScheme(
            primary = fin.azul, onPrimary = Color.White, secondary = fin.verde, tertiary = fin.ambar, error = fin.vermelho,
            background = Color(0xFFF4F6FB), surface = Color(0xFFF4F6FB), surfaceVariant = fin.cardAlto, onSurfaceVariant = fin.texto2,
            surfaceContainer = fin.card, surfaceContainerHigh = fin.cardAlto, surfaceContainerLow = fin.card, outline = fin.linha,
            primaryContainer = Color(0xFFDCE7FF), onPrimaryContainer = Color(0xFF0B2A66),
            secondaryContainer = Color(0xFFD7F5E2), onSecondaryContainer = Color(0xFF0B3B20),
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalFin provides fin) {
        MaterialTheme(colorScheme = scheme, typography = tipografia, content = content)
    }
}
