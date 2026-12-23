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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// Model
// ─────────────────────────────────────────────────────────────────────────────

enum class MonitorTheme(val id: String) {
    CLASSIC("classic"),
    CYBER("cyber"),
    MODERN("modern");

    companion object {
        fun fromId(id: String?): MonitorTheme =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

/** Set ikon dipilih terpisah dari tema. Bawaan: CLASSIC. */
enum class MonitorIconSet(val id: String) {
    CLASSIC("classic"),
    CYBER("cyber"),
    MODERN("modern");

    companion object {
        fun fromId(id: String?): MonitorIconSet =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

private enum class MonitorIconKind { STORAGE, RAM, NETWORK }

/** Gaya hasil gabungan tema + set ikon + override warna pengguna (null = bawaan tema). */
data class MonitorStyle(
    val theme: MonitorTheme = MonitorTheme.CLASSIC,
    val iconSet: MonitorIconSet = MonitorIconSet.CLASSIC,
    val background: Int? = null,
    val accent: Int? = null
)

fun resolveMonitorStyle(settings: SettingsRepository) = MonitorStyle(
    theme = MonitorTheme.fromId(settings.systemMonitorTheme),
    iconSet = MonitorIconSet.fromId(settings.systemMonitorIconSet),
    background = settings.systemMonitorBgColor,
    accent = settings.systemMonitorAccentColor
)

fun monitorDefaultBackground(theme: MonitorTheme): Color = basePalette(theme).background
fun monitorDefaultAccent(theme: MonitorTheme): Color = basePalette(theme).accent

// ─────────────────────────────────────────────────────────────────────────────
// Palet
// ─────────────────────────────────────────────────────────────────────────────

private data class MonitorPalette(
    val background: Color,
    val foreground: Color,
    val muted: Color,
    val accent: Color,
    val secondary: Color,
    val track: Color
)

private fun basePalette(theme: MonitorTheme) = when (theme) {
    MonitorTheme.CLASSIC -> MonitorPalette(
        background = Color(0xFF242629),
        foreground = Color(0xFFF1F2F3),
        muted = Color(0xFF9DA3AA),
        accent = Color(0xFFB7C0C9),
        secondary = Color(0xFF7F8994),
        track = Color(0xFF484D54)
    )
    MonitorTheme.CYBER -> MonitorPalette(
        background = Color(0xFF080D12),
        foreground = Color(0xFFE5FFF9),
        muted = Color(0xFF6D8992),
        accent = Color(0xFF00F5C8),
        secondary = Color(0xFF00A8FF),
        track = Color(0xFF18313A)
    )
    MonitorTheme.MODERN -> MonitorPalette(
        background = Color(0xFF20242B),
        foreground = Color(0xFFF5F7FA),
        muted = Color(0xFFAAB3BF),
        accent = Color(0xFF8CC8FF),
        secondary = Color(0xFFB6A2FF),
        track = Color(0xFF4A5360)
    )
}

private fun palette(style: MonitorStyle): MonitorPalette {
    var p = basePalette(style.theme)
    style.background?.let { argb ->
        val fg = if (isLightColor(argb)) Color(0xFF16181C) else Color(0xFFF5F7FA)
        p = p.copy(
            background = Color(argb),
            foreground = fg,
            muted = fg.copy(alpha = 0.65f),
            track = fg.copy(alpha = 0.18f)
        )
    }
    style.accent?.let { argb ->
        p = p.copy(accent = Color(argb), secondary = Color(argb).copy(alpha = 0.7f))
    }
    return p
}

private fun iconRes(set: MonitorIconSet, kind: MonitorIconKind): Int = when (set) {
    MonitorIconSet.CLASSIC -> when (kind) {
        MonitorIconKind.STORAGE -> R.drawable.ic_mon_storage_classic
        MonitorIconKind.RAM -> R.drawable.ic_mon_ram_classic
        MonitorIconKind.NETWORK -> R.drawable.ic_mon_network_classic
    }
    MonitorIconSet.CYBER -> when (kind) {
        MonitorIconKind.STORAGE -> R.drawable.ic_mon_storage_cyber
        MonitorIconKind.RAM -> R.drawable.ic_mon_ram_cyber
        MonitorIconKind.NETWORK -> R.drawable.ic_mon_network_cyber
    }
    MonitorIconSet.MODERN -> when (kind) {
        MonitorIconKind.STORAGE -> R.drawable.ic_mon_storage_modern
        MonitorIconKind.RAM -> R.drawable.ic_mon_ram_modern
        MonitorIconKind.NETWORK -> R.drawable.ic_mon_network_modern
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Kartu utama
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Isi widget. Overlay yang mengurus posisi, geser, dan sampling; composable ini
 * hanya menggambar [stats]. [expanded] = tampilan detail, false = ringkas.
 */
@Composable
fun SystemMonitorCard(
    stats: SystemStats,
    style: MonitorStyle,
    modifier: Modifier = Modifier
) {
    val colors = palette(style)
    val storage = percentOrNull(stats.storageUsed, stats.storageTotal)
    val ram = percentOrNull(stats.ramUsed, stats.ramTotal)
    val shape = when (style.theme) {
        MonitorTheme.CYBER -> RoundedCornerShape(5.dp)
        MonitorTheme.CLASSIC -> RoundedCornerShape(12.dp)
        MonitorTheme.MODERN -> RoundedCornerShape(24.dp)
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (style.theme == MonitorTheme.CYBER)
                    Modifier.border(1.dp, colors.accent.copy(alpha = 0.7f), shape)
                else Modifier
            ),
        color = colors.background,
        shape = shape,
        shadowElevation = if (style.theme == MonitorTheme.MODERN) 8.dp else 3.dp
    ) {
        when (style.theme) {
            MonitorTheme.CLASSIC -> ClassicMonitor(stats, storage, ram, style, colors)
            MonitorTheme.CYBER -> CyberMonitor(stats, storage, ram, style, colors)
            MonitorTheme.MODERN -> ModernMonitor(stats, storage, ram, style, colors)
        }
    }
}

@Composable
private fun MonitorIcon(style: MonitorStyle, kind: MonitorIconKind, tint: Color, size: Dp = 16.dp) {
    Icon(
        painter = painterResource(iconRes(style.iconSet, kind)),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(size)
    )
}

private fun pct(value: Int?) = if (value == null) "--%" else "$value%"

// ── Tab tepi: tampilan tersembunyi yang tidak mencolok ──────────────────────

@Composable
fun MonitorDockTab(stats: SystemStats, style: MonitorStyle, right: Boolean) {
    val colors = palette(style)
    val corner = if (style.theme == MonitorTheme.CYBER) 6.dp else 16.dp
    val shape = if (right) RoundedCornerShape(topStart = corner, bottomStart = corner)
    else RoundedCornerShape(topEnd = corner, bottomEnd = corner)
    val font = if (style.theme == MonitorTheme.CYBER) FontFamily.Monospace else FontFamily.Default
    val temp = stats.batteryTempC
    Column(
        // Lebar tetap supaya tab tidak bergoyang saat angka berubah.
        modifier = Modifier
            .width(48.dp)
            .clip(shape)
            .background(colors.background.copy(alpha = 0.8f))
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        DockItem(style, MonitorIconKind.STORAGE, pct(percentOrNull(stats.storageUsed, stats.storageTotal)), colors.accent, colors.foreground, font)
        DockItem(style, MonitorIconKind.RAM, pct(percentOrNull(stats.ramUsed, stats.ramTotal)), colors.secondary, colors.foreground, font)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("BAT", color = colors.muted, fontFamily = font, fontSize = 8.sp)
            Text(
                if (temp == null) "--" else "${temp.roundToInt()}\u00B0C",
                color = levelColor(temp?.let { temperatureLevel(it) }, colors),
                fontFamily = font, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DockItem(
    style: MonitorStyle, kind: MonitorIconKind, value: String, tint: Color, text: Color, font: FontFamily
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MonitorIcon(style, kind, tint, 14.dp)
        Text(value, color = text, fontFamily = font, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ── Classic ─────────────────────────────────────────────────────────────────

@Composable
private fun ClassicMonitor(
    stats: SystemStats, storage: Int?, ram: Int?, style: MonitorStyle, colors: MonitorPalette
) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ClassicRow(style, MonitorIconKind.STORAGE, stringResource(R.string.monitor_storage), storageText(stats), pct(storage), colors)
        ClassicRow(style, MonitorIconKind.RAM, stringResource(R.string.monitor_ram), ramText(stats), pct(ram), colors)
        TemperatureLine(stringResource(R.string.monitor_battery_temp), stats, colors, FontFamily.Default)
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonitorIcon(style, MonitorIconKind.NETWORK, colors.accent)
            Spacer(Modifier.size(9.dp))
            Text(networkLabel(stats.network), color = colors.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(
                "↓ ${formatRate(stats.rxPerSec)}  ↑ ${formatRate(stats.txPerSec)}",
                color = colors.foreground, fontSize = 11.sp, fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ClassicRow(style: MonitorStyle, kind: MonitorIconKind, label: String, detail: String, value: String, colors: MonitorPalette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MonitorIcon(style, kind, colors.accent)
        Spacer(Modifier.size(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = colors.muted, fontSize = 12.sp)
            Text(detail, color = colors.muted, fontSize = 10.sp)
        }
        Spacer(Modifier.size(10.dp))
        Text(value, color = colors.foreground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ── Cyber ───────────────────────────────────────────────────────────────────

@Composable
private fun CyberMonitor(
    stats: SystemStats, storage: Int?, ram: Int?, style: MonitorStyle, colors: MonitorPalette
) {
    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("[ SYS / MONITOR ]", color = colors.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        CyberBar(style, MonitorIconKind.STORAGE, "STO", storage, colors.accent, colors)
        CyberDetail(storageText(stats), colors)
        CyberBar(style, MonitorIconKind.RAM, "RAM", ram, colors.secondary, colors)
        CyberDetail(ramText(stats), colors)
        TemperatureLine("TMP BAT", stats, colors, FontFamily.Monospace)
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MonitorIcon(style, MonitorIconKind.NETWORK, colors.accent, 13.dp)
                Text("NET ${networkCode(stats.network)}", color = colors.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
            Text(
                "▲ ${formatRate(stats.txPerSec)}  ▼ ${formatRate(stats.rxPerSec)}",
                color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun CyberBar(
    style: MonitorStyle, kind: MonitorIconKind, label: String, value: Int?, accent: Color, colors: MonitorPalette
) {
    val filled = ((value ?: 0) / 10f).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MonitorIcon(style, kind, accent, 13.dp)
        Text(label, color = colors.muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(10) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (index < filled) accent else colors.track)
                )
            }
        }
        Text(pct(value), color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}

// ── Modern ──────────────────────────────────────────────────────────────────

@Composable
private fun ModernMonitor(
    stats: SystemStats, storage: Int?, ram: Int?, style: MonitorStyle, colors: MonitorPalette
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
            ModernRing(style, MonitorIconKind.STORAGE, "STO", storageText(stats), storage, colors.accent, colors)
            ModernRing(style, MonitorIconKind.RAM, "RAM", ramText(stats), ram, colors.secondary, colors)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MonitorIcon(style, MonitorIconKind.NETWORK, colors.accent, 22.dp)
                Text(networkLabel(stats.network), color = colors.foreground, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("NET", color = colors.muted, fontSize = 9.sp)
            }
        }
        TemperatureLine(stringResource(R.string.monitor_battery_temp), stats, colors, FontFamily.Default)
        Text(
            "↓ ${formatRate(stats.rxPerSec)}  ↑ ${formatRate(stats.txPerSec)}",
            color = colors.muted,
            fontSize = 10.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun ModernRing(
    style: MonitorStyle, kind: MonitorIconKind, label: String, detail: String, value: Int?, accent: Color, colors: MonitorPalette
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
            Canvas(Modifier.size(43.dp)) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = colors.track, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent, startAngle = -90f,
                    sweepAngle = (value ?: 0).coerceIn(0, 100) * 3.6f, useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(pct(value), color = colors.foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            MonitorIcon(style, kind, colors.muted, 10.dp)
            Text(label, color = colors.muted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
        }
        Text(detail, color = colors.muted, fontSize = 9.sp)
    }
}

private fun storageText(stats: SystemStats) =
    formatUsage(stats.storageUsed, stats.storageTotal, BYTES_PER_GB_STORAGE)

private fun ramText(stats: SystemStats) =
    formatUsage(stats.ramUsed, stats.ramTotal, BYTES_PER_GB_RAM)

@Composable
private fun CyberDetail(text: String, colors: MonitorPalette) {
    Text(text, color = colors.muted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
}

@Composable
private fun TemperatureLine(label: String, stats: SystemStats, colors: MonitorPalette, font: FontFamily) {
    val celsius = stats.batteryTempC
    val level = celsius?.let { temperatureLevel(it) }
    val levelText = when (level) {
        TempLevel.NORMAL -> stringResource(R.string.monitor_temp_normal)
        TempLevel.WARM -> stringResource(R.string.monitor_temp_warm)
        TempLevel.HOT -> stringResource(R.string.monitor_temp_hot)
        null -> "--"
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.muted, fontFamily = font, fontSize = 11.sp)
            Text(
                "${formatTemperature(celsius)} \u00B7 $levelText",
                color = levelColor(level, colors), fontFamily = font, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            "Min ${formatTemperature(stats.batteryMinC)}  \u00B7  Max ${formatTemperature(stats.batteryMaxC)}",
            color = colors.muted, fontFamily = font, fontSize = 9.sp
        )
        val power = stats.charging?.let {
            stringResource(if (it) R.string.monitor_charging else R.string.monitor_on_battery)
        }
        val thermal = stats.thermalStatus?.let {
            stringResource(if (it == 0) R.string.monitor_thermal_ok else R.string.monitor_thermal_throttled)
        }
        val info = listOfNotNull(power, thermal).joinToString("  \u00B7  ")
        if (info.isNotEmpty()) Text(info, color = colors.muted, fontFamily = font, fontSize = 9.sp)
    }
}

private fun levelColor(level: TempLevel?, colors: MonitorPalette): Color = when (level) {
    TempLevel.HOT -> Color(0xFFFF6B57)
    TempLevel.WARM -> Color(0xFFFFB547)
    else -> colors.foreground
}

// ── Teks jaringan ───────────────────────────────────────────────────────────

@Composable
private fun networkLabel(type: NetworkType): String = stringResource(
    when (type) {
        NetworkType.WIFI -> R.string.monitor_net_wifi
        NetworkType.CELLULAR -> R.string.monitor_net_cellular
        NetworkType.OTHER -> R.string.monitor_net_other
        NetworkType.NONE -> R.string.monitor_net_offline
    }
)

private fun networkCode(type: NetworkType): String = when (type) {
    NetworkType.WIFI -> "WIFI"
    NetworkType.CELLULAR -> "CELL"
    NetworkType.OTHER -> "OTHER"
    NetworkType.NONE -> "OFFLINE"
}

/**
 * Perbesar/perkecil isi dengan mengubah densitas, sehingga dp, sp, dan ikon ikut
 * berskala dan tetap tajam (bukan hasil pembesaran bitmap).
 */
@Composable
fun MonitorScale(scale: Float, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(base.density * clampScale(scale), base.fontScale),
        content = content
    )
}
