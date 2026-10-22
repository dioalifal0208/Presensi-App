package id.sch.smanegeri1babatlmg.presensi.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.appFieldColors
import id.sch.smanegeri1babatlmg.presensi.R
import id.sch.smanegeri1babatlmg.presensi.core.security.SessionNotice
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.*
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    errorMessageFromSplash: String? = null,
    viewModel: AuthViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) {
        viewModel.loginSuccessEvent.collectLatest { onLoginSuccess() }
    }
    // Pesan dari push "sesi dicabut" (pindah/reset perangkat oleh admin) lebih spesifik dari pesan sesi umum.
    val sessionNotice = remember { SessionNotice.consume() ?: errorMessageFromSplash }

    LightStatusBarIcons()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
        ) {
            GradientHeader(extraBottom = 48.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(24.dp))
                    Surface(Modifier.size(84.dp), shape = CircleShape, color = Color.White, shadowElevation = 8.dp) {
                        Image(
                            painter = painterResource(R.drawable.logo_smaba),
                            contentDescription = "Logo SMA Negeri 1 Babat",
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Presensi SMABA", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("SMA Negeri 1 Babat", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                }
            }

            Column(
                Modifier
                    .offset(y = (-48).dp)
                    .padding(horizontal = 16.dp)
            ) {
                AnimatedContent(
                    targetState = viewModel.deviceLock,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    contentKey = { it?.isPending to (it != null) },
                    label = "login_content"
                ) { lock ->
                    if (lock == null) LoginCard(viewModel, sessionNotice)
                    else DeviceLockCard(viewModel, lock)
                }
            }
        }
    }
}

@Composable
private fun LoginCard(viewModel: AuthViewModel, sessionNotice: String?) {
    var showPassword by remember { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Text("Masuk", style = MaterialTheme.typography.titleLarge)
        Text(
            "Gunakan akun yang diberikan sekolah.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        val message = viewModel.errorMessage ?: sessionNotice
        if (message != null) {
            StatusBanner(
                message,
                if (viewModel.errorMessage == null) StatusTone.Warning else StatusTone.Error,
                icon = if (viewModel.errorMessage == null) Icons.Outlined.Info else Icons.Outlined.ErrorOutline
            )
            Spacer(Modifier.height(14.dp))
        }

        SoftTextField(
            value = viewModel.login,
            onValueChange = viewModel::updateLogin,
            placeholder = "Username / NIS / NIP / Email",
            icon = Icons.Outlined.Person,
            enabled = !viewModel.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false, imeAction = ImeAction.Next)
        )
        Spacer(Modifier.height(12.dp))
        SoftTextField(
            value = viewModel.password,
            onValueChange = viewModel::updatePassword,
            placeholder = "Password",
            icon = Icons.Outlined.Lock,
            enabled = !viewModel.isLoading,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { viewModel.onLoginClick() }),
            trailing = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Sembunyikan password" else "Tampilkan password"
                    )
                }
            }
        )
        Spacer(Modifier.height(20.dp))
        AppPrimaryButton(
            text = if (viewModel.isLoading) "Memeriksa…" else "Masuk",
            onClick = viewModel::onLoginClick,
            loading = viewModel.isLoading,
            icon = Icons.AutoMirrored.Outlined.Login
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.PhonelinkLock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Satu akun hanya dapat dipakai di satu HP.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeviceLockCard(viewModel: AuthViewModel, lock: DeviceLockInfo) {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(
                if (lock.isPending) Icons.Outlined.HourglassTop else Icons.Outlined.PhonelinkLock,
                if (lock.isPending) StatusTone.Warning else StatusTone.Info,
                size = 64.dp
            )
            Spacer(Modifier.height(14.dp))
            Text(
                if (lock.isPending) "Menunggu persetujuan admin" else "Akun terdaftar di HP lain",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (lock.isPending) "Pengajuan pindah perangkat Anda sedang ditinjau. Aplikasi akan masuk otomatis begitu disetujui."
                else "Untuk memakai HP ini, ajukan pindah perangkat. Setelah admin menyetujui, HP lama otomatis keluar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(18.dp))
        DeviceRow(Icons.Outlined.Smartphone, "HP terdaftar", lock.registeredDeviceModel ?: "Tidak diketahui")
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
        DeviceRow(Icons.Outlined.PhoneAndroid, "HP ini", viewModel.currentDeviceModel.ifBlank { "Tidak diketahui" })
        Spacer(Modifier.height(16.dp))

        if (lock.isPending) {
            StatusBanner(
                if (viewModel.isCheckingApproval) "Memeriksa status persetujuan…"
                else "Status diperiksa otomatis setiap 30 detik selama layar ini terbuka.",
                StatusTone.Info,
                icon = Icons.Outlined.Sync
            )
            Spacer(Modifier.height(14.dp))
            AppPrimaryButton(
                "Periksa Sekarang",
                onClick = viewModel::checkApprovalNow,
                loading = viewModel.isCheckingApproval
            )
        } else {
            if (lock.isRejected) {
                StatusBanner(
                    lock.rejectionReason?.takeIf(String::isNotBlank)?.let { "Alasan: $it" } ?: "Anda dapat mengajukan kembali.",
                    StatusTone.Error,
                    title = "Pengajuan sebelumnya ditolak",
                    icon = Icons.Outlined.ErrorOutline
                )
                Spacer(Modifier.height(14.dp))
            }
            Text("Alasan pindah perangkat", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.changeReason,
                onValueChange = viewModel::updateChangeReason,
                modifier = Modifier.fillMaxWidth(),
                enabled = !viewModel.isSubmittingChange,
                placeholder = { Text("Mis. HP lama rusak / hilang / ganti HP") },
                minLines = 2,
                maxLines = 4,
                shape = MaterialTheme.shapes.small,
                colors = softFieldColors()
            )
            viewModel.changeError?.let {
                Spacer(Modifier.height(10.dp))
                StatusBanner(it, StatusTone.Error, icon = Icons.Outlined.ErrorOutline)
            }
            Spacer(Modifier.height(16.dp))
            AppPrimaryButton(
                if (viewModel.isSubmittingChange) "Mengirim…" else "Ajukan Pindah Perangkat",
                onClick = viewModel::submitDeviceChange,
                loading = viewModel.isSubmittingChange,
                icon = Icons.AutoMirrored.Outlined.Send
            )
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = viewModel::dismissDeviceLock, modifier = Modifier.fillMaxWidth()) {
            Text("Kembali ke halaman masuk")
        }
    }
}

@Composable
private fun DeviceRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, StatusTone.Neutral, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun softFieldColors() = appFieldColors()

@Composable
private fun SoftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = trailing,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.small,
        colors = softFieldColors()
    )
}
