package id.sch.smanegeri1babatlmg.presensi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.Presensi_smaba_mobileTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Presensi_smaba_mobileTheme {
                AppNavigation()
            }
        }
    }
}
