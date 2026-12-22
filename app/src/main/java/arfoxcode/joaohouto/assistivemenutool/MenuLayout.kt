package arfoxcode.joaohouto.assistivemenutool

internal data class MenuCell(val slotIndex: Int, val tileSize: Int)

/** Posisi tile relatif terhadap pojok kiri-atas area terpakai. [span] = ukuran tile (1–3). */
internal data class MenuPlacement(val slotIndex: Int, val row: Int, val col: Int, val span: Int)

internal data class MenuLayout(val rows: Int, val cols: Int, val placements: List<MenuPlacement>)

/**
 * Hitung tata letak menu yang menyusut mengikuti slot terpakai.
 * Urutan [MenuLayout.placements] sama dengan urutan [cells].
 * Indeks slot tetap dibaca pada grid [gridCols]×[gridRows] penuh; yang dibuang hanya
 * baris dan kolom kosong di tepi.
 */
internal fun computeMenuLayout(
    cells: List<MenuCell>,
    gridCols: Int = 3,
    gridRows: Int = 3
): MenuLayout {
    if (cells.isEmpty()) return MenuLayout(rows = 1, cols = 1, placements = emptyList())

    val raw = cells.map { cell ->
        val index = cell.slotIndex.coerceIn(0, gridCols * gridRows - 1)
        val row = index / gridCols
        val col = index % gridCols
        val span = cell.tileSize.coerceIn(1, minOf(3, gridCols - col, gridRows - row))
        MenuPlacement(index, row, col, span)
    }
    val minRow = raw.minOf { it.row }
    val minCol = raw.minOf { it.col }
    val maxRow = raw.maxOf { it.row + it.span }
    val maxCol = raw.maxOf { it.col + it.span }

    return MenuLayout(
        rows = maxRow - minRow,
        cols = maxCol - minCol,
        placements = raw.map { it.copy(row = it.row - minRow, col = it.col - minCol) }
    )
}
