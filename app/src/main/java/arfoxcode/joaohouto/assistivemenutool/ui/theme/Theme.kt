package arfoxcode.joaohouto.assistivemenutool.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val MidnightScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF21143F),
    primaryContainer = Color(0xFF30264A),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFF9BA8FF),
    background = Color(0xFF101116),
    onBackground = Color(0xFFF4F2FA),
    surface = Color(0xFF1B1C25),
    onSurface = Color(0xFFF4F2FA),
    surfaceVariant = Color(0xFF292A35),
    onSurfaceVariant = Color(0xFFB7B4C5),
    outline = Color(0xFF41414F)
)

private val DaylightScheme = lightColorScheme(
    primary = Color(0xFF7555D9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE2FF),
    onPrimaryContainer = Color(0xFF28164F),
    secondary = Color(0xFF5264B8),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF20212A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF20212A),
    surfaceVariant = Color(0xFFEEEFF5),
    onSurfaceVariant = Color(0xFF777887),
    outline = Color(0xFFD9DAE4)
)

@Composable
fun AssistiveMenuToolTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (darkTheme) MidnightScheme else DaylightScheme,
        typography = Typography,
        content = content
    )
}
