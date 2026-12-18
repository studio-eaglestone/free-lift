package com.studioeaglestone.freelift.ui

import com.studioeaglestone.freelift.core.ProgramDay
import com.studioeaglestone.freelift.i18n.AppStrings

internal fun workoutDayLabel(day: ProgramDay, strings: AppStrings): String =
    strings[if (day == ProgramDay.A) "program.day_a" else "program.day_b"]
