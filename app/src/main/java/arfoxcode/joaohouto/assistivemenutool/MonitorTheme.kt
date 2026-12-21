package arfoxcode.joaohouto.assistivemenutool

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

enum class MonitorTheme(val id: String) {
    CLASSIC("classic"),
    CYBER("cyber"),
    MODERN("modern");

    companion object {
        fun fromId(id: String?): MonitorTheme =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

private data class MonitorPalette(
    val background: Color,
    val surface: Color,
    val foreground: Color,
    val muted: Color,
    val accent: Color,
    val secondary: Color,
    val track: Color
)

private fun palette(theme: MonitorTheme) = when (theme) {
    MonitorTheme.CLASSIC -> MonitorPalette(
        background = Color(0xFF242629),
        surface = Color(0xFF303338),
        foreground = Color(0xFFF1F2F3),
        muted = Color(0xFF9DA3AA),
        accent = Color(0xFFB7C0C9),
        secondary = Color(0xFF7F8994),
        track = Color(0xFF484D54)
    )
    MonitorTheme.CYBER -> MonitorPalette(
        background = Color(0xFF080D12),
        surface = Color(0xFF0D151D),
        foreground = Color(0xFFE5FFF9),
        muted = Color(0xFF6D8992),
        accent = Color(0xFF00F5C8),
        secondary = Color(0xFF00A8FF),
        track = Color(0xFF18313A)
    )
    MonitorTheme.MODERN -> MonitorPalette(
        background = Color(0xFF20242B),
        surface = Color(0xFF303640),
        foreground = Color(0xFFF5F7FA),
        muted = Color(0xFFAAB3BF),
        accent = Color(0xFF8CC8FF),
        secondary = Color(0xFFB6A2FF),
        track = Color(0xFF4A5360)
    )
}

/**
 * Theme-aware system monitor content. The parent overlay owns window placement,
 * drag gestures and sampling; this composable only renders the supplied snapshot.
 */
@Composable
fun SystemMonitorCard(
    stats: SystemStats,
    theme: MonitorTheme = MonitorTheme.CLASSIC,
    modifier: Modifier = Modifier
) {
    val colors = palette(theme)
    val storagePercent = percent(stats.storageUsed, stats.storageTotal)
    val ramPercent = percent(stats.ramUsed, stats.ramTotal)
    val cyber = theme == MonitorTheme.CYBER
    val shape = when (theme) {
        MonitorTheme.CYBER -> RoundedCornerShape(5.dp)
        MonitorTheme.CLASSIC -> RoundedCornerShape(12.dp)
        MonitorTheme.MODERN -> RoundedCornerShape(24.dp)
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (cyber) Modifier.border(1.dp, colors.accent.copy(alpha = 0.7f), shape)
                else Modifier
            ),
        color = colors.background,
        shape = shape,
        shadowElevation = if (theme == MonitorTheme.MODERN) 8.dp else 3.dp
    ) {
        when (theme) {
            MonitorTheme.CLASSIC -> ClassicMonitor(stats, storagePercent, ramPercent, colors)
            MonitorTheme.CYBER -> CyberMonitor(stats, storagePercent, ramPercent, colors)
            MonitorTheme.MODERN -> ModernMonitor(stats, storagePercent, ramPercent, colors)
        }
    }
}

@Composable
private fun ClassicMonitor(
    stats: SystemStats,
    storage: Int,
    ram: Int,
    colors: MonitorPalette
) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ClassicRow("▣", "Memori", storage, colors)
        ClassicRow("▤", "RAM", ram, colors)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⇅", color = colors.accent, fontSize = 16.sp, modifier = Modifier.size(width = 25.dp, height = 20.dp))
            Text(networkLabel(stats.network), color = colors.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("↓ ${formatRate(stats.rxPerSec)}  ↑ ${formatRate(stats.txPerSec)}", color = colors.foreground, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ClassicRow(icon: String, label: String, value: Int, colors: MonitorPalette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, color = colors.accent, fontSize = 16.sp, modifier = Modifier.size(width = 25.dp, height = 20.dp))
        Text(label, color = colors.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text("$value%", color = colors.foreground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CyberMonitor(
    stats: SystemStats,
    storage: Int,
    ram: Int,
    colors: MonitorPalette
) {
    Column(
        modifier = Modifier.padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("[ SYS / MONITOR ]", color = colors.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        CyberBar("STO", storage, colors.accent, colors)
        CyberBar("RAM", ram, colors.secondary, colors)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("NET ${networkCode(stats.network)}", color = colors.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text("▲ ${formatRate(stats.txPerSec)}  ▼ ${formatRate(stats.rxPerSec)}", color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        }
    }
}

@Composable
private fun CyberBar(label: String, value: Int, accent: Color, colors: MonitorPalette) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = colors.muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(10) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (index < (value / 10f).roundToInt()) accent else colors.track)
                )
            }
        }
        Text("$value%", color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}

@Composable
private fun ModernMonitor(
    stats: SystemStats,
    storage: Int,
    ram: Int,
    colors: MonitorPalette
) {
    Column(
        modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModernRing("STO", storage, colors.accent, colors)
            ModernRing("RAM", ram, colors.secondary, colors)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⇅", color = colors.accent, fontSize = 21.sp)
                Text(formatRate(stats.rxPerSec), color = colors.foreground, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("NET", color = colors.muted, fontSize = 9.sp)
            }
        }
        Text(
            "${networkLabel(stats.network)}  ↓ ${formatRate(stats.rxPerSec)}  ↑ ${formatRate(stats.txPerSec)}",
            color = colors.muted,
            fontSize = 10.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun ModernRing(label: String, value: Int, accent: Color, colors: MonitorPalette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
            Canvas(Modifier.size(43.dp)) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = colors.track,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = value.coerceIn(0, 100) * 3.6f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text("$value%", color = colors.foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(3.dp))
        Text(label, color = colors.muted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
    }
}

private fun networkLabel(type: NetworkType): String = when (type) {
    NetworkType.WIFI -> "WiFi"
    NetworkType.CELLULAR -> "Seluler"
    NetworkType.OTHER -> "Jaringan"
    NetworkType.NONE -> "Offline"
}

private fun networkCode(type: NetworkType): String = when (type) {
    NetworkType.WIFI -> "WIFI"
    NetworkType.CELLULAR -> "CELL"
    NetworkType.OTHER -> "OTHER"
    NetworkType.NONE -> "OFFLINE"
}

private fun formatRate(bytesPerSecond: Long): String {
    if (bytesPerSecond < 0L) return "0 B/s"
    val value = bytesPerSecond.toDouble()
    return when {
        value >= 1024.0 * 1024.0 -> String.format("%.1f MB/s", value / (1024.0 * 1024.0))
        value >= 1024.0 -> String.format("%.0f KB/s", value / 1024.0)
        else -> String.format("%.0f B/s", value)
    }
}
