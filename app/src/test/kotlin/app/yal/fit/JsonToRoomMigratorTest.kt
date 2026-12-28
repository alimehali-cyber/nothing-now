package app.yal.fit

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import app.yal.fit.data.ActiveSession
import app.yal.fit.data.AppData
import app.yal.fit.data.Calibration
import app.yal.fit.data.CardioPlan
import app.yal.fit.data.DayPlan
import app.yal.fit.data.Focus
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Lang
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Program
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Split
import app.yal.fit.data.UserProfile
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.data.YalDatabase
import app.yal.fit.data.YalRepository
import app.yal.fit.data.JsonToRoomMigrator
import app.yal.fit.data.META_JSON_MIGRATION_DONE
import app.yal.fit.data.yalJson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class JsonToRoomMigratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: YalDatabase
    private lateinit var repo: YalRepository
    private lateinit var migrator: JsonToRoomMigrator

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), YalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = YalRepository(db)
        migrator = JsonToRoomMigrator(db, repo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleData() = AppData(
        lang = Lang.EN,
        profile = UserProfile(name = "Migrant", age = 40, trainingDays = listOf(0, 2)),
        program = Program(
            createdAt = 42L,
            startDateIso = "2026-01-05",
            weeks = 0,
            trainingDays = listOf(0, 2),
            sessionTimes = mapOf(0 to 1020),
            split = Split.FULL_BODY_2,
            days = listOf(DayPlan(index = 0, key = "a", focus = Focus.FULL_BODY, items = emptyList(), minutes = 45)),
            volume = emptyList(),
            nutrition = NutritionPlan(1500, 2200, 2200, 120, 70, 200, 0),
            cardio = CardioPlan(1, 20, emptyList(), 20),
            outlook = emptyList(),
            deloadWeeks = emptyList(),
            goal = app.yal.fit.data.Goal.HEALTH,
            experience = app.yal.fit.data.Experience.BEGINNER,
        ),
        workouts = listOf(
            WorkoutLog(
                id = "w1",
                dateIso = "2026-01-06",
                dayIndex = 0,
                week = 1,
                seconds = 1800,
                sets = listOf(
                    SetEntry("ex-a", 0, 10, 20f, 2),
                    SetEntry("ex-a", 1, 9, 20f, null),
                ),
                note = "ok",
                skippedExerciseIds = listOf("ex-b"),
                partial = true,
                focus = Focus.FULL_BODY,
            ),
        ),
        skippedSessions = listOf(SessionSkip("2026-01-08", 1)),
        weights = listOf(WeightEntry("2026-01-08", 80f)),
        foodEntries = listOf(FoodEntry("f1", "2026-01-08", "Eggs", 300, 24)),
        calibrations = listOf(Calibration("ex-a", 35f, 8, "2026-01-05")),
        onboarded = true,
        planVersion = 3,
        activeSession = ActiveSession(dayIndex = 1, note = "draft", bankedMs = 120_000L),
    )

    private suspend fun snapshot(): AppData = withTimeout(10_000) { repo.observeSnapshot().first() }

    @Test
    fun migratesV2FileAtomicallyAndArchivesIt() = runBlocking {
        val data = sampleData()
        val text = yalJson.encodeToString(AppData.serializer(), data)
        val file = tempFolder.newFile("yal.json").apply { writeText(text) }

        val outcome = migrator.migrate(file)

        val migrated = outcome as JsonToRoomMigrator.Outcome.Migrated
        assertEquals(2, migrated.fromVersion)
        assertNotNull(migrated.archivedTo)
        assertEquals("yal.json.migrated-v2.json", migrated.archivedTo!!.name)
        assertEquals(text, migrated.archivedTo.readText())
        assertFalse("original must be renamed away after commit", file.exists())

        assertEquals("true", db.metaDao().getValue(META_JSON_MIGRATION_DONE))
        assertEquals(data, snapshot())
    }

    @Test
    fun migratesLegacyV1File() = runBlocking {
        val file = tempFolder.newFile("yal.json").apply { writeText("{}") }

        val outcome = migrator.migrate(file) as JsonToRoomMigrator.Outcome.Migrated

        assertEquals(1, outcome.fromVersion)
        assertEquals("yal.json.migrated-v1.json", outcome.archivedTo?.name)
        assertEquals(AppData(), snapshot())
    }

    @Test
    fun corruptFileIsPreservedAndDatabaseStaysEmpty() = runBlocking {
        val file = tempFolder.newFile("yal.json").apply { writeText("{not json") }

        val outcome = migrator.migrate(file)

        assertEquals(JsonToRoomMigrator.Outcome.UnreadablePreserved, outcome)
        assertTrue(file.exists())
        assertEquals("{not json", file.readText())
        assertNull(db.metaDao().getValue(META_JSON_MIGRATION_DONE))
        assertEquals(AppData(), snapshot())
    }

    @Test
    fun newerVersionFileIsPreservedAndDatabaseStaysEmpty() = runBlocking {
        val file = tempFolder.newFile("yal.json").apply { writeText("{\"schemaVersion\":99}") }

        val outcome = migrator.migrate(file)

        assertEquals(JsonToRoomMigrator.Outcome.NewerVersionPreserved, outcome)
        assertTrue(file.exists())
        assertNull(db.metaDao().getValue(META_JSON_MIGRATION_DONE))
        assertEquals(AppData(), snapshot())
    }

    @Test
    fun missingFileMigratesNothing() = runBlocking {
        val outcome = migrator.migrate(File(tempFolder.root, "yal.json"))

        assertEquals(JsonToRoomMigrator.Outcome.NoSourceFile, outcome)
        assertEquals(AppData(), snapshot())
    }

    @Test
    fun secondRunIsIdempotentAndNeverImportsAgain() = runBlocking {
        val first = sampleData()
        val file = tempFolder.newFile("yal.json")
            .apply { writeText(yalJson.encodeToString(AppData.serializer(), first)) }
        migrator.migrate(file)

        // A later file with different content at the original path (e.g. the
        // rename was interrupted) must not be imported a second time.
        file.writeText(
            yalJson.encodeToString(
                AppData.serializer(),
                sampleData().copy(profile = UserProfile(name = "Impostor")),
            ),
        )
        val outcome = migrator.migrate(file)

        assertEquals(JsonToRoomMigrator.Outcome.AlreadyMigrated, outcome)
        assertTrue("second file must be left untouched", file.exists())
        assertEquals("Migrant", snapshot().profile?.name)
    }

    @Test
    fun failedMigrationRollsBackAndLeavesFileInPlace() = runBlocking {
        val duplicate = sampleData().workouts.single()
        val broken = sampleData().copy(workouts = listOf(duplicate, duplicate))
        val text = yalJson.encodeToString(AppData.serializer(), broken)
        val file = tempFolder.newFile("yal.json").apply { writeText(text) }

        try {
            migrator.migrate(file)
            fail("duplicate workout ids must abort the migration transaction")
        } catch (expected: SQLiteConstraintException) {
            // expected: whole transaction rolled back
        }

        assertTrue(file.exists())
        assertEquals(text, file.readText())
        assertNull(db.metaDao().getValue(META_JSON_MIGRATION_DONE))
        assertEquals(AppData(), snapshot())
    }
}
