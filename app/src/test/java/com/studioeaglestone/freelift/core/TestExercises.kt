package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.i18n.buildExerciseCatalog

object TestExercises {
    val catalog: ExerciseCatalog by lazy { buildExerciseCatalog(TestLanguagePacks.packs.values) }
}
