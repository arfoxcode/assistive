package arfoxcode.joaohouto.assistivemenutool

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val PREVIEW_STATS = SystemStats(
    storageUsed = 79_000_000_000, storageTotal = 128_000_000_000,
    ramUsed = 3_100_000_000, ramTotal = 6_442_450_944,
    network = NetworkType.WIFI,
    rxPerSec = 1_258_291, txPerSec = 204_800,
    batteryTempC = 36.5f, batteryMinC = 34.8f, batteryMaxC = 38.2f,
    charging = false, thermalStatus = 0
)

/**
 * Pengaturan System Monitor: tema, set ikon, warna latar dan aksen.
 * Pemilih warna dikelola induk lewat [onColorRequest] ("monitorBg" / "monitorAccent").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonitorSettingsSection(
    settings: SettingsRepository,
    onColorRequest: (String) -> Unit
) {
    var style by remember { mutableStateOf(resolveMonitorStyle(settings)) }
    var scale by remember { mutableStateOf(settings.systemMonitorScale) }

    // Perubahan warna datang dari dialog di induk, jadi dengarkan prefs langsung.
    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            style = resolveMonitorStyle(settings)
        }
        settings.prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settings.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val themeLabels = listOf(
        MonitorTheme.CLASSIC to stringResource(R.string.monitor_style_classic),
        MonitorTheme.CYBER to stringResource(R.string.monitor_style_cyber),
        MonitorTheme.MODERN to stringResource(R.string.monitor_style_modern)
    )
    val iconLabels = listOf(
        MonitorIconSet.CLASSIC to stringResource(R.string.monitor_style_classic),
        MonitorIconSet.CYBER to stringResource(R.string.monitor_style_cyber),
        MonitorIconSet.MODERN to stringResource(R.string.monitor_style_modern)
    )

    ModernCard {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MonitorScale(scale) {
                SystemMonitorCard(
                    stats = PREVIEW_STATS,
                    style = style
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.label_monitor_size), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("${(scale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = scale,
            onValueChange = { scale = it },                                  // pratinjau saja
            onValueChangeFinished = { settings.systemMonitorScale = scale }, // simpan sekali
            valueRange = MONITOR_SCALE_MIN..MONITOR_SCALE_MAX,
            steps = 7
        )
        Spacer(Modifier.height(20.dp))
        ModernDivider()
        Spacer(Modifier.height(12.dp))

        Text(
            stringResource(R.string.label_monitor_theme),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        themeLabels.forEach { (theme, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { settings.systemMonitorTheme = theme.id }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(monitorDefaultBackground(theme))
                            .border(2.dp, monitorDefaultAccent(theme), RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.size(14.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                RadioButton(
                    selected = style.theme == theme,
                    onClick = { settings.systemMonitorTheme = theme.id }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        ModernDivider()
        Spacer(Modifier.height(12.dp))

        SettingRow(stringResource(R.string.label_monitor_icons)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                iconLabels.forEachIndexed { i, (set, label) ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(i, iconLabels.size),
                        onClick = { settings.systemMonitorIconSet = set.id },
                        selected = style.iconSet == set
                    ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        ModernDivider()
        Spacer(Modifier.height(8.dp))

        ColorChip(
            label = stringResource(R.string.label_monitor_bg),
            color = androidx.compose.ui.graphics.Color(
                style.background ?: monitorDefaultBackground(style.theme).toArgbInt()
            )
        ) { onColorRequest("monitorBg") }
        ColorChip(
            label = stringResource(R.string.label_monitor_accent),
            color = androidx.compose.ui.graphics.Color(
                style.accent ?: monitorDefaultAccent(style.theme).toArgbInt()
            )
        ) { onColorRequest("monitorAccent") }

        if (style.background != null || style.accent != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    settings.systemMonitorBgColor = null
                    settings.systemMonitorAccentColor = null
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.action_reset_colors)) }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.hint_monitor_how),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int = this.toArgb()
