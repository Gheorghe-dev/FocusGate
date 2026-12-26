package com.focusgate.data.local.db

import androidx.room.TypeConverter

/**
 * Room type converters.
 *
 * Collections are stored as a compact, stable, comma separated string rather than JSON
 * so the stored format stays readable in a database inspector.
 */
class Converters {

    @TypeConverter
    fun fromStringSet(value: Set<String>?): String = value?.joinToString(SEPARATOR).orEmpty()

    @TypeConverter
    fun toStringSet(value: String?): Set<String> =
        value?.split(SEPARATOR)?.filter { it.isNotBlank() }?.toSet().orEmpty()

    private companion object {
        const val SEPARATOR = "\u001F"
    }
}
