package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.feature.attendance.*
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceSubmitResponse
import org.junit.Assert.*
import org.junit.Test

class ApiErrorParserTest {
    @Test fun allBackendStatusesMapToDistinctOutcomes() {
        val cases = mapOf(
            "face_mismatch" to AttendanceOutcome.FaceMismatch::class,
            "face_locked" to AttendanceOutcome.FaceLocked::class,
            "face_not_registered" to AttendanceOutcome.FaceNotRegistered::class,
            "face_pending" to AttendanceOutcome.FacePending::class,
            "face_rejected" to AttendanceOutcome.FaceRejected::class,
            "face_reenroll_required" to AttendanceOutcome.FaceReenrollRequired::class,
            "face_model_mismatch" to AttendanceOutcome.FaceModelMismatch::class,
            "app_update_required" to AttendanceOutcome.AppUpdateRequired::class,
            "error" to AttendanceOutcome.WindowOrRuleError::class
        )
        cases.forEach { (status, type) ->
            val parsed = ApiErrorParser.parse(403, """{"status":"$status","message":"Pesan server","retry_after_seconds":12}""")
            val outcome = AttendanceOutcomeMapper.fromError(parsed)
            assertEquals(type, outcome::class)
            assertTrue(outcome.message.isNotBlank())
        }
        assertTrue(AttendanceOutcomeMapper.fromResponse(AttendanceSubmitResponse("already", "Sudah")) is AttendanceOutcome.Already)
        assertEquals("Top level", AttendanceOutcomeMapper.fromResponse(AttendanceSubmitResponse("success", "Top level")).message)
    }
    @Test fun malformedBodyAndRetryAfterAreSafe() {
        val bad = ApiErrorParser.parse(429, "<html>unavailable</html>", "7")
        assertEquals(7, bad.retryAfterSeconds)
        assertTrue(AttendanceOutcomeMapper.fromError(bad) is AttendanceOutcome.RateLimited)
        val date = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC).plusSeconds(120)
            .format(java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
        assertTrue(ApiErrorParser.parse(429, null, date).retryAfterSeconds!! in 118..120)
        assertTrue(AttendanceOutcomeMapper.fromError(ApiErrorParser.parse(503, null)) is AttendanceOutcome.Network)
        assertTrue(AttendanceOutcomeMapper.fromError(ApiErrorParser.parse(401, """{"status":"face_pending"}""")) is AttendanceOutcome.Unauthorized)
    }
}
