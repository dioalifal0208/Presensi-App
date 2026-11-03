package id.sch.smanegeri1babatlmg.presensi.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import id.sch.smanegeri1babatlmg.presensi.R
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppSizes
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppSpacing
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme

/** Place inside the screen's scroll container; supports long messages and large fonts. */
@Composable
fun AppEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Inbox,
    tone: StatusTone = StatusTone.Neutral,
    action: (@Composable () -> Unit)? = null
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = AppSizes.contentMaxWidth).fillMaxWidth().padding(AppSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            IconTile(icon, tone, size = AppSizes.touchTarget)
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                color = AppTheme.colors.ink, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.ink2, textAlign = TextAlign.Center)
            action?.invoke()
        }
    }
}

@Composable
fun AppErrorState(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppEmptyState(title, message, modifier, Icons.Outlined.CloudOff, StatusTone.Error) {
        AppSecondaryButton(stringResource(R.string.ui_retry), onClick = onRetry)
    }
}