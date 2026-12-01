package com.example.wakeywakey.ui

import com.example.wakeywakey.BuildConfig
import kotlin.math.abs
import kotlin.math.roundToInt

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
) {
    // Secondary sub-screen navigation state
    var isPreferencesOpen by remember { mutableStateOf(false) }

    if (isPreferencesOpen) {
        PreferencesSubScreen(
            onBack = { isPreferencesOpen = false },
            modifier = modifier
        )
    } else {
        MainProfileView(
            onOpenPreferences = { isPreferencesOpen = true },
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainProfileView(
    onOpenPreferences: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sharedPrefs = remember(context) {
        context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
    }

    // Load persisted preferences
    var userName by remember {
        mutableStateOf(sharedPrefs.getString("user_name", "Wakey Traveler") ?: "Wakey Traveler")
    }
    var userBio by remember {
        mutableStateOf(sharedPrefs.getString("user_bio", "Commuter & Adventurer") ?: "Commuter & Adventurer")
    }
    var ringtoneUriString by remember {
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString() ?: ""
        mutableStateOf(sharedPrefs.getString("ringtone_uri", defaultUri) ?: defaultUri)
    }
    var ringtoneTitle by remember {
        val title = if (ringtoneUriString.isNotEmpty()) {
            getRingtoneTitle(context, Uri.parse(ringtoneUriString))
        } else {
            "Default Alarm Sound"
        }
        mutableStateOf(title)
    }
    var alertThresholdMeters by remember {
        mutableFloatStateOf(sharedPrefs.getFloat("alert_threshold_meters", 200f))
    }
    var isHeadsetOnlyEnabled by remember {
        mutableStateOf(sharedPrefs.getBoolean("headset_only_enabled", false))
    }

    var isEditingProfile by remember { mutableStateOf(false) }
    var editNameText by remember { mutableStateOf("") }
    var editBioText by remember { mutableStateOf("") }

    // Double-tap distance dialog state
    var showCustomDialog by remember { mutableStateOf(false) }
    var dialogInputText by remember { mutableStateOf("") }
    var dialogError by remember { mutableStateOf<String?>(null) }

    // Audio Preview Player
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewRingtone by remember { mutableStateOf<Ringtone?>(null) }

    fun stopAudioPreview() {
        previewRingtone?.stop()
        previewRingtone = null
        isPreviewPlaying = false
    }

    fun toggleAudioPreview() {
        if (isPreviewPlaying) {
            stopAudioPreview()
        } else {
            try {
                val uri = if (ringtoneUriString.isNotEmpty()) {
                    Uri.parse(ringtoneUriString)
                } else {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                }
                val ringtone = RingtoneManager.getRingtone(context, uri)
                if (ringtone != null) {
                    val audioUsage = if (isHeadsetOnlyEnabled) {
                        AudioAttributes.USAGE_MEDIA
                    } else {
                        AudioAttributes.USAGE_ALARM
                    }
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(audioUsage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                    ringtone.play()
                    previewRingtone = ringtone
                    isPreviewPlaying = true
                } else {
                    Toast.makeText(context, "Unable to play selected ringtone", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Audio error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopAudioPreview()
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intentData = result.data
            @Suppress("DEPRECATION")
            val pickedUri: Uri? = intentData?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (pickedUri != null) {
                ringtoneUriString = pickedUri.toString()
                ringtoneTitle = getRingtoneTitle(context, pickedUri)
                sharedPrefs.edit().putString("ringtone_uri", ringtoneUriString).apply()
                stopAudioPreview()
            }
        }
    }

    fun openRingtonePicker() {
        stopAudioPreview()
        val currentUri = if (ringtoneUriString.isNotEmpty()) Uri.parse(ringtoneUriString) else null
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Arrival Alarm Sound")
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        }
        ringtonePickerLauncher.launch(intent)
    }

    // Edit Profile Dialog
    if (isEditingProfile) {
        AlertDialog(
            onDismissRequest = { isEditingProfile = false },
            title = {
                Text("Edit Profile Details", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editNameText,
                        onValueChange = { editNameText = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editBioText,
                        onValueChange = { editBioText = it },
                        label = { Text("Subtitle / Bio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editNameText.isNotBlank()) {
                            userName = editNameText.trim()
                            userBio = editBioText.trim()
                            sharedPrefs.edit()
                                .putString("user_name", userName)
                                .putString("user_bio", userBio)
                                .apply()
                        }
                        isEditingProfile = false
                    }
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditingProfile = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Custom Threshold Input Dialog (5m - 5000m)
    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Set Arrival Distance") },
            text = {
                Column {
                    Text("Enter custom threshold distance in meters (5 - 5000):")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = dialogInputText,
                        onValueChange = {
                            dialogInputText = it
                            dialogError = null
                        },
                        label = { Text("Meters") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = dialogError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (dialogError != null) {
                        Text(
                            text = dialogError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val value = dialogInputText.toIntOrNull()
                        if (value != null && value in 5..5000) {
                            alertThresholdMeters = value.toFloat()
                            sharedPrefs.edit().putFloat("alert_threshold_meters", value.toFloat()).apply()
                            showCustomDialog = false
                        } else {
                            dialogError = "Please enter a valid number between 5 and 5000"
                        }
                    }
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // User Identity Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp)
                            .clickable {
                                editNameText = userName
                                editBioText = userBio
                                isEditingProfile = true
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Profile",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = userName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                Text(
                    text = userBio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }

        // Alarm Ringtone Picker Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Alarm Ringtone Sound",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Current Sound",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = ringtoneTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { toggleAudioPreview() }
                        ) {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = if (isPreviewPlaying) "Stop Preview" else "Play Preview",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { openRingtonePicker() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select Sound from System")
                }
            }
        }

        // Primary Sound Output Only (Earphones Route) Switch Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Headset,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Primary Sound Output Only",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Play alarm through connected earphones only (does not force loud phone speakers if earphones are plugged in)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = isHeadsetOnlyEnabled,
                    onCheckedChange = { checked ->
                        isHeadsetOnlyEnabled = checked
                        sharedPrefs.edit().putBoolean("headset_only_enabled", checked).apply()
                        stopAudioPreview()
                    }
                )
            }
        }

        // Proximity Radar Distance Card (Vector Scope + Custom Pin Thumb Slider)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Arrival Alarm Distance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "Ringtone will alert you when you come within this distance of your target location.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Vector Radar Scope Canvas
                ProximityRadarScope(
                    thresholdMeters = alertThresholdMeters,
                    onDoubleTapBadge = {
                        dialogInputText = alertThresholdMeters.toInt().toString()
                        dialogError = null
                        showCustomDialog = true
                    }
                )

                // Custom Location Pin Thumb Slider with Granular Short Steps (50m..500m) + Clean 100m Steps (600m..1000m)
                val sliderStepsList = remember {
                    listOf(50, 100, 150, 200, 250, 300, 350, 400, 450, 500, 600, 700, 800, 900, 1000)
                }
                val currentStepIndex = remember(alertThresholdMeters) {
                    val targetVal = alertThresholdMeters.roundToInt()
                    sliderStepsList.indices.minByOrNull { abs(sliderStepsList[it] - targetVal) }?.toFloat() ?: 3f
                }

                Slider(
                    value = currentStepIndex,
                    onValueChange = { newIdx ->
                        val idx = newIdx.roundToInt().coerceIn(0, sliderStepsList.lastIndex)
                        val selectedMeters = sliderStepsList[idx].toFloat()
                        alertThresholdMeters = selectedMeters
                        sharedPrefs.edit().putFloat("alert_threshold_meters", selectedMeters).apply()
                    },
                    valueRange = 0f..sliderStepsList.lastIndex.toFloat(),
                    steps = sliderStepsList.size - 2,
                    thumb = {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Interactive Tap-to-Snap Indicator Labels aligned to Slider Thumb Ticks
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val totalWidth = maxWidth
                    val thumbRadius = 15.dp
                    val activeTrackWidth = totalWidth - (thumbRadius * 2)
                    val currentSelectedInt = alertThresholdMeters.roundToInt()

                    val indicatorLabels = listOf(
                        Triple("50m", 50, 0f / 14f),
                        Triple("100m", 100, 1f / 14f),
                        Triple("200m", 200, 3f / 14f),
                        Triple("500m", 500, 9f / 14f),
                        Triple("1000m", 1000, 14f / 14f)
                    )

                    indicatorLabels.forEach { (textLabel, distVal, fraction) ->
                        val isSelected = currentSelectedInt == distVal
                        val labelCenterX = thumbRadius + (activeTrackWidth * fraction)

                        val approxLabelHalfWidth = when (textLabel.length) {
                            3 -> 11.dp
                            4 -> 15.dp
                            else -> 19.dp
                        }

                        val nudgeOffset = when (distVal) {
                            100 -> 8.dp
                            200 -> 10.dp
                            else -> 0.dp
                        }

                        val startPadding = (labelCenterX - approxLabelHalfWidth + nudgeOffset).coerceAtLeast(0.dp)

                        Text(
                            text = textLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = startPadding)
                                .clickable {
                                    alertThresholdMeters = distVal.toFloat()
                                    sharedPrefs.edit().putFloat("alert_threshold_meters", distVal.toFloat()).apply()
                                }
                        )
                    }
                }
            }
        }

        // New Preferences & Settings Navigation Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenPreferences() },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Preferences & System Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Theme mode, accent colors, vibration, and privacy",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open Preferences",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Application About Footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Feedback Survey Form Link (Placeholder URL)
            val feedbackFormUrl = "https://docs.google.com/forms/d/e/1FAIpQLSekJ_7PtWAHUhhCdSPXIkNaH_l_AykTCX6nJR2MNOBkx2Kzfg/viewform?usp=dialog"
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .clickable {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(feedbackFormUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Feedback,
                        contentDescription = "Feedback Survey",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share App Feedback / Survey Form",
                        style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = "WakeyWakey v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Location Tracking and Proximity Destination Alert",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProximityRadarScope(
    thresholdMeters: Float,
    onDoubleTapBadge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val gridLineColor = primaryColor.copy(alpha = 0.2f)
    val alertFillColor = primaryColor.copy(alpha = 0.25f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val maxRadius = (minOf(size.width, size.height) / 2f) * 0.82f

            // Concentric Grid Radar Rings
            drawCircle(color = gridLineColor, radius = maxRadius * 0.33f, center = Offset(centerX, centerY), style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(color = gridLineColor, radius = maxRadius * 0.66f, center = Offset(centerX, centerY), style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(color = gridLineColor, radius = maxRadius, center = Offset(centerX, centerY), style = Stroke(width = 2.dp.toPx()))

            // Crosshair axis lines
            drawLine(color = gridLineColor, start = Offset(centerX - maxRadius, centerY), end = Offset(centerX + maxRadius, centerY), strokeWidth = 1.dp.toPx())
            drawLine(color = gridLineColor, start = Offset(centerX, centerY - maxRadius), end = Offset(centerX, centerY + maxRadius), strokeWidth = 1.dp.toPx())

            // Scaling Alert Radius Ring based on thresholdMeters
            val normalizedRatio = (thresholdMeters.coerceIn(50f, 1000f) / 1000f).coerceIn(0.12f, 1.0f)
            val currentAlertRadius = maxRadius * normalizedRatio

            // Alert Fill Circle & Outline Ring
            drawCircle(color = alertFillColor, radius = currentAlertRadius, center = Offset(centerX, centerY))
            drawCircle(color = primaryColor, radius = currentAlertRadius, center = Offset(centerX, centerY), style = Stroke(width = 3.dp.toPx()))
        }

        // Center Target Destination Icon & Double-tapable Distance Badge
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Place,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = primaryContainer,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { onDoubleTapBadge() }
                        )
                    }
            ) {
                Text(
                    text = "📍 Alert Radius: ${thresholdMeters.toInt()}m",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun PreferencesSubScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sharedPrefs = remember(context) {
        context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
    }

    var themeMode by remember {
        mutableStateOf(sharedPrefs.getString("theme_mode", "system") ?: "system")
    }
    var accentTheme by remember {
        mutableStateOf(sharedPrefs.getString("accent_theme", "blue") ?: "blue")
    }
    var customHex by remember {
        mutableStateOf(sharedPrefs.getString("custom_accent_hex", "#1E88E5") ?: "#1E88E5")
    }
    var isVibrationEnabled by remember {
        mutableStateOf(sharedPrefs.getBoolean("vibration_enabled", true))
    }
    var isHideCoordinatesEnabled by remember {
        mutableStateOf(sharedPrefs.getBoolean("hide_coordinates_enabled", false))
    }

    // Custom Hex Color Picker Dialog State
    var showCustomHexDialog by remember { mutableStateOf(false) }
    var customHexInputText by remember { mutableStateOf("") }
    var customHexError by remember { mutableStateOf<String?>(null) }

    if (showCustomHexDialog) {
        AlertDialog(
            onDismissRequest = { showCustomHexDialog = false },
            title = { Text("Custom Accent Color (Hex)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Type a custom hex color code (e.g., #FF5722, #00E676, #D500F9):")
                    OutlinedTextField(
                        value = customHexInputText,
                        onValueChange = {
                            customHexInputText = it
                            customHexError = null
                        },
                        label = { Text("Hex Color Code") },
                        singleLine = true,
                        isError = customHexError != null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val previewColor = remember(customHexInputText) {
                        try {
                            val clean = if (customHexInputText.startsWith("#")) customHexInputText else "#$customHexInputText"
                            androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(clean))
                        } catch (_: Exception) {
                            null
                        }
                    }

                    if (previewColor != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = previewColor
                            ) {}
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Preview Accent Color", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    } else if (customHexError != null) {
                        Text(
                            text = customHexError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        try {
                            val clean = if (customHexInputText.startsWith("#")) customHexInputText else "#$customHexInputText"
                            android.graphics.Color.parseColor(clean) // Validate
                            customHex = clean
                            accentTheme = "custom"
                            sharedPrefs.edit()
                                .putString("accent_theme", "custom")
                                .putString("custom_accent_hex", clean)
                                .apply()
                            showCustomHexDialog = false
                        } catch (_: Exception) {
                            customHexError = "Invalid Hex color format (e.g. #FF5722)"
                        }
                    }
                ) {
                    Text("Apply Custom Color")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomHexDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Back Top Bar Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onBack() }) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back to Profile",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Preferences & System Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Appearance Theme Mode Card (System / Light / Dark)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Appearance Theme Mode",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Choose Light, Dark, or System Default",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (mode, label) ->
                        val isSelected = themeMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    themeMode = mode
                                    sharedPrefs.edit().putString("theme_mode", mode).apply()
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Accent Color Palette Card (Concealed Double-Tap Gesture Header)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    customHexInputText = customHex
                                    customHexError = null
                                    showCustomHexDialog = true
                                }
                            )
                        }
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Accent Color",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Custom color theme independent of system wallpaper",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val baseList = listOf(
                        "blue" to "Blue",
                        "green" to "Green",
                        "orange" to "Orange",
                        "purple" to "Purple"
                    ) + if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) listOf("dynamic" to "Wallpaper") else emptyList()

                    val colorsList = if (accentTheme == "custom") baseList + listOf("custom" to "Custom") else baseList

                    colorsList.forEach { (accentKey, label) ->
                        val isSelected = accentTheme == accentKey
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (accentKey == "custom") {
                                        customHexInputText = customHex
                                        customHexError = null
                                        showCustomHexDialog = true
                                    } else {
                                        accentTheme = accentKey
                                        sharedPrefs.edit().putString("accent_theme", accentKey).apply()
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Vibration Preference Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Vibration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Vibrate on Arrival",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Vibrate device along with ringtone alert",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = isVibrationEnabled,
                    onCheckedChange = { checked ->
                        isVibrationEnabled = checked
                        sharedPrefs.edit().putBoolean("vibration_enabled", checked).apply()
                    }
                )
            }
        }

        // 4. Privacy Preference Card (Hide Exact Coordinates)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isHideCoordinatesEnabled) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Hide Current Coordinates",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hide exact latitude & longitude text on Map Screen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = isHideCoordinatesEnabled,
                    onCheckedChange = { checked ->
                        isHideCoordinatesEnabled = checked
                        sharedPrefs.edit().putBoolean("hide_coordinates_enabled", checked).apply()
                    }
                )
            }
        }

        // 5. Battery Optimization Exemption Card (Unrestricted Background Execution)
        val isInspection = androidx.compose.ui.platform.LocalInspectionMode.current
        val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
        val isIgnoringBatteryOptimizations = remember(context, isInspection) {
            if (isInspection) {
                true
            } else {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && powerManager != null) {
                        powerManager.isIgnoringBatteryOptimizations(context.packageName)
                    } else {
                        true
                    }
                } catch (_: Exception) {
                    true
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.BatterySaver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Background Execution",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isIgnoringBatteryOptimizations) "Unrestricted (Optimized for Transit Alarms)"
                            else "Restricted by Android Battery Saver",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isIgnoringBatteryOptimizations) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }

                Text(
                    text = "Exempting WakeyWakey from Android battery optimization prevents the OS from stopping background tracking during long commutes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isIgnoringBatteryOptimizations && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Disable Battery Restrictions")
                    }
                }
            }
        }
    }
}

private fun getRingtoneTitle(context: Context, uri: Uri): String {
    return try {
        val ringtone = RingtoneManager.getRingtone(context, uri)
        ringtone?.getTitle(context) ?: "Unknown Sound"
    } catch (e: Exception) {
        "Default Alarm Sound"
    }
}