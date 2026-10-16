package id.sch.smanegeri1babatlmg.presensi

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.FaceRecognitionScreen
import id.sch.smanegeri1babatlmg.presensi.feature.auth.LoginScreen
import id.sch.smanegeri1babatlmg.presensi.feature.auth.SplashScreen
import id.sch.smanegeri1babatlmg.presensi.feature.auth.SplashEvent
import id.sch.smanegeri1babatlmg.presensi.feature.auth.SplashViewModel
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.DashboardScreen
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.DashboardViewModel
import id.sch.smanegeri1babatlmg.presensi.feature.history.HistoryScreen
import id.sch.smanegeri1babatlmg.presensi.feature.leave.LeaveScreen
import id.sch.smanegeri1babatlmg.presensi.feature.profile.ProfileScreen
import id.sch.smanegeri1babatlmg.presensi.feature.profile.ProfileViewModel
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    var splashError: String? = null
    var pendingFaceDescriptor by remember { mutableStateOf<FloatArray?>(null) }

    // Memantau rute (halaman) yang sedang aktif
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Navigasi bawah hanya muncul di halaman utama
    val showBottomBar = currentRoute in listOf("dashboard", "leave", "history", "profile")

    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        icon = { Icon(Icons.Outlined.Home, contentDescription = "Beranda") },
                        label = {
                            Text(
                                "Beranda",
                                fontWeight = if (currentRoute == "dashboard") {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                        },
                        selected = currentRoute == "dashboard",
                        onClick = {
                            navController.navigate("dashboard") {
                                popUpTo("dashboard") {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Outlined.DateRange, contentDescription = "Riwayat") },
                        label = {
                            Text(
                                "Riwayat",
                                fontWeight = if (currentRoute == "history") {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                        },
                        selected = currentRoute == "history",
                        onClick = {
                            navController.navigate("history") {
                                popUpTo("dashboard") {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.AutoMirrored.Outlined.EventNote, contentDescription = "Izin") },
                        label = {
                            Text(
                                "Izin",
                                fontWeight = if (currentRoute == "leave") {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                        },
                        selected = currentRoute == "leave",
                        onClick = {
                            navController.navigate("leave") {
                                popUpTo("dashboard") {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Outlined.Person, contentDescription = "Profil") },
                        label = {
                            Text(
                                "Profil",
                                fontWeight = if (currentRoute == "profile") {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                        },
                        selected = currentRoute == "profile",
                        onClick = {
                            navController.navigate("profile") {
                                popUpTo("dashboard") {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        // NavHost ditempatkan di dalam Scaffold dan diberi innerPadding agar tidak tertutup BottomBar
        NavHost(
            navController = navController,
            startDestination = "splash",
            modifier = Modifier.padding(innerPadding),
            // 🌟 TAMBAHKAN 4 BARIS INI UNTUK TRANSISI MULUS:
            enterTransition = { androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(300)) },
            exitTransition = { androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(300)) },
            popEnterTransition = { androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(300)) },
            popExitTransition = { androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(300)) }
        ) {
            composable("splash") {
                val viewModel: SplashViewModel = hiltViewModel()
                LaunchedEffect(Unit) {
                    viewModel.splashEvent.collectLatest { event ->
                        when (event) {
                            is SplashEvent.NavigateToLogin -> navController.navigate("login") { popUpTo("splash") { inclusive = true } }
                            is SplashEvent.NavigateToLoginWithMessage -> {
                                splashError = event.message
                                navController.navigate("login") { popUpTo("splash") { inclusive = true } }
                            }
                            is SplashEvent.NavigateToDashboard -> navController.navigate("dashboard") { popUpTo("splash") { inclusive = true } }
                        }
                    }
                }
                SplashScreen()
            }

            composable("login") {
                LoginScreen(
                    errorMessageFromSplash = splashError,
                    onLoginSuccess = { navController.navigate("dashboard") { popUpTo("login") { inclusive = true } } }
                )
            }

            composable("dashboard") { backStackEntry ->
                DashboardScreen(
                    onLogoutSuccess = {
                        splashError = null
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    },
                    onSessionExpired = { message ->
                        splashError = message
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    },
                    onNavigateToScanner = { isPulang -> navController.navigate("face_recognition") },
                    faceDescriptor = pendingFaceDescriptor,
                    clearFaceDescriptor = { pendingFaceDescriptor = null }
                )
            }

            composable("face_recognition") {
                FaceRecognitionScreen(
                    onBackClick = { navController.popBackStack() },
                    onFaceDetected = { descriptor ->
                        pendingFaceDescriptor = descriptor
                        navController.popBackStack()
                    }
                )
            }

            composable("history") {
                HistoryScreen(
                    onSessionExpired = { message ->
                        splashError = message
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                )
            }

            composable("leave") {
                LeaveScreen(
                    onSessionExpired = { message ->
                        splashError = message
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                )
            }

            // 🌟 HALAMAN BARU: PROFIL PEGAWAI
            composable("profile") {
                val viewModel: ProfileViewModel = hiltViewModel()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) viewModel.loadProfile()
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(Unit) {
                    viewModel.logoutEvent.collectLatest {
                        splashError = null
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.sessionExpiredEvent.collectLatest { message ->
                        splashError = message
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                }

                val profileUser = viewModel.user
                val nama = profileUser?.name?.takeIf { it.isNotBlank() }
                    ?: profileUser?.participant?.nama?.takeIf { it.isNotBlank() }
                    ?: profileUser?.username
                    ?: "Pengguna"
                ProfileScreen(
                    name = nama,
                    photoUrl = viewModel.photoState?.activePhotoUrl,
                    username = profileUser?.username,
                    email = profileUser?.email,
                    participantId = profileUser?.participant?.nis_nip,
                    faceStatus = viewModel.photoState?.faceStatus
                        ?: profileUser?.participant?.face_status,
                    hasPendingPhotoRequest = viewModel.photoState?.hasPendingRequest == true,
                    isLoading = viewModel.isLoading,
                    isSubmittingPhoto = viewModel.isSubmittingPhoto,
                    isLoggingOut = viewModel.isLoggingOut,
                    imageLoader = viewModel.imageLoader,
                    isFeedbackSuccess = viewModel.messageIsSuccess,
                    errorMessage = viewModel.message,
                    onPhotoSelected = viewModel::submitPhotoChange,
                    onLogout = viewModel::logout
                )
            }
        }
    }
}
