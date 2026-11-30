package com.corelarry.data

import com.corelarry.analysis.AnalysisConfig
import com.corelarry.analysis.CorrelationEngine
import com.corelarry.analysis.DailySeries
import com.corelarry.analysis.Resampler
import com.corelarry.data.repo.CorrelationRepository
import com.corelarry.data.repo.EntryRepository
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.model.CorrelationMethod
import com.corelarry.model.CorrelationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/** Data for the insight detail screen. */
class PairDetail(
    val points: List<Pair<Double, Double>>,
    val lagProfile: List<Pair<Int, Double?>>,
)

/** Loads data from the repositories, runs the pure-Kotlin engine, and caches the result. */
@Singleton
class AnalysisService @Inject constructor(
    private val trackers: TrackerRepository,
    private val entries: EntryRepository,
    private val results: CorrelationRepository,
) {
    private val config = AnalysisConfig()
    private val engine = CorrelationEngine(config)
    private val tz: TimeZone get() = TimeZone.currentSystemDefault()

    suspend fun loadSeries(): List<DailySeries> = withContext(Dispatchers.Default) {
        Resampler.resampleAll(trackers.getAll(), entries.getAll(), tz)
    }

    /** All daily series belonging to one tracker (several for CATEGORY trackers). */
    suspend fun seriesForTracker(trackerId: Long): List<DailySeries> =
        loadSeries().filter { it.trackerId == trackerId }

    /** Recomputes every correlation and replaces the cached results. Returns how many were surfaced. */
    suspend fun run(): Int = withContext(Dispatchers.Default) {
        val found = engine.analyze(Resampler.resampleAll(trackers.getAll(), entries.getAll(), tz), Clock.System.now())
        results.replaceAll(found)
        found.size
    }

    suspend fun pairDetail(result: CorrelationResult): PairDetail? = withContext(Dispatchers.Default) {
        val all = Resampler.resampleAll(trackers.getAll(), entries.getAll(), tz)
        val a = all.firstOrNull { it.key == result.aKey }?.let(engine::prepare) ?: return@withContext null
        val b = all.firstOrNull { it.key == result.bKey }?.let(engine::prepare) ?: return@withContext null
        val lag = if (result.method == CorrelationMethod.EVENT_WINDOW) 0 else result.lag
        PairDetail(engine.pairedPoints(a, b, lag), engine.lagProfile(a, b))
    }
}
