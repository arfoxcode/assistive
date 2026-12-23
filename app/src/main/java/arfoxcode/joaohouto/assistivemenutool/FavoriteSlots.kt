package arfoxcode.joaohouto.assistivemenutool

/** Slot tengah grid Favorit dipakai tombol Kembali. */
internal const val FAVORITES_CENTER_SLOT = 4

/**
 * Pindahkan aplikasi lama di slot tengah ke slot kosong pertama.
 * Jika semua slot terisi, datanya dibiarkan (tidak dihapus).
 */
internal fun freeCenterSlot(slots: List<AppShortcut>): List<AppShortcut> {
    val center = slots.getOrNull(FAVORITES_CENTER_SLOT) ?: return slots
    if (center.isEmpty) return slots
    val target = slots.indices.firstOrNull { it != FAVORITES_CENTER_SLOT && slots[it].isEmpty } ?: return slots
    return slots.toMutableList().apply {
        this[target] = center.copy(slotIndex = target)
        this[FAVORITES_CENTER_SLOT] = AppShortcut.empty(FAVORITES_CENTER_SLOT)
    }
}
