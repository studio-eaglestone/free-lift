package com.studioeaglestone.freelift.core

enum class Sex(val code: String) {
    MALE("male"),
    FEMALE("female"),
    UNSPECIFIED("unspecified");

    companion object {
        fun fromCode(code: String?): Sex = entries.firstOrNull { it.code == code } ?: UNSPECIFIED
    }
}

enum class Experience(val code: String) {
    NEW("new"),
    SOME("some"),
    REGULAR("regular");

    companion object {
        fun fromCode(code: String?): Experience = entries.firstOrNull { it.code == code } ?: NEW
    }
}

data class UserProfile(
    val age: Int,
    val sex: Sex,
    val bodyWeightKg: Double,
    val heightCm: Double = 0.0,
    val experience: Experience,
    val recentLiftsKg: Map<String, Double> = emptyMap(),
)
