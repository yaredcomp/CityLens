package com.example.presentation.navigation

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.domain.model.ThemeMode
import com.example.presentation.components.CitySearchBottomSheet
import com.example.presentation.components.CityTopAtlasBar
import com.example.presentation.components.PreferencesBottomSheet
import com.example.presentation.explore.ExploreScreen
import com.example.presentation.explore.ExploreViewModel
import com.example.presentation.landmarks.LandmarksScreen
import com.example.presentation.landmarks.LandmarksViewModel
import com.example.presentation.language.LanguageScreen
import com.example.presentation.language.LanguageViewModel
import com.example.presentation.weather.WeatherScreen
import com.example.presentation.weather.WeatherViewModel
import com.example.ui.theme.CityLensTheme
import kotlinx.serialization.Serializable

@Serializable data object WeatherRoute
@Serializable data object ExploreRoute
@Serializable data object LandmarksRoute
@Serializable data object LanguageRoute

private data class TopLevelDestination<T : Any>(
    val route: T,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = WeatherRoute,
        labelRes = R.string.nav_weather,
        selectedIcon = Icons.Filled.WbSunny,
        unselectedIcon = Icons.Outlined.WbSunny,
        testTag = "nav_tab_weather"
    ),
    TopLevelDestination(
        route = ExploreRoute,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_tab_explore"
    ),
    TopLevelDestination(
        route = LandmarksRoute,
        labelRes = R.string.nav_landmarks,
        selectedIcon = Icons.Filled.LocationCity,
        unselectedIcon = Icons.Outlined.LocationCity,
        testTag = "nav_tab_landmarks"
    ),
    TopLevelDestination(
        route = LanguageRoute,
        labelRes = R.string.nav_language,
        selectedIcon = Icons.Filled.Translate,
        unselectedIcon = Icons.Outlined.Translate,
        testTag = "nav_tab_language"
    )
)

/**
 * Root CityLens Compose shell coordinating theme preferences, adaptive navigation
 * (bottom NavigationBar vs tablet/foldable NavigationRail), and type-safe tabs.
 */
@Composable
fun CityLensApp(
    weatherViewModel: WeatherViewModel = hiltViewModel(),
    exploreViewModel: ExploreViewModel = hiltViewModel(),
    landmarksViewModel: LandmarksViewModel = hiltViewModel(),
    languageViewModel: LanguageViewModel = hiltViewModel()
) {
    val weatherState by weatherViewModel.uiState.collectAsStateWithLifecycle()
    val exploreState by exploreViewModel.uiState.collectAsStateWithLifecycle()
    val landmarksState by landmarksViewModel.uiState.collectAsStateWithLifecycle()
    val languageState by languageViewModel.uiState.collectAsStateWithLifecycle()

    val darkTheme = when (weatherState.preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CityLensTheme(
        darkTheme = darkTheme,
        dynamicColor = weatherState.preferences.dynamicColorEnabled
    ) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        var showPreferencesSheet by rememberSaveable { mutableStateOf(false) }
        var hasPromptedLocation by rememberSaveable { mutableStateOf(false) }

        val locationLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            weatherViewModel.onLocationPermissionResult(granted)
        }

        LaunchedEffect(weatherState.hasLocationPermission) {
            if (!weatherState.hasLocationPermission && !hasPromptedLocation) {
                hasPromptedLocation = true
                locationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    )
                )
            }
        }

        fun navigateToTab(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        CityTopAtlasBar(
                            activeCity = weatherState.activeCity,
                            onOpenSearch = { weatherViewModel.setSearchSheetOpen(true) },
                            onReturnToLocation = {
                                if (weatherState.hasLocationPermission) {
                                    weatherViewModel.returnToMyLocation()
                                } else {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                }
                            },
                            onOpenSettings = { showPreferencesSheet = true }
                        )

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = WeatherRoute
                            ) {
                                composable<WeatherRoute> {
                                    WeatherScreen(
                                        uiState = weatherState,
                                        onRequestLocationPermission = {
                                            locationLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                                    Manifest.permission.ACCESS_FINE_LOCATION
                                                )
                                            )
                                        },
                                        onDismissLocationRationale = weatherViewModel::dismissLocationRationale,
                                        onRefresh = weatherViewModel::refreshWeather
                                    )
                                }

                                composable<ExploreRoute> {
                                    ExploreScreen(
                                        uiState = exploreState,
                                        onRefreshGuide = exploreViewModel::refreshGuide,
                                        onGalleryModeChange = exploreViewModel::setGalleryViewMode,
                                        onOpenPhoto = exploreViewModel::openFullScreenPhoto,
                                        onCloseFullScreenPhoto = exploreViewModel::closeFullScreenPhoto
                                    )
                                }

                                composable<LandmarksRoute> {
                                    LandmarksScreen(
                                        uiState = landmarksState,
                                        onSelectCategory = landmarksViewModel::selectCategory,
                                        onDisplayModeChange = landmarksViewModel::setDisplayMode,
                                        onSelectLandmark = landmarksViewModel::selectLandmark,
                                        onToggleSaveLandmark = landmarksViewModel::toggleSaveLandmark,
                                        onSelectNearbyType = landmarksViewModel::selectNearbyType,
                                        onCalculateRoute = landmarksViewModel::calculateRoute,
                                        onRefreshLandmarks = landmarksViewModel::refreshLandmarks
                                    )
                                }

                                composable<LanguageRoute> {
                                    LanguageScreen(
                                        uiState = languageState,
                                        onSelectSubTab = languageViewModel::selectSubTab,
                                        onSelectCategory = languageViewModel::selectCategory,
                                        onToggleSavePhrase = languageViewModel::toggleSavePhrase,
                                        onSpeak = languageViewModel::speakPhrase,
                                        onRefreshPhrases = languageViewModel::refreshPhrases,
                                        onInputTextChanged = languageViewModel::onInputTextChanged,
                                        onSwapDirection = languageViewModel::swapTranslationDirection,
                                        onTranslate = languageViewModel::translateCurrentInput,
                                        onStartSpeech = languageViewModel::startSpeechCapture,
                                        onStopSpeech = languageViewModel::stopSpeechCapture
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (weatherState.isSearchSheetOpen) {
                CitySearchBottomSheet(
                    query = weatherState.searchQuery,
                    results = weatherState.searchResults,
                    recentCities = weatherState.recentCities,
                    isSearching = weatherState.isSearching,
                    onQueryChange = weatherViewModel::onSearchQueryChanged,
                    onSelectCity = weatherViewModel::selectCity,
                    onReturnToLocation = {
                        if (weatherState.hasLocationPermission) {
                            weatherViewModel.returnToMyLocation()
                        } else {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                )
                            )
                        }
                    },
                    onDismiss = { weatherViewModel.setSearchSheetOpen(false) }
                )
            }

            if (showPreferencesSheet) {
                PreferencesBottomSheet(
                    preferences = weatherState.preferences,
                    onUnitSelected = weatherViewModel::setTemperatureUnit,
                    onThemeSelected = weatherViewModel::setThemeMode,
                    onDynamicColorToggled = weatherViewModel::setDynamicColorEnabled,
                    onDismiss = { showPreferencesSheet = false }
                )
            }
        }
    }
}
