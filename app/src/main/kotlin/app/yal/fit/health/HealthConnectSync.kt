package app.yal.fit.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Mass
import app.yal.fit.data.WorkoutLog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * One-way sync to Health Connect: finished workouts and body weight, written
 * only when the user turned sync on and granted the two write permissions.
 *
 * Everything fails silently on purpose. Health Connect may not exist on the
 * phone (below Android 14 it is a separate app), the user may revoke access
 * in system settings at any time, and a revoked permission must never break
 * logging a workout. The app reads nothing back.
 *
 * Uses connect-client 1.1.0 (stable), which is why the project builds with
 * compileSdk 36 / AGP 8.9.1: 1.1.0 is the first stable release — there never
 * was a stable 1.0.0, only alphas.
 */
object HealthConnectSync {

    /** The only two permissions this integration ever asks for. */
    val writePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
    )

    fun sdkAvailable(context: Context): Boolean =
        runCatching {
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
        }.getOrDefault(false)

    private fun client(context: Context): HealthConnectClient? =
        if (sdkAvailable(context)) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else {
            null
        }

    suspend fun grantedPermissions(context: Context): Set<String> {
        val client = client(context) ?: return emptySet()
        return runCatching { client.permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())
    }

    private fun offsetAt(instant: Instant): ZoneOffset =
        ZoneId.systemDefault().rules.getOffset(instant)

    private fun noonOf(dateIso: String): Instant =
        runCatching {
            LocalDate.parse(dateIso).atTime(LocalTime.NOON)
                .atZone(ZoneId.systemDefault()).toInstant()
        }.getOrDefault(Instant.now())

    suspend fun writeWeight(context: Context, kg: Float, dateIso: String) {
        val client = client(context) ?: return
        if (!grantedPermissions(context).containsAll(writePermissions)) return
        val time = noonOf(dateIso)
        val record = WeightRecord(
            time = time,
            zoneOffset = offsetAt(time),
            weight = Mass.kilograms(kg.toDouble()),
            metadata = Metadata.manualEntry(),
        )
        runCatching { client.insertRecords(listOf(record)) }
    }

    /** A workout that just finished: its real start is now minus its duration. */
    suspend fun writeWorkout(context: Context, log: WorkoutLog, title: String?) {
        val end = Instant.now()
        val start = end.minusSeconds(log.seconds.coerceAtLeast(60).toLong())
        insertSession(context, start, end, title)
    }

    /** A past workout (backfill after enabling): anchored at noon of its day. */
    suspend fun writePastWorkout(context: Context, log: WorkoutLog, title: String?) {
        val start = noonOf(log.dateIso)
        val end = start.plusSeconds(log.seconds.coerceAtLeast(60).toLong())
        insertSession(context, start, end, title)
    }

    private suspend fun insertSession(
        context: Context,
        start: Instant,
        end: Instant,
        title: String?,
    ) {
        val client = client(context) ?: return
        if (!grantedPermissions(context).containsAll(writePermissions)) return
        val record = ExerciseSessionRecord(
            startTime = start,
            startZoneOffset = offsetAt(start),
            endTime = end,
            endZoneOffset = offsetAt(end),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            title = title,
            metadata = Metadata.manualEntry(),
        )
        runCatching { client.insertRecords(listOf(record)) }
    }
}
