package id.sch.smanegeri1babatlmg.presensi

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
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
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.FaceRecognitionScreen
import id.sch.smanegeri1babatlmg.presensi.feature.enrollment.FaceEnrollmentScreen
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.EntryPointAccessors
import id.sch.smanegeri1babatlmg.presensi.feature.sync.SyncEntryPoint
import id.sch.smanegeri1babatlmg.presensi.feature.sync.rememberWebSync
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationGateScreen
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationStatus
import id.sch.smanegeri1babatlmg.presensi.core.location.currentLocationStatus
import id.sch.smanegeri1babatlmg.presensi.core.location.rememberLocationStatus
import id.sch.smanegeri1babatlmg.presensi.core.update.AppUpdateGate
import id.sch.smanegeri1babatlmg.presensi.core.update.AppUpdateScreen

private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun isTabSwitch(from: String?, to: String?): Boolean =
    BottomDestinations.any { it.route == from } && BottomDestinations.any { it.route == to }

/** Layar yang mengatur jarak status bar sendiri (kepala halaman memakai statusBarsPadding). */
private val FullBleedRoutes = setOf("dashboard", "splash", "history", "leave", "profile", "login")

private val BottomDestinations = listOf(
    BottomDestination("dashboard", "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
    BottomDestination("history", "Riwayat", Icons.Outlined.DateRange, Icons.Filled.DateRange),
    BottomDestination("leave", "Izin", Icons.AutoMirrored.Outlined.EventNote, Icons.AutoMirrored.Filled.EventNote),
    BottomDestination("profile", "Profil", Icons.Outlined.Person, Icons.Filled.Person)
)

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    var splashError by remember { mutableStateOf<String?>(null) }

    // Memantau rute (halaman) yang sedang aktif
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Navigasi bawah hanya muncul di halaman utama
    val showBottomBar = currentRoute in listOf("dashboard", "leave", "history", "profile")

    // Setelah splash, aplikasi tertahan di layar penahan selama izin lokasi presisi belum diberikan
    // atau lokasi HP belum aktif. Layar di belakangnya tetap tersimpan sehingga langsung lanjut setelahnya.
    val context = LocalContext.current
    val locationStatusState = rememberLocationStatus()
    val showLocationGate = currentRoute != null && currentRoute != "splash" && locationStatusState.value != LocationStatus.Ready
    // Versi aplikasi ditolak server (426): menahan semua layar, termasuk splash dan penahan lokasi.
    val updateRequirement by AppUpdateGate.requirement.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            // Jarak status bar diatur per layar (kepala halaman memakai statusBarsPadding).
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically(initialOffsetY = { it }),
                    exit = slideOutVertically(targetOffsetY = { it })
                ) {
                    // Panel navigasi mengikuti bahasa kartu: sudut atas membulat dan garis tipis.
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = AppTheme.colors.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.colors.line),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            contentColor = AppTheme.colors.ink,
                            tonalElevation = 0.dp
                        ) {
                            BottomDestinations.forEach { destination ->
                                val selected = currentRoute == destination.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(destination.route) {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) destination.selectedIcon else destination.icon,
                                            contentDescription = null
                                        )
                                    },
                                    label = { Text(destination.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AppTheme.colors.accent,
                                        selectedTextColor = AppTheme.colors.accent,
                                        indicatorColor = AppTheme.colors.accentSoft,
                                        unselectedIconColor = AppTheme.colors.ink2,
                                        unselectedTextColor = AppTheme.colors.ink2
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            // NavHost ditempatkan di dalam Scaffold dan diberi innerPadding agar tidak tertutup BottomBar
            NavHost(
                navController = navController,
                startDestination = "splash",
                modifier = Modifier
                    .padding(innerPadding)
                    .then(if (currentRoute in FullBleedRoutes) Modifier else Modifier.statusBarsPadding())
                    .then(if (showBottomBar) Modifier else Modifier.navigationBarsPadding()),
                // Antar-tab bawah tanpa animasi (terasa instan); layar lain tetap memudar.
                enterTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) EnterTransition.None
                    else fadeIn(animationSpec = tween(300))
                },
                exitTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) ExitTransition.None
                    else fadeOut(animationSpec = tween(300))
                },
                popEnterTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) EnterTransition.None
                    else fadeIn(animationSpec = tween(300))
                },
                popExitTransition = {
                    if (isTabSwitch(initialState.destination.route, targetState.destination.route)) ExitTransition.None
                    else fadeOut(animationSpec = tween(300))
                }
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

                composable("dashboard") {
                    DashboardScreen(
                        onVerifyFace = { navController.navigate("face_recognition") { launchSingleTop = true } },
                        onEnrollFace = { navController.navigate("face_enrollment") { launchSingleTop = true } },
                        onLogoutSuccess = {
                            splashError = null
                            navController.navigate("login") { popUpTo(0) { inclusive = true } }
                        },
                        onSessionExpired = { message ->
                            splashError = message
                            navController.navigate("login") { popUpTo(0) { inclusive = true } }
                        }
                    )
                }

                composable("face_recognition") { entry ->
                    val dashboardEntry = remember(entry) { navController.getBackStackEntry("dashboard") }
                    val dashboard: DashboardViewModel = hiltViewModel(dashboardEntry)
                    androidx.activity.compose.BackHandler { navController.popBackStack() }
                    FaceRecognitionScreen(
                        onBackClick = { navController.popBackStack() },
                        onFaceDetected = { vector, photoJpeg ->
                            dashboard.submitAttendance(vector, photoJpeg)
                            navController.popBackStack()
                        }
                    )
                }
                composable("face_enrollment") {
                    FaceEnrollmentScreen(
                        onBack = { navController.popBackStack() },
                        onSessionExpired = { message ->
                            splashError = message
                            navController.navigate("login") { popUpTo(0) { inclusive = true } }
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

                // Profil pegawai
                composable("profile") {
                    val viewModel: ProfileViewModel = hiltViewModel()
                    val lifecycleOwner = LocalLifecycleOwner.current
                    val context = LocalContext.current
                    val sync = remember(context) { EntryPointAccessors.fromApplication(context.applicationContext, SyncEntryPoint::class.java) }
                    val attendanceState by sync.attendanceStateRepository.state.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { sync.syncCoordinator.onAppForeground() }
                    LaunchedEffect(sync, viewModel) {
                        var last = sync.syncCoordinator.latestSequence
                        sync.syncCoordinator.events.collect { event ->
                            if (event != null && event.sequence > last) {
                                last = event.sequence
                                if (event.concerns("photo", "face")) viewModel.loadProfile(forceRefresh = true)
                            }
                        }
                    }

                    DisposableEffect(lifecycleOwner, viewModel) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadProfile(forceRefresh = true)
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

                    // Tarik ke bawah: muat ulang profil dan minta halaman admin web ikut memuat ulang.
                    val webSync = rememberWebSync()
                    var pullRefreshing by remember { mutableStateOf(false) }
                    LaunchedEffect(viewModel.isLoading) { if (!viewModel.isLoading) pullRefreshing = false }

                    val profileUser = viewModel.user
                    val nama = profileUser?.name?.takeIf { it.isNotBlank() }
                        ?: profileUser?.participant?.nama?.takeIf { it.isNotBlank() }
                        ?: profileUser?.username
                        ?: "Pengguna"
                    ProfileScreen(
                        canEnrollFace = attendanceState?.face?.needsEnrollment == true,
                        onEnrollFace = { navController.navigate("face_enrollment") { launchSingleTop = true } },
                        name = nama,
                        photoUrl = viewModel.photoState?.activePhotoUrl,
                        username = profileUser?.username,
                        participantId = profileUser?.participant?.nis_nip,
                        faceStatus = attendanceState?.face?.status ?: viewModel.photoState?.faceStatus
                            ?: profileUser?.participant?.face_status,
                        hasPendingPhotoRequest = viewModel.photoState?.hasPendingRequest == true,
                        photoRequestStatus = viewModel.photoState?.requestStatus,
                        isLoading = viewModel.isLoading,
                        isSubmittingPhoto = viewModel.isSubmittingPhoto,
                        isLoggingOut = viewModel.isLoggingOut,
                        imageLoader = viewModel.imageLoader,
                        isFeedbackSuccess = viewModel.messageIsSuccess,
                        errorMessage = viewModel.message,
                        onPhotoSelected = viewModel::submitPhotoChange,
                        onLogout = viewModel::logout,
                        isRefreshing = pullRefreshing,
                        isProfilePending = profileUser == null,
                        onRefresh = {
                            pullRefreshing = true
                            webSync()
                            viewModel.loadProfile(forceRefresh = true)
                        }
                    )
                }
            }
        }

        if (showLocationGate) {
            LocationGateScreen(
                status = locationStatusState.value,
                onStatusChanged = { locationStatusState.value = context.currentLocationStatus() }
            )
        }
        updateRequirement?.let { AppUpdateScreen(it) }
    }
}
