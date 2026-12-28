package app.yal.fit

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import app.yal.fit.data.ActiveSession
import app.yal.fit.data.AppData
import app.yal.fit.data.ThemeMode
import app.yal.fit.data.BodyType
import app.yal.fit.data.Calibration
import app.yal.fit.data.CardioEntry
import app.yal.fit.data.CardioPlan
import app.yal.fit.data.DayPlan
import app.yal.fit.data.EquipmentAccess
import app.yal.fit.data.Experience
import app.yal.fit.data.Focus
import app.yal.fit.data.FoodEntry
import app.yal.fit.data.Goal
import app.yal.fit.data.ItemRole
import app.yal.fit.data.Lang
import app.yal.fit.data.Limitation
import app.yal.fit.data.MetaEntity
import app.yal.fit.data.NutritionPlan
import app.yal.fit.data.Outlook
import app.yal.fit.data.Program
import app.yal.fit.data.ProgramItem
import app.yal.fit.data.ReadinessEntry
import app.yal.fit.data.Screening
import app.yal.fit.data.ScreeningAnswer
import app.yal.fit.data.SessionSkip
import app.yal.fit.data.SetEntry
import app.yal.fit.data.Sex
import app.yal.fit.data.Split
import app.yal.fit.data.UserProfile
import app.yal.fit.data.VolumeRow
import app.yal.fit.data.WeightEntry
import app.yal.fit.data.WorkoutLog
import app.yal.fit.data.YalDatabase
import app.yal.fit.data.YalRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Room persistence verification on the JVM via Robolectric (SDK 35 there is
 * the newest level Robolectric 4.14 runs on JDK 17; the app itself still
 * compiles against SDK 36). This exercises real SQLite through Room — it is
 * not a device/emulator run.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomPersistenceTest {

    private lateinit var db: YalDatabase
    private lateinit var repo: YalRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), YalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = YalRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // Fixtures ------------------------------------------------------------

    private fun sampleProfile() = UserProfile(
        name = "Test Person",
        age = 33,
        sex = Sex.FEMALE,
        heightCm = 168,
        weightKg = 62.5f,
        bodyType = BodyType.ATHLETIC,
        experience = Experience.INTERMEDIATE,
        goal = Goal.STRENGTH,
        daysPerWeek = 2,
        trainingDays = listOf(1, 3),
        trainingTimeByDay = mapOf(1 to 480, 3 to 1080),
        minutesPerSession = 60,
        equipment = EquipmentAccess.HOME,
        limitations = listOf(Limitation.KNEE, Limitation.WRIST),
        createdAt = 123_456L,
        screening = Screening(
            answers = mapOf("q1" to ScreeningAnswer.NO, "q2" to ScreeningAnswer.YES),
            completedAtIso = "2026-01-01T00:00:00Z",
        ),
    )

    private fun sampleProgram() = Program(
        createdAt = 777L,
        startDateIso = "2026-01-05",
        weeks = 4,
        trainingDays = listOf(1, 3),
        sessionTimes = mapOf(1 to 480),
        split = Split.UPPER_LOWER,
        days = listOf(
            DayPlan(
                index = 0,
                key = "upper-a",
                focus = Focus.UPPER,
                items = listOf(
                    ProgramItem(
                        exerciseId = "ex-a",
                        role = ItemRole.MAIN,
                        sets = 3,
                        repLow = 6,
                        repHigh = 10,
                        restSec = 120,
                        rir = 2,
                        minutes = 0,
                    ),
                ),
                minutes = 60,
            ),
        ),
        volume = listOf(VolumeRow(muscle = "Chest", sets = 12f, minRecommended = 10f, maxUseful = 20f)),
        nutrition = NutritionPlan(bmr = 1400, tdee = 2100, calories = 2300, proteinG = 130, fatG = 60, carbsG = 250, deficit = 0),
        cardio = CardioPlan(sessionsPerWeek = 1, minutesPerSession = 20, examples = listOf("ex-cardio"), weeklyMinutes = 20),
        outlook = listOf(Outlook(metric = app.yal.fit.data.Metric.STRENGTH_UP, low = 2.5f, high = 7.5f, percent = true)),
        deloadWeeks = listOf(4),
        goal = Goal.STRENGTH,
        experience = Experience.INTERMEDIATE,
    )

    private fun sampleWorkout(id: String = "w1") = WorkoutLog(
        id = id,
        dateIso = "2026-01-06",
        dayIndex = 0,
        week = 1,
        seconds = 3600,
        sets = listOf(
            SetEntry(exerciseId = "ex-b", setIndex = 0, reps = 10, weightKg = 20f, rir = 3),
            SetEntry(exerciseId = "ex-a", setIndex = 0, reps = 8, weightKg = 40f, rir = 2),
            SetEntry(exerciseId = "ex-b", setIndex = 1, reps = 9, weightKg = 22.5f, rir = null),
        ),
        note = "felt strong",
        skippedExerciseIds = listOf("ex-c"),
        partial = true,
        focus = Focus.FULL_BODY,
    )

    private fun sampleDraft() = ActiveSession(
        dayIndex = 1,
        entries = listOf(SetEntry(exerciseId = "ex-a", setIndex = 0, reps = 5, weightKg = 30f, rir = 1)),
        skippedExerciseIds = listOf("ex-x"),
        swapOverrides = mapOf(0 to "ex substitute"),
        itemIndex = 2,
        note = "draft note",
        startedAtEpochMs = 1_000L,
        bankedMs = 600_000L,
        segmentStartEpochMs = 2_000L,
        updatedAtEpochMs = 3_000L,
    )

    // Creation / empty state -----------------------------------------------

    @Test
    fun databaseCreationCreatesAllTenTables() {
        val names = mutableSetOf<String>()
        db.openHelper.readableDatabase
            .query("SELECT name FROM sqlite_master WHERE type = 'table'")
            .use { cursor ->
                while (cursor.moveToNext()) names += cursor.getString(0)
            }
        // Contains (not exact equality): Android's SQLiteOpenHelper also
        // creates its internal android_metadata table.
        assertTrue(
            names.containsAll(
                setOf(
                    "meta", "profile", "program", "workout", "set_entry", "skipped_session",
                    "weight_entry", "food_entry", "calibration", "active_session", "room_master_table",
                ),
            ),
        )
    }

    @Test
    fun emptyDatabaseSnapshotEqualsDefaults() = runBlocking {
        val snapshot = withTimeout(10_000) { repo.observeSnapshot().first() }
        assertEquals(AppData(), snapshot)
    }

    // CRUD per entity --------------------------------------------------------

    @Test
    fun metaCrud() = runBlocking {
        val dao = db.metaDao()
        dao.upsert(MetaEntity("lang", "EN"))
        assertEquals("EN", dao.getValue("lang"))
        dao.upsert(MetaEntity("lang", "FA")) // replace by primary key
        assertEquals("FA", dao.getValue("lang"))
        assertEquals(1, dao.observeAll().first().size)
        dao.delete("lang")
        assertNull(dao.getValue("lang"))
    }

    @Test
    fun profileCrud() = runBlocking {
        val dao = db.profileDao()
        assertNull(dao.get())
        repo.saveProfile(sampleProfile())
        val saved = dao.get()
        assertNotNull(saved)
        assertEquals("Test Person", saved!!.name)
        assertEquals(Sex.FEMALE, saved.sex)
        assertEquals(listOf(1, 3), saved.trainingDays)
        assertEquals(mapOf(1 to 480, 3 to 1080), saved.trainingTimeByDay)
        assertEquals(listOf(Limitation.KNEE, Limitation.WRIST), saved.limitations)
        assertEquals("2026-01-01T00:00:00Z", saved.screening?.completedAtIso)

        repo.saveProfile(sampleProfile().copy(name = "Renamed", screening = null))
        val replaced = dao.get()!!
        assertEquals("Renamed", replaced.name)
        assertNull(replaced.screening)
        assertEquals(replaced, dao.observe().first())

        repo.clearProfile()
        assertNull(dao.get())
    }

    @Test
    fun exercisePreferencesSurviveSaveAndSnapshot() = runBlocking {
        val profile = sampleProfile().copy(
            excludedExerciseIds = listOf("back-squat"),
            exerciseSubstitutes = mapOf("back-squat" to "goblet-squat"),
        )
        repo.saveProfile(profile)
        val saved = repo.observeSnapshot().first().profile
        assertEquals(listOf("back-squat"), saved?.excludedExerciseIds)
        assertEquals(mapOf("back-squat" to "goblet-squat"), saved?.exerciseSubstitutes)

        // And through a full snapshot replace (the app's normal write path).
        repo.replaceAll(AppData(profile = profile))
        val replaced = repo.observeSnapshot().first().profile
        assertEquals(listOf("back-squat"), replaced?.excludedExerciseIds)
        assertEquals(mapOf("back-squat" to "goblet-squat"), replaced?.exerciseSubstitutes)
    }

    @Test
    fun readinessAndCardioSurviveReplaceAll() = runBlocking {
        val readiness = listOf(
            ReadinessEntry(
                dateIso = "2026-01-25",
                sleepMinutes = 420,
                soreness = 3,
                availableMinutes = 45,
                jointPain = true,
            ),
        )
        val cardio = listOf(CardioEntry(id = "c1", dateIso = "2026-01-25", minutes = 20))
        repo.replaceAll(AppData(readinessEntries = readiness, cardioEntries = cardio))
        val loaded = repo.observeSnapshot().first()
        assertEquals(readiness, loaded.readinessEntries)
        assertEquals(cardio, loaded.cardioEntries)
    }

    @Test
    fun remindersEnabledSurvivesReplaceAll() = runBlocking {
        repo.replaceAll(AppData(remindersEnabled = true))
        assertEquals(true, repo.observeSnapshot().first().remindersEnabled)
        repo.replaceAll(AppData(remindersEnabled = false))
        assertEquals(false, repo.observeSnapshot().first().remindersEnabled)
    }

    @Test
    fun coachInsightsAndFavoritesSurviveReplaceAll() = runBlocking {
        // Phase 7 favorites / Phase 8 smart-coach flag live in meta like the
        // reminders flag; a pilot backup-restore must not silently drop them.
        repo.replaceAll(
            AppData(
                coachInsightsEnabled = true,
                favoriteExerciseIds = listOf("bodyweight-squat", "barbell-squat"),
                themeMode = ThemeMode.PRETTY,
            ),
        )
        val loaded = repo.observeSnapshot().first()
        assertEquals(true, loaded.coachInsightsEnabled)
        assertEquals(listOf("bodyweight-squat", "barbell-squat"), loaded.favoriteExerciseIds)
        assertEquals(ThemeMode.PRETTY, loaded.themeMode)
        repo.replaceAll(AppData())
        val cleared = repo.observeSnapshot().first()
        assertEquals(false, cleared.coachInsightsEnabled)
        assertEquals(emptyList<String>(), cleared.favoriteExerciseIds)
        assertEquals(ThemeMode.DARK, cleared.themeMode)
    }

    @Test
    fun corruptProgramPayloadYieldsNullProgram() = runBlocking {
        // A damaged program payload quarantines to "no program" (AppState
        // rebuilds it on boot) instead of failing the whole snapshot.
        repo.replaceAll(AppData(profile = sampleProfile(), program = sampleProgram()))
        val dao = db.programDao()
        dao.upsert(dao.get()!!.copy(payloadJson = "{not a program"))
        val loaded = repo.observeSnapshot().first()
        assertNull(loaded.program)
        assertTrue(loaded.profile != null)
    }

    @Test
    fun programCrud() = runBlocking {
        val dao = db.programDao()
        assertNull(dao.get())
        val program = sampleProgram()
        repo.saveProgram(program)
        val saved = dao.get()!!
        assertEquals(program.startDateIso, saved.startDateIso)
        assertEquals(program.createdAt, saved.createdAt)
        assertEquals(program, repo.observeSnapshot().first().program)

        repo.saveProgram(program.copy(weeks = 6))
        assertEquals(6, repo.observeSnapshot().first().program?.weeks)

        repo.clearProgram()
        assertNull(dao.get())
        assertNull(repo.observeSnapshot().first().program)
    }

    @Test
    fun workoutSetsCrudOrderingAndCascade() = runBlocking {
        val workout = sampleWorkout()
        repo.logWorkout(workout)

        // ordinal (list position) defines the read-back order, not setIndex.
        val rows = db.workoutDao().setsForWorkout(workout.id)
        assertEquals(listOf(0, 1, 2), rows.map { it.ordinal })
        assertEquals(listOf("ex-b", "ex-a", "ex-b"), rows.map { it.exerciseId })
        assertEquals(listOf(0, 0, 1), rows.map { it.setIndex })

        val snapshot = repo.observeSnapshot().first()
        assertEquals(listOf(workout), snapshot.workouts)

        repo.deleteWorkout(workout.id)
        assertEquals(emptyList<Any>(), db.workoutDao().getAll())
        assertEquals(emptyList<Any>(), db.workoutDao().setsForWorkout(workout.id))
    }

    @Test
    fun foreignKeyIsDeclaredWithCascade() {
        db.openHelper.readableDatabase
            .query("PRAGMA foreign_key_list(`set_entry`)")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                // columns: id, seq, table, from, to, on_update, on_delete, match
                assertEquals("workout", cursor.getString(2))
                assertEquals("workoutId", cursor.getString(3))
                assertEquals("id", cursor.getString(4))
                assertEquals("CASCADE", cursor.getString(6))
            }
    }

    @Test
    fun skippedWeightFoodCalibrationCrud() = runBlocking {
        repo.recordSkippedSession(SessionSkip(dateIso = "2026-01-07", dayIndex = 1))
        repo.recordWeight(WeightEntry(dateIso = "2026-01-07", kg = 70f))
        repo.addFoodEntry(FoodEntry(id = "f1", dateIso = "2026-01-07", name = "Rice", kcal = 400, proteinG = 8))
        repo.saveCalibration(Calibration(exerciseId = "ex-a", weightKg = 50f, reps = 6, dateIso = "2026-01-07"))

        val snapshot = repo.observeSnapshot().first()
        assertEquals(listOf(SessionSkip("2026-01-07", 1)), snapshot.skippedSessions)
        assertEquals(listOf(WeightEntry("2026-01-07", 70f)), snapshot.weights)
        assertEquals(1, snapshot.foodEntries.size)
        assertEquals(listOf(Calibration("ex-a", 50f, 6, "2026-01-07")), snapshot.calibrations)

        repo.removeSkippedSession("2026-01-07")
        repo.deleteFoodEntry("f1")
        db.weightDao().deleteByDate("2026-01-07")
        db.calibrationDao().deleteByExercise("ex-a")

        val cleared = repo.observeSnapshot().first()
        assertTrue(cleared.skippedSessions.isEmpty())
        assertTrue(cleared.weights.isEmpty())
        assertTrue(cleared.foodEntries.isEmpty())
        assertTrue(cleared.calibrations.isEmpty())
    }

    @Test
    fun activeSessionCrud() = runBlocking {
        val dao = db.activeSessionDao()
        assertNull(dao.get())
        val draft = sampleDraft()
        repo.saveActiveSession(draft)
        assertEquals(draft, repo.observeSnapshot().first().activeSession)
        repo.clearActiveSession()
        assertNull(dao.get())
    }

    // Constraints -------------------------------------------------------------

    @Test
    fun primaryKeyUniquenessMatchesDomainInvariants() = runBlocking {
        // One weight per date: re-recording replaces, never duplicates.
        repo.recordWeight(WeightEntry("2026-01-08", 70f))
        repo.recordWeight(WeightEntry("2026-01-08", 71f))
        assertEquals(listOf(WeightEntry("2026-01-08", 71f)), db.weightDao().getAll().map { WeightEntry(it.dateIso, it.kg) })

        // One calibration per exercise.
        repo.saveCalibration(Calibration("ex-a", 50f, 6, "2026-01-08"))
        repo.saveCalibration(Calibration("ex-a", 55f, 5, "2026-01-09"))
        assertEquals(1, db.calibrationDao().getAll().size)
        assertEquals(55f, db.calibrationDao().getByExercise("ex-a")!!.weightKg)

        // One skipped session per date, whatever the day index.
        repo.recordSkippedSession(SessionSkip("2026-01-08", 0))
        repo.recordSkippedSession(SessionSkip("2026-01-08", 2))
        assertEquals(listOf(SessionSkip("2026-01-08", 2)), repo.observeSnapshot().first().skippedSessions)

        // Duplicate workout id aborts.
        repo.logWorkout(sampleWorkout("dup"))
        try {
            repo.logWorkout(sampleWorkout("dup"))
            fail("duplicate workout id should abort")
        } catch (expected: SQLiteConstraintException) {
            // expected
        }
        assertEquals(1, db.workoutDao().getAll().size)
    }

    // Transactions -------------------------------------------------------------

    @Test
    fun workoutPlusSetsInsertIsAtomic() = runBlocking {
        val workout = sampleWorkout("atomic")
        val entities = workout.sets.mapIndexed { index, set ->
            app.yal.fit.data.SetEntryEntity(
                workoutId = workout.id,
                ordinal = 0, // duplicate composite key on purpose
                exerciseId = set.exerciseId,
                setIndex = set.setIndex,
                reps = set.reps,
                weightKg = set.weightKg,
                rir = set.rir,
            )
        }
        val entity = app.yal.fit.data.WorkoutEntity(
            id = workout.id,
            dateIso = workout.dateIso,
            dayIndex = workout.dayIndex,
            week = workout.week,
            seconds = workout.seconds,
            note = workout.note,
            skippedExerciseIds = workout.skippedExerciseIds,
            partial = workout.partial,
            focus = workout.focus,
        )
        try {
            db.workoutDao().insertWorkoutWithSets(entity, entities)
            fail("duplicate ordinal should abort the whole transaction")
        } catch (expected: SQLiteConstraintException) {
            // expected: the workout row must not survive either
        }
        assertTrue(db.workoutDao().getAll().isEmpty())
        assertTrue(db.workoutDao().setsForWorkout(workout.id).isEmpty())
    }

    @Test
    fun finishAndSkipClearDraftAtomically() = runBlocking {
        repo.saveActiveSession(sampleDraft())
        repo.finishWorkoutAndClearDraft(sampleWorkout("fin"))
        var snapshot = repo.observeSnapshot().first()
        assertNull(snapshot.activeSession)
        assertEquals(listOf("fin"), snapshot.workouts.map { it.id })

        // A failing finish (duplicate id) leaves the draft untouched.
        repo.saveActiveSession(sampleDraft())
        try {
            repo.finishWorkoutAndClearDraft(sampleWorkout("fin"))
            fail("duplicate workout id should abort")
        } catch (expected: SQLiteConstraintException) {
            // expected
        }
        assertNotNull(db.activeSessionDao().get())

        repo.skipSessionAndClearDraft(SessionSkip(dateIso = "2026-01-10", dayIndex = 1))
        snapshot = repo.observeSnapshot().first()
        assertNull(snapshot.activeSession)
        assertEquals(listOf(SessionSkip("2026-01-10", 1)), snapshot.skippedSessions)
    }

    // Repository snapshot + flow ----------------------------------------------

    @Test
    fun repositoryAssemblesFullSnapshot() = runBlocking {
        val profile = sampleProfile()
        val program = sampleProgram()
        val workout = sampleWorkout()
        val draft = sampleDraft()

        repo.putMeta("lang", Lang.EN.name)
        repo.putMeta("bodyModel", Sex.FEMALE.name)
        repo.putMeta("onboarded", "true")
        repo.putMeta("healthConnectEnabled", "true")
        repo.putMeta("planVersion", "7")
        repo.saveProfile(profile)
        repo.saveProgram(program)
        repo.logWorkout(workout)
        repo.recordSkippedSession(SessionSkip("2026-01-07", 1))
        repo.recordWeight(WeightEntry("2026-01-07", 63.5f))
        repo.addFoodEntry(FoodEntry("f1", "2026-01-07", "Rice", 400, 8))
        repo.saveCalibration(Calibration("ex-a", 50f, 6, "2026-01-07"))
        repo.saveActiveSession(draft)

        val expected = AppData(
            lang = Lang.EN,
            profile = profile,
            program = program,
            workouts = listOf(workout),
            skippedSessions = listOf(SessionSkip("2026-01-07", 1)),
            weights = listOf(WeightEntry("2026-01-07", 63.5f)),
            foodEntries = listOf(FoodEntry("f1", "2026-01-07", "Rice", 400, 8)),
            healthConnectEnabled = true,
            calibrations = listOf(Calibration("ex-a", 50f, 6, "2026-01-07")),
            bodyModel = Sex.FEMALE,
            onboarded = true,
            planVersion = 7,
            schemaVersion = 2,
            activeSession = draft,
        )
        assertEquals(expected, repo.observeSnapshot().first())
    }

    @Test
    fun flowEmitsUpdateWhenRecordChanges() = runBlocking {
        val initial = withTimeout(10_000) { repo.observeSnapshot().first() }
        assertTrue(initial.weights.isEmpty())

        val updated = async {
            withTimeout(10_000) {
                repo.observeSnapshot().first { snap -> snap.weights.any { it.dateIso == "2026-02-01" } }
            }
        }
        repo.recordWeight(WeightEntry("2026-02-01", 71.5f))
        val snapshot = updated.await()
        assertEquals(71.5f, snapshot.weights.single { it.dateIso == "2026-02-01" }.kg)
    }
}
