package id.sch.smanegeri1babatlmg.presensi.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.*

@Preview(name = "Light", widthDp = 360, heightDp = 900)
@Preview(name = "Dark", widthDp = 360, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large text", widthDp = 320, heightDp = 1200, fontScale = 2f)
@Composable
private fun DesignSystemPreview() {
    Presensi_smaba_mobileTheme {
        Column(
            Modifier.fillMaxSize().background(AppTheme.colors.app)
                .verticalScroll(rememberScrollState()).padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            ScreenTitle("Presensi SMABA", subtitle = "Design system")
            AppCard {
                Text("Presensi hari ini", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(AppSpacing.sm))
                StatusPill("Sudah tercatat", StatusTone.Success, icon = Icons.Outlined.CheckCircle)
                Spacer(Modifier.height(AppSpacing.sm))
                Text("Selasa, 3 November 2026", style = MaterialTheme.typography.bodyMedium)
            }
            AppPrimaryButton("Presensi masuk", onClick = {})
            AppPrimaryButton("Sedang menyimpan presensi Anda", onClick = {}, loading = true)
            AppPrimaryButton("Presensi belum tersedia", onClick = {}, enabled = false)
            AppPrimaryButton("Batalkan pengajuan", onClick = {}, containerColor = AppTheme.status.error)
            AppSecondaryButton("Lihat lokasi presensi", onClick = {})
            OutlinedTextField(
                value = "Nama pengguna", onValueChange = {}, label = { Text("NIP atau username") },
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small, colors = appFieldColors()
            )
            StatusBanner("Lokasi belum tersedia. Aktifkan lokasi untuk melanjutkan.",
                StatusTone.Warning, title = "Periksa lokasi")
            StatusBanner("Presensi berhasil disimpan.", StatusTone.Success)
            AppEmptyState("Belum ada riwayat", "Presensi yang sudah tercatat akan muncul di sini.")
            AppErrorState("Data belum dapat dimuat", "Periksa koneksi internet lalu coba lagi.", onRetry = {})
        }
    }
}