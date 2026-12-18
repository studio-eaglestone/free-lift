package com.studioeaglestone.freelift.ui

import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.i18n.AppStrings

internal fun Exercise.displayName(strings: AppStrings): String =
    nameKey?.let { strings[it] } ?: name.ifBlank { id }

internal fun SessionEntry.displayName(strings: AppStrings): String =
    exerciseNameKey?.let { strings[it] }
        ?: exerciseName.ifBlank {
            Exercises.byId(exerciseId)?.let { it.displayName(strings) } ?: exerciseId
        }
