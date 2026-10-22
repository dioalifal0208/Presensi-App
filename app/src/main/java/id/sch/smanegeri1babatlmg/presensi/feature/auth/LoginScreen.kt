package id.sch.smanegeri1babatlmg.presensi.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.appFieldColors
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
    // Pesan dari push "sesi dicabut" (reset kunci perangkat oleh admin) lebih spesifik dari pesan sesi umum.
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
                    SchoolLogo(size = 88.dp)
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
                LoginCard(viewModel, sessionNotice)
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
