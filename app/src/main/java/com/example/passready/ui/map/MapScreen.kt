package com.example.passready.ui.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.passready.data.model.Country
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.passready.data.map.WorldMap
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.passready.ui.components.CountryPickerField
import com.example.passready.ui.components.colors
import com.example.passready.ui.theme.Brown100
import com.example.passready.ui.theme.Brown900
import com.example.passready.ui.theme.Cream
import com.example.passready.ui.components.ErrorState
import com.example.passready.ui.components.LoadingState

@Composable
fun MapRoute(viewModel: MapViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val passport by viewModel.passport.collectAsStateWithLifecycle()
    val coloring by viewModel.coloring.collectAsStateWithLifecycle()
    val locate by viewModel.locate.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Runtime permission: asked only when the pin is tapped.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.locateMe() else viewModel.onLocationPermissionDenied()
    }
    val onLocate = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.locateMe() else permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    MapScreen(
        uiState = uiState,
        countries = viewModel.countries,
        passport = passport,
        coloring = coloring,
        locate = locate,
        onLocate = onLocate,
        onOpenAppSettings = { context.openAppSettings() },
        onPassportSelected = viewModel::onPassportSelected,
        onColorWithApi = viewModel::colorWithVisaApi,
        onColorWithSources = viewModel::colorWithSources,
        onClearColors = viewModel::clearColors,
        onRetry = viewModel::load,
        onCountryTap = viewModel::onCountryTapped,
        onClearSelection = viewModel::clearSelection,
    )
}

@Composable
fun MapScreen(
    uiState: MapUiState,
    countries: List<Country>,
    passport: Country?,
    coloring: ColoringState,
    onPassportSelected: (Country?) -> Unit,
    onColorWithApi: () -> Unit,
    onColorWithSources: () -> Unit,
    onClearColors: () -> Unit,
    locate: LocateState = LocateState.Idle,
    onLocate: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onRetry: () -> Unit,
    onCountryTap: (String?) -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        PassportBar(
            countries = countries,
            passport = passport,
            coloring = coloring,
            locate = locate,
            onLocate = onLocate,
            onOpenAppSettings = onOpenAppSettings,
            onPassportSelected = onPassportSelected,
            onColorWithApi = onColorWithApi,
            onColorWithSources = onColorWithSources,
        )

        when (uiState) {
            MapUiState.Loading -> LoadingState("Loading map…")
            is MapUiState.Error -> ErrorState(uiState.message, onRetry)
            is MapUiState.Success -> MapArea(
                map = uiState.map,
                selected = uiState.selected,
                coloring = coloring,
                onClearColors = onClearColors,
                onCountryTap = onCountryTap,
                onClearSelection = onClearSelection,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MapArea(
    map: WorldMap,
    selected: Country?,
    coloring: ColoringState,
    onClearColors: () -> Unit,
    onCountryTap: (String?) -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewState = rememberMapViewState()
    val colored = coloring as? ColoringState.Colored
    val visaColors = visaColors()
    val passportColor = MaterialTheme.colorScheme.onSurface
    val fills = remember(colored, visaColors, passportColor) {
        colored?.let { c ->
            c.colors.mapValues { (_, color) -> visaColors.getValue(color) } + (c.passportCode to passportColor)
        } ?: emptyMap()
    }
    // Edge to edge: no card, no margins. clipToBounds keeps zoomed-in drawing inside this area.
    Box(modifier.fillMaxWidth().clipToBounds()) {
        Box(Modifier.fillMaxSize()) {
            WorldMapCanvas(
                map = map,
                state = viewState,
                colors = mapColors(),
                selectedCode = selected?.code,
                onCountryTap = onCountryTap,
                modifier = Modifier.fillMaxSize(),
                fills = fills,
            )
            SelectionBanner(
                selected = selected,
                status = colored?.let { c ->
                    selected?.code?.let { code ->
                        when {
                            code == c.passportCode -> "Your passport"
                            c.labels[code] != null -> "${c.colors.getValue(code).label} · ${c.labels.getValue(code)}"
                            c.colors[code] != null -> c.colors.getValue(code).label
                            c.source == ColorSource.Sources -> "No data yet"
                            else -> null
                        }
                    }
                },
                onClose = onClearSelection,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    // Extra bottom space so the buttons sit above the raised Map button's strip.
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 34.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapButton(Icons.Filled.Add, "Zoom in", enabled = viewState.zoom < MAX_ZOOM) { viewState.zoomBy(2f) }
                MapButton(Icons.Filled.Remove, "Zoom out", enabled = viewState.zoom > MIN_ZOOM) { viewState.zoomBy(0.5f) }
                MapButton(Icons.Filled.CenterFocusStrong, "Show whole world", enabled = viewState.zoom > MIN_ZOOM) { viewState.reset() }
            }

            if (colored != null) {
                Legend(
                    title = if (colored.source == ColorSource.VisaApi) "Visa API" else "Official sources",
                    colors = colored.colors,
                    onClear = onClearColors,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 34.dp),
                )
            }
        }
    }
}

/** Small key in the corner: what each colour means, with how many countries have it. */
@Composable
private fun Legend(title: String, colors: Map<String, MapStatus>, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val palette = visaColors()
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.size(8.dp))
                IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove colours", modifier = Modifier.size(18.dp))
                }
            }
            // Only the statuses that are actually on the map.
            MapStatus.entries.forEach { color ->
                val count = colors.values.count { it == color }
                if (count == 0) return@forEach
                Row(
                    modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(palette.getValue(color), CircleShape)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "${color.label} · $count",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** Same colours as the rest of the app (see VisaCategory.colors()). */
@Composable
private fun visaColors(): Map<MapStatus, Color> = MapStatus.entries.associateWith { it.category.colors().accent }

@Composable
private fun MapButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp)) {
            Icon(icon, contentDescription = description)
        }
    }
}

