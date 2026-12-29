package app.yal.fit.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import app.yal.fit.data.WorkoutLog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Sync to Health Connect: finished workouts and body weight are written,
 * and — only when the user also granted the two read permissions — sleep
 * sessions and exercise sessions from *other* apps are read back to fill
 * the readiness check-in and the cardio log (Phase 5). YAL's own written
 * sessions are excluded from reads by package name so nothing counts twice.
 * Nothing is ever sent anywhere else; Health Connect is on-device.
 *
 * Everything fails silently on purpose. Health Connect may not exist on the
 * phone (below Android 14 it is a separate app), the user may revoke access
 * in system settings at any time, and a revoked permission must never break
 * logging a workout.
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

    /** Optional reads (Phase 5): last night's sleep and other apps' exercise. */
    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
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
            // Deterministic id + fresh version: re-weighing the same day
            // upserts the one record instead of stacking duplicates.
            metadata = Metadata.manualEntry(
                clientRecordId = "yal-weight-$dateIso",
                clientRecordVersion = System.currentTimeMillis(),
                device = null,
            ),
        )
        runCatching { client.insertRecords(listOf(record)) }
    }

    /** A workout that just finished: its real start is now minus its duration. */
    suspend fun writeWorkout(context: Context, log: WorkoutLog, title: String?) {
        val end = Instant.now()
        val start = end.minusSeconds(log.seconds.coerceAtLeast(60).toLong())
        insertSession(context, start, end, title, clientRecordId = "yal-workout-${log.id}")
    }

    /** A past workout (backfill after enabling): anchored at noon of its day. */
    suspend fun writePastWorkout(context: Context, log: WorkoutLog, title: String?) {
        val start = noonOf(log.dateIso)
        val end = start.plusSeconds(log.seconds.coerceAtLeast(60).toLong())
        insertSession(context, start, end, title, clientRecordId = "yal-workout-${log.id}")
    }

    private suspend fun insertSession(
        context: Context,
        start: Instant,
        end: Instant,
        title: String?,
        clientRecordId: String,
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
            // Same log id upserts one session instead of duplicating on
            // every re-enable/backfill (see writeWeight).
            metadata = Metadata.manualEntry(
                clientRecordId = clientRecordId,
                clientRecordVersion = System.currentTimeMillis(),
                device = null,
            ),
        )
        runCatching { client.insertRecords(listOf(record)) }
    }

    /**
     * Minutes asleep in the night ending today (the window runs from noon
     * yesterday to noon today, covering any normal bedtime). Sums whole
     * sleep sessions found there; null when Health Connect is unavailable,
     * the read permission was not granted, or nothing was recorded — the
     * check-in form simply keeps whatever the person typed.
     */
    suspend fun readLastNightSleepMinutes(context: Context, today: LocalDate = LocalDate.now()): Int? {
        val client = client(context) ?: return null
        if (!grantedPermissions(context).containsAll(readPermissions)) return null
        val zone = ZoneId.systemDefault()
        val from = today.minusDays(1).atTime(LocalTime.NOON).atZone(zone).toInstant()
        val to = today.atTime(LocalTime.NOON).atZone(zone).toInstant()
        val records = runCatching {
            client.readRecords(
                ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, to)),
            ).records
        }.getOrNull() ?: return null
        val totalMinutes = records.sumOf { record ->
            java.time.Duration.between(record.startTime, record.endTime).toMinutes()
        }
        val capped = totalMinutes.coerceIn(0, 16 * 60)
        return capped.takeIf { it > 0 }?.toInt()
    }

    /**
     * Exercise minutes per day from *other* apps over [from]..[to]. YAL's
     * own written sessions are excluded by package name. Empty map when
     * unavailable, not granted, or nothing was recorded.
     */
    suspend fun readExerciseMinutesByDay(
        context: Context,
        from: LocalDate,
        to: LocalDate,
    ): Map<String, Int> {
        val client = client(context) ?: return emptyMap()
        if (!grantedPermissions(context).containsAll(readPermissions)) return emptyMap()
        val zone = ZoneId.systemDefault()
        val start = from.atStartOfDay(zone).toInstant()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant()
        val records = runCatching {
            client.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(start, end)),
            ).records
        }.getOrNull() ?: return emptyMap()
        val byDay = mutableMapOf<String, Long>()
        for (record in records) {
            if (record.metadata.dataOrigin.packageName == context.packageName) continue
            val date = record.startTime.atZone(zone).toLocalDate()
            if (date.isBefore(from) || date.isAfter(to)) continue
            val minutes = java.time.Duration.between(record.startTime, record.endTime).toMinutes()
            if (minutes > 0) {
                val key = date.toString()
                byDay[key] = (byDay[key] ?: 0L) + minutes
            }
        }
        return byDay.mapValues { (_, minutes) -> minutes.toInt() }
    }
}
