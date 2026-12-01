package com.example.wakeywakey.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale

import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun FavoritesScreen(
    onSelectAndTrack: (FavoriteLocation) -> Unit,
    viewModel: TrackingViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val sharedPrefs = remember(context) {
        context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
    }
    val isHideCoordinates = remember(sharedPrefs) {
        sharedPrefs.getBoolean("hide_coordinates_enabled", false)
    }

    var favoritesList by remember {
        mutableStateOf(FavoriteLocation.loadFromPrefs(context))
    }

    var isAddingCustomFavorite by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newLatText by remember { mutableStateOf("") }
    var newLngText by remember { mutableStateOf("") }

    fun refreshFavorites() {
        favoritesList = FavoriteLocation.loadFromPrefs(context)
        viewModel.updateFavoritesList(favoritesList)
    }

    LaunchedEffect(Unit) {
        refreshFavorites()
    }

    fun deleteFavorite(item: FavoriteLocation) {
        val updated = favoritesList.filter { it.id != item.id }
        FavoriteLocation.saveToPrefs(context, updated)
        refreshFavorites()
    }

    fun addCustomFavorite() {
        val lat = newLatText.toDoubleOrNull()
        val lng = newLngText.toDoubleOrNull()
        if (newTitle.isNotBlank() && lat != null && lng != null) {
            val newFav = FavoriteLocation(
                title = newTitle.trim(),
                latitude = lat,
                longitude = lng
            )
            val updated = favoritesList + newFav
            FavoriteLocation.saveToPrefs(context, updated)
            refreshFavorites()
            isAddingCustomFavorite = false
            newTitle = ""
            newLatText = ""
            newLngText = ""
        }
    }

    // Add Custom Favorite Dialog
    if (isAddingCustomFavorite) {
        AlertDialog(
            onDismissRequest = { isAddingCustomFavorite = false },
            title = {
                Text("Add Common Destination", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Name (e.g. Home, Work, Gym)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newLatText,
                        onValueChange = { newLatText = it },
                        label = { Text("Latitude (e.g. 37.7749)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newLngText,
                        onValueChange = { newLngText = it },
                        label = { Text("Longitude (e.g. -122.4194)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { addCustomFavorite() }) {
                    Text("Save Destination")
                }
            },
            dismissButton = {
                TextButton(onClick = { isAddingCustomFavorite = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Saved Locations",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Tap 'Track Now' to immediately start arrival alarm tracking!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Saved Favorites (${favoritesList.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Button(
                onClick = { isAddingCustomFavorite = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Location")
            }
        }

        if (favoritesList.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No Saved Favorites Yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Bookmark locations on the Map screen or tap 'Add Location' above to save your daily commute destinations!",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(favoritesList, key = { it.id }) { favorite ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Place,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = favorite.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                IconButton(onClick = { deleteFavorite(favorite) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Favorite",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (currentLocation != null) {
                                val results = FloatArray(1)
                                android.location.Location.distanceBetween(
                                    currentLocation!!.latitude,
                                    currentLocation!!.longitude,
                                    favorite.latitude,
                                    favorite.longitude,
                                    results
                                )
                                val distMeters = results[0]
                                val directKm = distMeters / 1000.0f
                                val distStr = if (distMeters >= 1000f) {
                                    String.format(Locale.getDefault(), "%.1f km", directKm)
                                } else {
                                    "${distMeters.toInt()}m"
                                }

                                // Winding road route distance factor (~1.4x) at 15 km/h urban commute speed
                                val roadKm = directKm * 1.4f
                                val estMins = ((roadKm / 15.0f) * 60.0f).toInt().coerceAtLeast(1)

                                Text(
                                    text = "📍 $distStr away • ⏱️ Est. $estMins min commute",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Text(
                                text = if (isHideCoordinates) "Lat: •••••, Lng: •••••"
                                else "Lat: ${String.format(Locale.getDefault(), "%.5f", favorite.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.5f", favorite.longitude)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = { onSelectAndTrack(favorite) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Directions,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("TRACK NOW", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
fun FavoritesScreenPreview() {
    com.example.wakeywakey.ui.theme.WakeyWakeyTheme {
        FavoritesScreen(
            onSelectAndTrack = {},
            viewModel = androidx.lifecycle.viewmodel.compose.viewModel()
        )
    }
}