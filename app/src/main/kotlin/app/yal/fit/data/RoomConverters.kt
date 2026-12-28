package app.yal.fit.data

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Room type converters for the non-relational columns of the Room schema.
 *
 * Everything complex is stored as JSON text produced by the same
 * [yalJson] configuration as the on-device file and backups, so a value
 * round-trips identically in both representations. Used only where the
 * Phase 1B.1 design calls for a JSON blob: profile collections/screening,
 * workout skipped-exercise lists and the active-session draft payloads.
 * Enums are stored as their stable names.
 */
class RoomConverters {

    // Enums -----------------------------------------------------------------

    @TypeConverter
    fun sexToString(value: Sex): String = value.name

    @TypeConverter
    fun stringToSex(value: String): Sex = Sex.valueOf(value)

    @TypeConverter
    fun bodyTypeToString(value: BodyType): String = value.name

    @TypeConverter
    fun stringToBodyType(value: String): BodyType = BodyType.valueOf(value)

    @TypeConverter
    fun experienceToString(value: Experience): String = value.name

    @TypeConverter
    fun stringToExperience(value: String): Experience = Experience.valueOf(value)

    @TypeConverter
    fun goalToString(value: Goal): String = value.name

    @TypeConverter
    fun stringToGoal(value: String): Goal = Goal.valueOf(value)

    @TypeConverter
    fun focusToString(value: Focus?): String? = value?.name

    @TypeConverter
    fun stringToFocus(value: String?): Focus? = value?.let { Focus.valueOf(it) }

    @TypeConverter
    fun equipmentToString(value: EquipmentAccess): String = value.name

    @TypeConverter
    fun stringToEquipment(value: String): EquipmentAccess = EquipmentAccess.valueOf(value)

    // JSON blobs ------------------------------------------------------------

    @TypeConverter
    fun intListToJson(value: List<Int>): String =
        yalJson.encodeToString(ListSerializer(Int.serializer()), value)

    @TypeConverter
    fun jsonToIntList(value: String): List<Int> =
        yalJson.decodeFromString(ListSerializer(Int.serializer()), value)

    @TypeConverter
    fun intIntMapToJson(value: Map<Int, Int>): String =
        yalJson.encodeToString(MapSerializer(Int.serializer(), Int.serializer()), value)

    @TypeConverter
    fun jsonToIntIntMap(value: String): Map<Int, Int> =
        yalJson.decodeFromString(MapSerializer(Int.serializer(), Int.serializer()), value)

    @TypeConverter
    fun stringListToJson(value: List<String>): String =
        yalJson.encodeToString(ListSerializer(String.serializer()), value)

    @TypeConverter
    fun jsonToStringList(value: String): List<String> =
        yalJson.decodeFromString(ListSerializer(String.serializer()), value)

    @TypeConverter
    fun limitationListToJson(value: List<Limitation>): String =
        yalJson.encodeToString(ListSerializer(Limitation.serializer()), value)

    @TypeConverter
    fun jsonToLimitationList(value: String): List<Limitation> =
        yalJson.decodeFromString(ListSerializer(Limitation.serializer()), value)

    @TypeConverter
    fun screeningToJson(value: Screening?): String? =
        value?.let { yalJson.encodeToString(Screening.serializer(), it) }

    @TypeConverter
    fun jsonToScreening(value: String?): Screening? =
        value?.let { yalJson.decodeFromString(Screening.serializer(), it) }

    @TypeConverter
    fun setEntryListToJson(value: List<SetEntry>): String =
        yalJson.encodeToString(ListSerializer(SetEntry.serializer()), value)

    @TypeConverter
    fun jsonToSetEntryList(value: String): List<SetEntry> =
        yalJson.decodeFromString(ListSerializer(SetEntry.serializer()), value)

    @TypeConverter
    fun intStringMapToJson(value: Map<Int, String>): String =
        yalJson.encodeToString(MapSerializer(Int.serializer(), String.serializer()), value)

    @TypeConverter
    fun jsonToIntStringMap(value: String): Map<Int, String> =
        yalJson.decodeFromString(MapSerializer(Int.serializer(), String.serializer()), value)
}