/** "Add your passport": the map will later be coloured by this passport's visa rules. */
@Composable
private fun PassportBar(
    countries: List<Country>,
    passport: Country?,
    coloring: ColoringState,
    locate: LocateState,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPassportSelected: (Country?) -> Unit,
    onColorWithApi: () -> Unit,
    onColorWithSources: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
            CountryPickerField(
                label = if (passport == null) "Add your passport" else "Your passport",
                countries = countries,
                selected = passport,
                onSelected = onPassportSelected,
                placeholder = "Search your passport…",
                clearable = true,
            )
            Spacer(Modifier.size(10.dp))
            if (passport == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Add your passport to colour the map. Tap any country to select it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(8.dp))
                    LocateButton(locating = locate == LocateState.Locating, onClick = onLocate)
                }
                (locate as? LocateState.Failed)?.let { failed ->
                    Spacer(Modifier.size(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = failed.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        if (failed.canOpenSettings) {
                            TextButton(onClick = onOpenAppSettings) { Text("Settings") }
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorButton(
                        text = "Visa API",
                        icon = Icons.Filled.TravelExplore,
                        loading = coloring == ColoringState.Loading(ColorSource.VisaApi),
                        active = (coloring as? ColoringState.Colored)?.source == ColorSource.VisaApi,
                        onClick = onColorWithApi,
                        modifier = Modifier.weight(1f),
                    )
                    ColorButton(
                        text = "Sources",
                        icon = Icons.Filled.Public,
                        loading = coloring == ColoringState.Loading(ColorSource.Sources),
                        active = (coloring as? ColoringState.Colored)?.source == ColorSource.Sources,
                        onClick = onColorWithSources,
                        modifier = Modifier.weight(1f),
                    )
                }
                (coloring as? ColoringState.Message)?.let {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = it.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Small round "use my location" pin. */
@Composable
private fun LocateButton(locating: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = !locating,
        modifier = Modifier.size(40.dp),
    ) {
        if (locating) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.LocationOn, contentDescription = "Use my location", modifier = Modifier.size(20.dp))
        }
    }
}

/** Opens this app's page in the phone's settings (to allow a refused permission). */
private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** A small pill button: "colour the map from this source". */
@Composable
private fun ColorButton(
    text: String,
    icon: ImageVector,
    loading: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
    val padding = PaddingValues(horizontal = 12.dp)
    if (active) {
        Button(onClick = onClick, modifier = modifier.height(40.dp), contentPadding = padding) { content() }
    } else {
        OutlinedButton(onClick = onClick, enabled = !loading, modifier = modifier.height(40.dp), contentPadding = padding) { content() }
    }
}

/** Slides the name box in when a country is selected and out when it's cleared. */
@Composable
private fun SelectionBanner(selected: Country?, status: String?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    // Remember the last country so the box can still show it while sliding away.
    var shown by remember { mutableStateOf(selected) }
    if (selected != null) shown = selected
    AnimatedVisibility(
        visible = selected != null,
        modifier = modifier,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        shown?.let { SelectedCountryBox(it, status = status, onClose = onClose) }
    }
}

@Composable
private fun SelectedCountryBox(country: Country, status: String?, onClose: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(country.flag, fontSize = 26.sp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.widthIn(max = 220.dp)) {
                Text(
                    text = country.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                status?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Clear selection")
            }
        }
    }
}

/** Gray countries on a soft sea, like an old atlas. Visa colours are drawn on top. */
@Composable
private fun mapColors(): MapColors {
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    return if (dark) {
        MapColors(
            ocean = Color(0xFF13110F), land = Color(0xFF3E3A35), border = Color(0xFF1C1814), marker = Color(0xFF928A80),
            selected = MaterialTheme.colorScheme.primary, selectedBorder = Brown100,
        )
    } else {
        MapColors(
            ocean = Color(0xFFE4E9E4), land = Color(0xFFCFCAC2), border = Cream, marker = Color(0xFF8A8277),
            selected = MaterialTheme.colorScheme.primary, selectedBorder = Brown900,
        )
    }
}
