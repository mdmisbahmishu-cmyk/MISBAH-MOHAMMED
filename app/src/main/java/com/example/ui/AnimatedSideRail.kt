package com.example.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PortalHeaderBlue

/**
 * Exponential ease-out curve (`expo.out`, 600ms) matching the smooth FLIP-style
 * collapsible sidebar rail animation (`toggleRail()`).
 */
val ExpoOutEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
const val RAIL_ANIMATION_DURATION_MS = 600

private data class RailMenuItem(
    val dest: FmsDestination,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

private val railItems = listOf(
    RailMenuItem(FmsDestination.Dashboard, "Dashboard", Icons.Filled.Dashboard, "rail_home"),
    RailMenuItem(FmsDestination.PmuKirana, "PMU Bill Entry", Icons.Filled.Inventory2, "rail_pmu"),
    RailMenuItem(FmsDestination.AiAutoFill, "Scan / Speak AI", Icons.Filled.AutoAwesome, "rail_ai"),
    RailMenuItem(FmsDestination.FinancialEntry, "Diet Bill Entry", Icons.Filled.EditNote, "rail_diet"),
    RailMenuItem(FmsDestination.Documents, "Official Docs", Icons.Filled.Description, "rail_docs"),
    RailMenuItem(FmsDestination.Vendors, "Vendor & Bank", Icons.Filled.Storefront, "rail_vendors"),
    RailMenuItem(FmsDestination.PreviousBills, "Previous Bills", Icons.Filled.History, "rail_history"),
    RailMenuItem(FmsDestination.Reports, "Reports & Calc", Icons.Filled.Assessment, "rail_reports"),
    RailMenuItem(FmsDestination.BackupRestore, "Cloud Backup", Icons.Filled.CloudUpload, "rail_backup"),
    RailMenuItem(FmsDestination.DeskAccess, "User Login / OTP", Icons.Filled.Settings, "rail_desk_access"),
    RailMenuItem(FmsDestination.Settings, "Schools & Users", Icons.Filled.Settings, "rail_settings")
)

/**
 * Smooth collapsible navigation rail with `expo.out` 600ms clip-reveal animation
 * and tactile sound feedback on every item tap.
 */
@Composable
fun AnimatedFmsRail(
    expanded: Boolean,
    isWideScreen: Boolean,
    currentDest: FmsDestination,
    schoolName: String,
    onSelectDestination: (FmsDestination) -> Unit
) {
    val tactile = LocalTactileFeedback.current
    val targetWidth: Dp = when {
        expanded -> 228.dp
        isWideScreen -> 72.dp
        else -> 0.dp
    }

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = tween(durationMillis = RAIL_ANIMATION_DURATION_MS, easing = ExpoOutEasing),
        label = "rail_width_expo_out"
    )

    if (animatedWidth <= 1.dp) return

    Row(
        modifier = Modifier
            .width(animatedWidth)
            .fillMaxHeight()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (expanded) {
                Surface(
                    color = PortalHeaderBlue.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "TGMREIS FMS",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PortalHeaderBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = schoolName.ifBlank { "Active Institution" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(4.dp))
            }

            railItems.forEach { item ->
                val isSelected = currentDest == item.dest
                val bg = if (isSelected) PortalHeaderBlue.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surface
                val fg = if (isSelected) PortalHeaderBlue else MaterialTheme.colorScheme.onSurfaceVariant

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable {
                            tactile?.playTap()
                            onSelectDestination(item.dest)
                        }
                        .padding(horizontal = if (expanded) 12.dp else 0.dp)
                        .testTag(item.tag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                    if (expanded) {
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
