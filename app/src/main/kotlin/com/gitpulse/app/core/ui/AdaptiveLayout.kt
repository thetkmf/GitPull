package com.gitpulse.app.core.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppLayoutType {
    /** Phone portrait (< 600dp): Bottom NavigationBar + single column */
    COMPACT,
    /** Foldable unfolded / small tablet / phone landscape (600dp..839dp): NavigationRail + 2 columns */
    MEDIUM,
    /** Large tablet landscape (>= 840dp): NavigationRail + 3 columns */
    EXPANDED;

    val useNavigationRail: Boolean
        get() = this != COMPACT

    val gridColumns: Int
        get() = when (this) {
            COMPACT -> 1
            MEDIUM -> 2
            EXPANDED -> 3
        }

    companion object {
        fun fromWidth(width: Dp): AppLayoutType = when {
            width < 600.dp -> COMPACT
            width < 840.dp -> MEDIUM
            else -> EXPANDED
        }
    }
}
