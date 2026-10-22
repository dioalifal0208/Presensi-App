package id.sch.smanegeri1babatlmg.presensi.core.security

/**
 * Alasan sesi berakhir yang dikirim server lewat FCM (session_revoked), untuk ditampilkan sekali
 * di layar login. Hanya di memori: bila proses aplikasi sudah mati, login cukup memakai pesan umum.
 */
object SessionNotice {
    @Volatile
    private var pending: String? = null

    fun post(reason: String?) {
        pending = when (reason) {
            "device_changed" -> "Akun Anda telah dipindahkan ke perangkat lain oleh admin. HP ini tidak dapat dipakai lagi untuk akun tersebut."
            "device_reset" -> "Kunci perangkat akun Anda direset admin. Silakan masuk kembali; HP yang dipakai login berikutnya akan terdaftar."
            else -> "Sesi Anda diakhiri oleh admin. Silakan masuk kembali."
        }
    }

    /** Ambil dan hapus pesan (null bila tidak ada). */
    fun consume(): String? = pending.also { pending = null }
}
