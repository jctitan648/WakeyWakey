package com.example.wakeywakey

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wakeywakey.service.TrackingForegroundService
import com.example.wakeywakey.ui.FavoritesScreen
import com.example.wakeywakey.ui.HomeScreen
import com.example.wakeywakey.ui.LocationCoordinates
import com.example.wakeywakey.ui.MapScreen
import com.example.wakeywakey.ui.ProfileScreen
import com.example.wakeywakey.ui.TrackingViewModel
import com.example.wakeywakey.ui.theme.WakeyWakeyTheme
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize OsmDroid Configuration synchronously BEFORE any MapView is created
        val sharedPrefs = getSharedPreferences("osmdroid", MODE_PRIVATE)
        Configuration.getInstance().load(this, sharedPrefs)
        Configuration.getInstance().userAgentValue = "$packageName/1.0 (Android; WakeyWakey)"

        enableEdgeToEdge()
        setContent {
            WakeyWakeyTheme {
                WakeyWakeyApp()
            }
        }
    }
}

@PreviewScreenSizes
@Composable
fun WakeyWakeyApp(
    trackingViewModel: TrackingViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val initialDestination = remember(activity?.intent) {
        if (activity?.intent?.getStringExtra("DESTINATION") == "MAP") {
            AppDestinations.MAP
        } else {
            AppDestinations.HOME
        }
    }
    var currentDestination by rememberSaveable { mutableStateOf(initialDestination) }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach {
                item(
                    icon = {
                        Icon(
                            painterResource(it.icon),
                            contentDescription = it.label
                        )
                    },
                    label = { Text(it.label) },
                    selected = it == currentDestination,
                    onClick = { currentDestination = it }
                )
            }
        }
    ) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            when (currentDestination) {
                AppDestinations.HOME -> HomeScreen(
                    onNavigateTo = { currentDestination = it },
                    modifier = Modifier.padding(innerPadding)
                )
                AppDestinations.MAP -> MapScreen(
                    viewModel = trackingViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
                AppDestinations.FAVORITES -> FavoritesScreen(
                    viewModel = trackingViewModel,
                    onSelectAndTrack = { favorite ->
                        val targetCoords = LocationCoordinates(favorite.latitude, favorite.longitude)
                        trackingViewModel.startTracking(context, targetCoords)
                        TrackingForegroundService.startService(
                            context,
                            favorite.latitude,
                            favorite.longitude
                        )
                        currentDestination = AppDestinations.MAP
                    },
                    modifier = Modifier.padding(innerPadding)
                )
                AppDestinations.PROFILE -> ProfileScreen(
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: Int,
) {
    HOME("Home", R.drawable.ic_home),
    MAP("Map", R.drawable.ic_map),
    FAVORITES("Favorites", R.drawable.ic_favorite),
    PROFILE("Profile", R.drawable.ic_account_box),
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    WakeyWakeyTheme {
        Greeting("Android")
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun WakeyWakeyAppPreview() {
    WakeyWakeyTheme {
        WakeyWakeyApp()
    }
}