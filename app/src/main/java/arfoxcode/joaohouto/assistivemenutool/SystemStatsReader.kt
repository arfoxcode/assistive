package arfoxcode.joaohouto.assistivemenutool

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock

enum class NetworkType {
    WIFI,
    CELLULAR,
    OTHER,
    NONE
}

data class SystemStats(
    val storageUsed: Long,
    val storageTotal: Long,
    val ramUsed: Long,
    val ramTotal: Long,
    val network: NetworkType,
    val rxPerSec: Long,
    val txPerSec: Long,
    val batteryTempC: Float? = null   // null = tidak tersedia
)

/**
 * Reads device storage, memory and network traffic counters.
 *
 * This class contains no UI code. Keep one reader instance while monitoring so
 * network speeds can be calculated from consecutive samples.
 */
class SystemStatsReader(context: Context) {

    private val appContext = context.applicationContext

    /** Broadcast "sticky": receiver null langsung mengembalikan nilai terakhir, tanpa izin. */
    private fun readBatteryTemperature(): Float? = try {
        val intent = appContext.registerReceiver(
            null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
        )
        batteryCelsius(intent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0)
    } catch (_: Exception) {
        null
    }

    private var previousRxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var previousTxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var previousReadTimeMs = 0L

    @Synchronized
    fun read(): SystemStats {
        val storage = readStorage()
        val memory = readMemory()

        val now = SystemClock.elapsedRealtime()
        val rxNow = TrafficStats.getTotalRxBytes()
        val txNow = TrafficStats.getTotalTxBytes()
        val elapsed = if (previousReadTimeMs == 0L) 0L else now - previousReadTimeMs

        val rxSpeed = bytesPerSec(previousRxBytes, rxNow, elapsed)
        val txSpeed = bytesPerSec(previousTxBytes, txNow, elapsed)

        previousRxBytes = rxNow
        previousTxBytes = txNow
        previousReadTimeMs = now

        return SystemStats(
            storageUsed = storage.first,
            storageTotal = storage.second,
            ramUsed = memory.first,
            ramTotal = memory.second,
            network = readNetworkType(),
            rxPerSec = rxSpeed,
            txPerSec = txSpeed,
            batteryTempC = readBatteryTemperature()
        )
    }

    private fun readStorage(): Pair<Long, Long> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            val total = stat.totalBytes.coerceAtLeast(0L)
            val available = stat.availableBytes.coerceIn(0L, total)
            (total - available) to total
        } catch (_: Exception) {
            0L to 0L
        }
    }

    private fun readMemory(): Pair<Long, Long> {
        return try {
            val manager = appContext.getSystemService(ActivityManager::class.java)
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)

            val total = info.totalMem.coerceAtLeast(0L)
            val available = info.availMem.coerceIn(0L, total)
            (total - available) to total
        } catch (_: Exception) {
            0L to 0L
        }
    }

    private fun readNetworkType(): NetworkType {
        return try {
            val manager = appContext.getSystemService(ConnectivityManager::class.java)
            val network = manager.activeNetwork ?: return NetworkType.NONE
            val capabilities = manager.getNetworkCapabilities(network)
                ?: return NetworkType.NONE

            when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                    NetworkType.WIFI
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                    NetworkType.CELLULAR
                else -> NetworkType.OTHER
            }
        } catch (_: SecurityException) {
            NetworkType.NONE
        } catch (_: Exception) {
            NetworkType.NONE
        }
    }
}

/**
 * Converts a byte-counter delta into bytes per second.
 * Unsupported counters, reset counters and invalid elapsed times return zero.
 */
internal fun bytesPerSec(prev: Long, now: Long, elapsedMs: Long): Long {
    if (prev < 0L || now < 0L || now < prev || elapsedMs <= 0L) return 0L

    val delta = now - prev
    if (delta == 0L) return 0L

    return ((delta.toDouble() * 1000.0) / elapsedMs.toDouble())
        .coerceAtMost(Long.MAX_VALUE.toDouble())
        .toLong()
}

/**
 * Returns a safe percentage in the 0..100 range.
 */
internal fun percent(used: Long, total: Long): Int {
    if (used <= 0L || total <= 0L) return 0
    return ((used.toDouble() / total.toDouble()) * 100.0)
        .toInt()
        .coerceIn(0, 100)
}
