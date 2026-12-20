package com.example.diarytripeljump.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

/** Статусы и результаты берём из одного снимка Room, включая смену суток без записи в БД. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal class TrainingTimeline(repository: TripleJumpRepository, scope: CoroutineScope) {
    private val saved = repository.getAllTrainingsWithExercises()
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    fun original(id: Long) = saved.replayCache.firstOrNull()?.find { it.training.id == id }

    private val snapshots = saved.flatMapLatest { rows ->
        flow {
            while (true) {
                val now = System.currentTimeMillis()
                val today = startOfDay(now)
                emit(rows.map { it.forDiary(now, today) })
                val next = rows.minOfOrNull { it.training.nextPhaseChange(now) } ?: Long.MAX_VALUE
                delay((next - now).coerceIn(1L, 60_000L))
            }
        }
    }.flowOn(Dispatchers.Default).distinctUntilChanged().shareIn(scope, SharingStarted.Eagerly, replay = 1)

    val sessions = snapshots.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val results = combine(snapshots, repository.getStandaloneResults()) { rows, standalone ->
        eligibleResults(rows, standalone)
    }.flowOn(Dispatchers.Default).distinctUntilChanged().shareIn(scope, SharingStarted.Eagerly, replay = 1)
}

internal fun eligibleResults(
    sessions: List<TrainingWithExercises>,
    standalone: List<ExerciseResult>
): List<ExerciseResult> {
    val completed = sessions.filter { it.training.completed == true && !it.training.isSkipped }
    return (completed.flatMap { it.exerciseResults } + standalone.filter { it.trainingSessionId == null })
        .sortedByDescending { it.date }
}
