package arfoxcode.joaohouto.assistivemenutool

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Isi window: tab tepi saat tersembunyi, atau kartu dengan tombol tutup dan pegangan ukuran.
 * Sentuhan ditangani overlay; composable ini hanya menggambar.
 */
@Composable
fun MonitorWindow(
    stats: SystemStats, style: MonitorStyle, expanded: Boolean, dockRight: Boolean, scale: Float
) {
    if (!expanded) {
        MonitorDockTab(stats, style, dockRight)
        return
    }
    MonitorScale(scale) {
        Box {
            SystemMonitorCard(
                stats, style,
                modifier = Modifier.padding(8.dp).widthIn(min = 120.dp, max = 260.dp)
            )
            ControlBadge("\u2715", Alignment.TopEnd)
            ControlBadge("\u25E2", Alignment.BottomEnd)
        }
    }
}

@Composable
private fun BoxScope.ControlBadge(symbol: String, alignment: Alignment) {
    Box(
        modifier = Modifier
            .align(alignment)
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xE63A404A)),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = Color.White, fontSize = 11.sp)
    }
}
