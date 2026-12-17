package com.example.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.geocoding.PlaceSearchResult
import com.example.data.geocoding.PlaceSearchSource
import com.example.data.geocoding.PlaceSearchUiState
import com.example.data.repo.WeatherRepository
import com.example.domain.model.Place
import com.example.ui.designsystem.AuraBars
import com.example.ui.designsystem.AuraColors
import com.example.ui.designsystem.AuraShapes
import com.example.ui.designsystem.RetroPanel
import com.example.ui.designsystem.RetroShapes
import com.example.ui.designsystem.RetroTokens
import com.example.update.CheckOutcome
import com.example.update.UpdateChecker

@Composable
fun SettingsScreen(
    useMetric: Boolean,
    pirateWeatherApiKey: String,
    pirateWeatherWorking: Boolean = false,
    pirateWeatherAttempted: Boolean = false,
    savedPlaces: List<Place>,
    selectedPlaceId: String?,
    onSetUseMetric: (Boolean) -> Unit,
    onSavePirateWeatherApiKey: (String) -> Unit,

    onSelectPlace: (String) -> Unit,
    onAddPlace: (String, String, Double, Double) -> Unit,
    onRemovePlace: (String) -> Unit = {},
    placeSearchState: PlaceSearchUiState = PlaceSearchUiState.Idle,
    onSearchPlaces: (String) -> Unit = {},
    onClearPlaceSearch: () -> Unit = {},
    onAddSearchedPlace: (PlaceSearchResult) -> Unit = {},
    tickerVisible: Boolean = false,
    crtFilterEnabled: Boolean = true,
    onSetCrtFilterEnabled: (Boolean) -> Unit = {},
    alertsEnabled: Boolean = false,
    onSetAlertsEnabled: (Boolean) -> Unit = {},
    rainAlertsEnabled: Boolean = false,
    onSetRainAlertsEnabled: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAddPlaceDialog by remember { mutableStateOf(false) }
    var showSearchPlaceDialog by remember { mutableStateOf(false) }

    // 3.1: the notification permission is requested only here — when the
    // user turns alerts on — never on first launch. Below Android 13
    // there is no runtime permission; it is granted at install.
    val context = LocalContext.current
    var showAlertRationale by remember { mutableStateOf(false) }

    // 0.3.2: battery-exemption status for the Background updates row.
    // The widget's 60-minute update work is deferred by Doze while the
    // app is battery-optimized (the main widget was 86 minutes stale
    // on a 60-minute cadence). The exemption is requested ONLY from
    // that row, on the user's tap — never on launch, never
    // automatically. This block only reads the status.
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as PowerManager
    }
    fun isBatteryExempt(): Boolean =
        powerManager.isIgnoringBatteryOptimizations(context.packageName)
    var batteryExempt by remember { mutableStateOf(isBatteryExempt()) }
    // Re-check on resume: the user comes back here from the system
    // prompt, and the status may have changed.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryExempt = isBatteryExempt()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Fires the system battery-optimization prompt. Called only from
    // the Background updates row's button — never automatically.
    fun requestBatteryExemption() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    }
    // Build C: which toggle asked for the permission ("alerts" or "rain"),
    // so the grant turns on the right one.
    var permissionFor by remember { mutableStateOf<String?>(null) }
    val alertPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (permissionFor) {
                "alerts" -> onSetAlertsEnabled(true)
                "rain" -> onSetRainAlertsEnabled(true)
            }
        }
        // Denied: the toggle stays off — notifications cannot be delivered
        // without the permission, so enabling the work would be pointless.
        permissionFor = null
    }

    // Local function, declared before use (Kotlin local functions must be
    // declared before the call site in the same composable).
    fun onAlertsToggleChecked(checked: Boolean) {
        if (!checked) {
            onSetAlertsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            onSetAlertsEnabled(true)
        } else {
            permissionFor = "alerts"
            showAlertRationale = true
        }
    }

    // Build C: same permission flow as the alerts toggle, for rain.
    fun onRainToggleChecked(checked: Boolean) {
        if (!checked) {
            onSetRainAlertsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            onSetRainAlertsEnabled(true)
        } else {
            permissionFor = "rain"
            showAlertRationale = true
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            // Room for the floating phone bar, so the last row never
            // hides under it.
            bottom = AuraBars.contentBottomPadding(tickerVisible)
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "SETTINGS & REGION",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RetroTokens.Yellow
                )
                Text(
                    text = "UNIT PREFERENCES, LOCATIONS AND DATA SOURCES",
                    style = MaterialTheme.typography.labelSmall,
                    color = RetroTokens.TextSecondary
                )
            }
        }

        // Units Section
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Straighten,
                            contentDescription = "Units",
                            tint = RetroTokens.Yellow,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "USE METRIC UNITS",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                            Text(
                                text = (if (useMetric) "SI Metric (°C, km/h, hPa, mm)" else "US Customary (°F, mph, inHg, in)").uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }

                    Switch(
                        checked = useMetric,
                        onCheckedChange = onSetUseMetric,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = RetroTokens.Yellow,
                            checkedTrackColor = RetroTokens.PanelLight
                        )
                    )
                }
            }
        }

        // CRT Filter: the 90s CRT look (scanlines, aperture grille,
        // vignette) over the radar map. On by default — Robert asked
        // for the filter; this toggle turns it off without a rebuild.
        // Radar only: the chrome above the map stays crisp either way.
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = "CRT filter",
                            tint = RetroTokens.Yellow,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "CRT FILTER",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                            Text(
                                text = (if (crtFilterEnabled) "90s CRT look on the radar map - scanlines, phosphor mask and vignette" else "Radar map shown without the CRT effect").uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }

                    Switch(
                        checked = crtFilterEnabled,
                        onCheckedChange = onSetCrtFilterEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = RetroTokens.Yellow,
                            checkedTrackColor = RetroTokens.PanelLight
                        )
                    )
                }
            }
        }

        // Alert Notifications (3.1): a periodic check for the selected
        // place, every 15 minutes. Turning it on asks for the
        // notification permission (with a rationale) the first time.
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Alert notifications",
                            tint = RetroTokens.Yellow,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "ALERT NOTIFICATIONS",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                            Text(
                                text = (if (alertsEnabled) "Checked every 15 minutes for your selected place" else "Get notified when the NWS issues an alert for your selected place").uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }

                    Switch(
                        checked = alertsEnabled,
                        onCheckedChange = { onAlertsToggleChecked(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = RetroTokens.Yellow,
                            checkedTrackColor = RetroTokens.PanelLight
                        )
                    )
                }
            }
        }

        // Build C: rain-starting alerts. Off by default (opt-in); the
        // same 15-minute worker pass as NWS alerts, the same channel.
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = "Rain-starting alerts",
                            tint = RetroTokens.Border,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "RAIN-STARTING ALERTS",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                            Text(
                                text = (if (rainAlertsEnabled) "Checked every 15 minutes for your selected place" else "Get notified when rain is about to start for your selected place").uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }

                    Switch(
                        checked = rainAlertsEnabled,
                        onCheckedChange = { onRainToggleChecked(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = RetroTokens.Yellow,
                            checkedTrackColor = RetroTokens.PanelLight
                        )
                    )
                }
            }
        }

        // 0.3.2: background updates (battery-optimization exemption).
        // The widgets refresh on a 60-minute cadence, but Doze defers
        // that work while the app is battery-optimized — the main
        // widget was 86 minutes stale. The button below fires the
        // system prompt; nothing is requested until the user taps it,
        // and the system decides. Status re-checks on resume.
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Background updates",
                            tint = RetroTokens.Yellow,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BACKGROUND UPDATES",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                            Text(
                                text = (if (batteryExempt) "Battery optimization off - widget updates run on schedule" else "Battery optimization on - Doze can delay widget updates").uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (batteryExempt) {
                        Text(
                            text = "No action needed - the system will not delay Aura Weather's background updates.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                    } else {
                        Button(
                            onClick = { requestBatteryExemption() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RetroTokens.Yellow,
                                contentColor = RetroTokens.Background
                            ),
                            shape = RetroShapes.medium,
                            modifier = Modifier.testTag("request_battery_exemption")
                        ) {
                            Text("ALLOW BACKGROUND UPDATES")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Opens the system prompt - nothing changes until you allow it there. You can turn it off again in system Settings.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                    }
                }
            }
        }

        // Saved Places (no presets — the user adds their own places)
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = "Places",
                                tint = RetroTokens.Yellow,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "SAVED PLACES",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                        }

                        Button(
                            onClick = { showSearchPlaceDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RetroTokens.Yellow,
                                contentColor = RetroTokens.Background
                            ),
                            shape = RetroShapes.small
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Place", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "ADD", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    savedPlaces.forEach { place ->
                        val isSelected = place.id == selectedPlaceId
                        Surface(
                            color = if (isSelected) RetroTokens.PanelLight else RetroTokens.Panel,
                            shape = AuraShapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onSelectPlace(place.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = (if (place.stateCode.isNotBlank()) "${place.name}, ${place.stateCode}" else place.name).uppercase(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = RetroTokens.TextPrimary
                                    )
                                    Text(
                                        text = "${"%.2f".format(Locale.US, place.point.lat)}, ${"%.2f".format(Locale.US, place.point.lon)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = RetroTokens.TextSecondary
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = RetroTokens.Yellow
                                    )
                                }

                                // Remove (0.2.0): immediate on tap, no
                                // confirmation — the app has no
                                // destructive-confirmation pattern (the
                                // Pirate-key "Clear" is the precedent).
                                // Current Location has no remove button:
                                // it is the device's GPS place, re-created
                                // on every "use current location" tap.
                                if (place.id != WeatherRepository.CURRENT_LOCATION_ID) {
                                    IconButton(
                                        onClick = { onRemovePlace(place.id) },
                                        modifier = Modifier.testTag("remove_place_${place.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove ${place.name}",
                                            tint = RetroTokens.HeaderRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pirate Weather API Key & 1-Minute Rain
        item {
            var inputKey by remember(pirateWeatherApiKey) { mutableStateOf(pirateWeatherApiKey) }
            var isKeyVisible by remember { mutableStateOf(false) }
            var isSavedMessageVisible by remember { mutableStateOf(false) }

            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Pirate Weather Key",
                                tint = AuraColors.Warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "PIRATE WEATHER API KEY",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                        }

                        if (pirateWeatherApiKey.isNotBlank()) {
                            KeyStatusPill(pirateWeatherWorking, pirateWeatherAttempted)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "A Pirate Weather key turns on true 1-minute precipitation for the minute-cast - minute-by-minute rain for the next 60 minutes. Without a key, the minute-cast uses the 15-minute Open-Meteo interpolation. The \"KEY ACTIVE\" pill appears only once the app has actually fetched with your key. Free tier: 10,000 calls a month, no card required. Pirate Weather is a small community service with no SLA, and a new key can take about 20 minutes to go live. Core weather works keyless.".uppercase(),
                        style = MaterialTheme.typography.bodySmall,
                        color = RetroTokens.TextSecondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = inputKey,
                        onValueChange = {
                            inputKey = it
                            isSavedMessageVisible = false
                        },
                        label = { Text("Pirate Weather API Key".uppercase()) },
                        placeholder = { Text("Paste your API key here...".uppercase()) },
                        singleLine = true,
                        visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                Icon(
                                    imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isKeyVisible) "Hide key" else "Show key",
                                    tint = RetroTokens.TextSecondary
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = RetroTokens.TextPrimary,
                            unfocusedTextColor = RetroTokens.TextPrimary,
                            focusedBorderColor = RetroTokens.Yellow,
                            unfocusedBorderColor = RetroTokens.Border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (inputKey.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    inputKey = ""
                                    onSavePirateWeatherApiKey("")
                                }
                            ) {
                                Text("Clear".uppercase(), color = RetroTokens.HeaderRed)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Button(
                            onClick = {
                                onSavePirateWeatherApiKey(inputKey)
                                isSavedMessageVisible = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RetroTokens.Yellow,
                                contentColor = RetroTokens.Background
                            ),
                            shape = RetroShapes.medium
                        ) {
                            Text(if (isSavedMessageVisible) "SAVED!" else "SAVE KEY")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Need a key? Free API keys with 10,000 calls/month, no card required, are available at pirate-weather.apiable.io".uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = RetroTokens.TextSecondary
                    )
                }
            }
        }

        // Data Sources & Attributions
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Sources",
                            tint = RetroTokens.Yellow,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "DATA SOURCES & ATTRIBUTION",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RetroTokens.TextPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    AttributionRow("Weather & Alerts", "National Weather Service (NOAA / api.weather.gov)")
                    AttributionRow("Minute-Cast & AQI", "Open-Meteo.com (CC BY 4.0)")
                    AttributionRow("Place Search", "Open-Meteo Geocoding (CC BY 4.0) and Zippopotam.us")
                    AttributionRow("1-Minute Rain (with key)", "Pirate Weather (pirateweather.net)")
                    AttributionRow("Radar Reflectivity", "Iowa Environmental Mesonet (IEM) / NEXRAD")
                    AttributionRow("Radar Basemap", "Esri World Dark Gray Base")
                    AttributionRow("Satellite Imagery", "NASA GIBS (EOSDIS) GOES-East ABI")
                    AttributionRow("Display Fonts", "Fjalla One (numerals) and Barlow Condensed Bold (words), SIL Open Font License 1.1")
                    AttributionRow("Background Music", "WeatherStar-inspired tracks from the ws4kp project (netbymatt/ws4kp), AI-generated and unencumbered by copyright")
                }
            }
        }

        // In-app updater: manual check from Settings only — no
        // automatic check on launch, no background check. The
        // check reads the GitHub releases list; a newer stable
        // release offers a download, which is verified (SHA-256
        // + signer) before it reaches the installer.
        item {
            RetroPanel(shape = RetroShapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "App updates",
                            tint = RetroTokens.Yellow,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "APP UPDATES",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetroTokens.TextPrimary
                            )
                            Text(
                                text = "Installed version ${BuildConfig.VERSION_NAME}".uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME) },
                            enabled = !UpdateChecker.checking,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RetroTokens.Yellow,
                                contentColor = RetroTokens.Background
                            ),
                            shape = RetroShapes.medium
                        ) {
                            Text("CHECK FOR UPDATES")
                        }

                        val available = UpdateChecker.availableVersion
                        if (available != null &&
                            UpdateChecker.downloadUrl != null &&
                            UpdateChecker.downloadProgress !in 0..100
                        ) {
                            Button(
                                onClick = { UpdateChecker.downloadAndInstall(context) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RetroTokens.Yellow,
                                    contentColor = RetroTokens.Background
                                ),
                                shape = RetroShapes.medium
                            ) {
                                Text("DOWNLOAD v$available".uppercase())
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when {
                        UpdateChecker.checking -> Text(
                            text = "Checking for updates...".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                        UpdateChecker.downloadProgress in 0..100 -> Text(
                            text = "Downloading version ${UpdateChecker.availableVersion}... ${UpdateChecker.downloadProgress}%".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                        UpdateChecker.availableVersion != null -> {
                            Text(
                                text = "Version ${UpdateChecker.availableVersion} is available.".uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = RetroTokens.TextSecondary
                            )
                            if (UpdateChecker.downloadUrl == null) {
                                Text(
                                    text = "It has no APK attached yet - check back later.".uppercase(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RetroTokens.TextSecondary
                                )
                            }
                            UpdateChecker.releaseNotes?.let { notes ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = notes.take(1000).uppercase(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RetroTokens.TextSecondary
                                )
                            }
                            if (UpdateChecker.downloadProgress == -2) {
                                Text(
                                    text = "The download failed - check your connection and try again.".uppercase(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RetroTokens.HeaderRed
                                )
                            }
                            if (UpdateChecker.downloadProgress == -3) {
                                Text(
                                    text = "That download failed its check and was deleted - try again.".uppercase(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RetroTokens.HeaderRed
                                )
                            }
                        }
                        UpdateChecker.lastCheckOutcome == CheckOutcome.UP_TO_DATE -> Text(
                            text = "You are up to date.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                        UpdateChecker.lastCheckOutcome == CheckOutcome.FAILED -> Text(
                            text = "The check failed - check your connection and try again.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.HeaderRed
                        )
                    }
                }
            }
        }

        // Emergency Warning Disclaimer
        item {
            RetroPanel(
                shape = RetroShapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Disclaimer",
                        tint = AuraColors.Warning,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Not an official NWS product. In an active tornado warning or severe weather emergency, always prioritize official National Weather Service broadcasts, NOAA Weather Radio, and local emergency management sirens.".uppercase(),
                        style = MaterialTheme.typography.bodySmall,
                        color = RetroTokens.TextSecondary
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showSearchPlaceDialog) {
        SearchPlaceDialog(
            searchState = placeSearchState,
            onQueryChange = onSearchPlaces,
            onPickResult = { result ->
                showSearchPlaceDialog = false
                onAddSearchedPlace(result)
            },
            onEnterCoordinates = {
                showSearchPlaceDialog = false
                onClearPlaceSearch()
                showAddPlaceDialog = true
            },
            onDismiss = {
                showSearchPlaceDialog = false
                onClearPlaceSearch()
            }
        )
    }

    if (showAddPlaceDialog) {
        AddPlaceDialog(
            onDismiss = { showAddPlaceDialog = false },
            onConfirm = { name, state, lat, lon ->
                showAddPlaceDialog = false
                onAddPlace(name, state, lat, lon)
            }
        )
    }

    // 3.1 rationale: shown before the permission request, only when the
    // user turns alerts on. "Not now" leaves the toggle off.
    if (showAlertRationale) {
        AlertDialog(
            onDismissRequest = { showAlertRationale = false },
            title = { Text("ALLOW NOTIFICATIONS?", color = RetroTokens.TextPrimary) },
            text = {
                Text(
                    text = (if (permissionFor == "rain") "Aura Weather checks the minute-cast every 15 minutes and notifies you when rain is about to start for your selected place. To receive those warnings, allow notifications." else "Aura Weather checks for National Weather Service alerts every 15 minutes and notifies you when a new one is issued for your selected place. To receive those warnings, allow notifications.").uppercase(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = RetroTokens.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAlertRationale = false
                        alertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RetroTokens.Yellow,
                        contentColor = RetroTokens.Background
                    ),
                    shape = RetroShapes.medium
                ) {
                    Text("ALLOW")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAlertRationale = false }) {
                    Text("NOT NOW", color = RetroTokens.TextSecondary)
                }
            },
            containerColor = RetroTokens.PanelLight
        )
    }
}

/**
 * Key status pill for the Settings key sections. Shows yellow
 * "KEY ACTIVE" once the key has actually delivered data, red "KEY
 * FAILED" once a fetch was attempted with the key and it never
 * delivered, and nothing when the key was never tried — so a
 * stored-but-failing key is visible instead of blank.
 */
@Composable
private fun KeyStatusPill(working: Boolean, attempted: Boolean) {
    if (working) {
        Surface(
            color = RetroTokens.Yellow,
            shape = AuraShapes.pill
        ) {
            Text(
                text = "KEY ACTIVE",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = RetroTokens.Background,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    } else if (attempted) {
        Surface(
            color = RetroTokens.HeaderRed,
            shape = AuraShapes.pill
        ) {
            Text(
                text = "KEY FAILED",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = RetroTokens.TextPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun AttributionRow(title: String, source: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = RetroTokens.TextPrimary
        )
        Text(
            text = source.uppercase(),
            style = MaterialTheme.typography.bodySmall,
            color = RetroTokens.TextSecondary
        )
    }
}

/**
 * Place search (0.2.0, addresses 0.4.0): the default add path. One
 * field takes a city, "City, ST", a zip code, or an exact street
 * address ("20 Ferguson Blvd, Dry Ridge, KY" goes to Nominatim);
 * results arrive debounced from the ViewModel and the user picks
 * one — never an auto-selected first result. "ENTER COORDINATES"
 * opens the manual lat/lon dialog, which stays as the secondary
 * path for power users.
 */
@Composable
private fun SearchPlaceDialog(
    searchState: PlaceSearchUiState,
    onQueryChange: (String) -> Unit,
    onPickResult: (PlaceSearchResult) -> Unit,
    onEnterCoordinates: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ADD A PLACE", color = RetroTokens.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onQueryChange(it)
                    },
                    label = { Text("City, zip code, or street address".uppercase()) },
                    placeholder = { Text("Try Crittenden, KY or 20 Ferguson Blvd".uppercase()) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = RetroTokens.TextPrimary,
                        unfocusedTextColor = RetroTokens.TextPrimary,
                        focusedBorderColor = RetroTokens.Yellow,
                        unfocusedBorderColor = RetroTokens.Border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("place_search_field")
                )

                when (val state = searchState) {
                    is PlaceSearchUiState.Idle -> {
                        Text(
                            text = "Search a city, \"City, ST\", a zip code, or a street address. Tap a result to add it.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                    }
                    is PlaceSearchUiState.Searching -> {
                        Text(
                            text = "Searching...".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.TextSecondary
                        )
                    }
                    is PlaceSearchUiState.Results -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.results.forEach { result ->
                                Surface(
                                    color = RetroTokens.Panel,
                                    shape = AuraShapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPickResult(result) }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(
                                            text = result.placeLine().uppercase(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = RetroTokens.TextPrimary
                                        )
                                        if (result.detailLine().isNotBlank()) {
                                            Text(
                                                text = result.detailLine().uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = RetroTokens.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        // Nominatim's usage policy requires attribution
                        // when its results are shown (0.4.0).
                        if (state.results.any { it.source == PlaceSearchSource.NOMINATIM }) {
                            Text(
                                text = "© OpenStreetMap contributors".uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = RetroTokens.TextSecondary
                            )
                        }
                    }
                    is PlaceSearchUiState.NoResults -> {
                        Text(
                            text = "No places found for '${state.query}' - check the spelling or add a state, e.g. Crittenden, KY.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.HeaderRed
                        )
                    }
                    is PlaceSearchUiState.Failed -> {
                        Text(
                            text = "Search failed - check your connection and try again.".uppercase(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RetroTokens.HeaderRed
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onEnterCoordinates) {
                Text("ENTER COORDINATES", color = RetroTokens.TextSecondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel".uppercase(), color = RetroTokens.TextSecondary)
            }
        },
        containerColor = RetroTokens.PanelLight
    )
}

@Composable
private fun AddPlaceDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var stateCode by remember { mutableStateOf("KY") }
    var latStr by remember { mutableStateOf("") }
    var lonStr by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ADD BY COORDINATES", color = RetroTokens.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("City or Place Name".uppercase()) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = RetroTokens.TextPrimary,
                        unfocusedTextColor = RetroTokens.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = stateCode,
                    onValueChange = { stateCode = it },
                    label = { Text("State Code (e.g. KY, OH)".uppercase()) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = RetroTokens.TextPrimary,
                        unfocusedTextColor = RetroTokens.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = latStr,
                    onValueChange = { latStr = it },
                    label = { Text("Latitude (e.g. 39.08)".uppercase()) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = RetroTokens.TextPrimary,
                        unfocusedTextColor = RetroTokens.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = lonStr,
                    onValueChange = { lonStr = it },
                    label = { Text("Longitude (e.g. -84.51)".uppercase()) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = RetroTokens.TextPrimary,
                        unfocusedTextColor = RetroTokens.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(text = errorMsg!!.uppercase(), color = RetroTokens.HeaderRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latStr.toDoubleOrNull()
                    val lon = lonStr.toDoubleOrNull()
                    if (name.isBlank() || lat == null || lon == null) {
                        errorMsg = "Please enter a valid name and coordinate numbers."
                    } else {
                        onConfirm(name, stateCode, lat, lon)
                    }
                }
            ) {
                Text("ADD LOCATION")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel".uppercase(), color = RetroTokens.TextSecondary)
            }
        },
        containerColor = RetroTokens.PanelLight
    )
}
