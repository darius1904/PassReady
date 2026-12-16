package com.example.passready.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.passready.ui.theme.PassReadyTheme

/** The five tabs, left to right. The middle one (Map) is drawn as a big round button. */
enum class TopLevelTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: Any,
) {
    VisaCheck("Visa check", Icons.Filled.TravelExplore, Icons.Outlined.TravelExplore, VisaCheckTab),
    Sources("Sources", Icons.Filled.Public, Icons.Outlined.Public, SourcesTab),
    Map("Map", Icons.Filled.Map, Icons.Outlined.Map, MapTab),
    More("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, MoreTab),
    Profile("Profile", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, ProfileTab),
}

private val BarHeight = 68.dp
private val CenterButtonSize = 64.dp
/** How far the round Map button sticks out above the bar. */
internal val CenterOverhang = 22.dp

@Composable
fun PassReadyBottomBar(
    selectedTab: TopLevelTab?,
    onTabSelected: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The box is taller than the bar so the raised button is fully tappable.
    Box(modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .padding(top = CenterOverhang)
                .fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopLevelTab.entries.forEach { tab ->
                        if (tab == TopLevelTab.Map) {
                            // Leave room for the round button and show its label under it.
                            CenterLabel(selected = selectedTab == tab, modifier = Modifier.weight(1f))
                        } else {
                            TabItem(
                                tab = tab,
                                selected = selectedTab == tab,
                                onClick = { onTabSelected(tab) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            }
        }

        CenterButton(
            selected = selectedTab == TopLevelTab.Map,
            onClick = { onTabSelected(TopLevelTab.Map) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun TabItem(
    tab: TopLevelTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        // Small line on top of the selected tab, like in the reference design.
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .width(36.dp)
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CenterLabel(selected: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxHeight().padding(bottom = 8.dp), contentAlignment = Alignment.BottomCenter) {
        Text(
            text = TopLevelTab.Map.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CenterButton(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(CenterButtonSize)
            .shadow(elevation = if (selected) 10.dp else 6.dp, shape = CircleShape)
            .background(primary, CircleShape)
            .border(4.dp, MaterialTheme.colorScheme.surface, CircleShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                contentDescription = "Map"
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (selected) TopLevelTab.Map.selectedIcon else TopLevelTab.Map.unselectedIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BottomBarPreview() {
    PassReadyTheme {
        PassReadyBottomBar(selectedTab = TopLevelTab.VisaCheck, onTabSelected = {})
    }
}

@Preview(showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BottomBarDarkPreview() {
    PassReadyTheme {
        PassReadyBottomBar(selectedTab = TopLevelTab.Map, onTabSelected = {})
    }
}
