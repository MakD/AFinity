package com.makd.afinity.ui.components

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

@Stable
class GridCellWidth internal constructor() {
    internal var px by mutableIntStateOf(0)

    var columnCount by mutableIntStateOf(0)
        internal set

    @Composable
    fun orElse(fallback: Dp): Dp {
        val current = px
        if (current <= 0) return fallback
        return with(LocalDensity.current) { current.toDp() }
    }

    fun track(columns: GridCells): GridCells = TrackedGridCells(columns, this)
}

@Composable fun rememberGridCellWidth(): GridCellWidth = remember { GridCellWidth() }

private data class TrackedGridCells(val columns: GridCells, val sink: GridCellWidth) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> =
        with(columns) { calculateCrossAxisCellSizes(availableSize, spacing) }
            .also { sizes ->
                sink.px = sizes.maxOrNull() ?: 0
                sink.columnCount = sizes.size
            }
}
