import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

fun main() {
    val baseUrl = "https://presensi.smanegeri1babatlmg.sch.id/api/v1"
    val pathSegments = baseUrl.toHttpUrl().pathSegments
    println(pathSegments)
    println("".equals(pathSegments.get(pathSegments.size - 1)))
}
