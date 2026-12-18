package app.freesail.tv.data.repo

import app.freesail.tv.data.AppDetail
import app.freesail.tv.data.AppSummary
import app.freesail.tv.data.CodeHit
import app.freesail.tv.data.LeaderRow
import app.freesail.tv.data.Period
import app.freesail.tv.data.Report
import app.freesail.tv.data.SourceInfo

/** The server's read API for the catalog (FreeSailApi; a fake in tests). */
interface CatalogSource {
    suspend fun leaderboard(period: Period, limit: Int = 50): List<LeaderRow>
    suspend fun allApps(): List<AppSummary>
    suspend fun app(id: String): AppDetail?
    suspend fun appSource(appId: String): SourceInfo?
    suspend fun recentReports(appId: String): List<Report>
    suspend fun lookupCode(code: String): CodeHit?
}

/** Home's data: the "Most liked" row (this week, or all time while the week is empty) and its top app. */
data class HomeFeed(val rows: List<LeaderRow>, val weekly: Boolean, val hero: AppDetail?)

/**
 * The catalog, read through one memory cache (plan §3.7, assessment C1).
 *
 * Values younger than [ttlMs] come from memory; older ones are fetched again.
 * The time limit matches Loader.STALE_AFTER_MS, so a screen coming back after a
 * minute still gets fresh data, while screens opened in between share one fetch
 * (Browse, Categories, My apps and Charts all read the same app list).
 *
 * Reports, codes and the tracked source aren't cached: they change with the
 * person's own actions, or are looked up once.
 */
class CatalogRepository(
    private val api: CatalogSource,
    ttlMs: Long = TTL_MS,
    clock: () -> Long = System::currentTimeMillis,
) {
    private val boards = MemoryCache<Pair<Period, Int>, List<LeaderRow>>(ttlMs, clock)
    private val apps = MemoryCache<Unit, List<AppSummary>>(ttlMs, clock)
    private val details = MemoryCache<String, AppDetail>(ttlMs, clock)
    private val home = MemoryCache<Unit, HomeFeed>(ttlMs, clock)

    suspend fun leaderboard(period: Period, limit: Int = 50): List<LeaderRow> =
        boards.get(period to limit) { api.leaderboard(period, limit) }
    fun cachedLeaderboard(period: Period, limit: Int = 50): List<LeaderRow>? = boards.peek(period to limit)

    /** Every app the server shows to this TV (RLS already hides 18+ and non-live). */
    suspend fun allApps(): List<AppSummary> = apps.get(Unit) { api.allApps() }
    fun cachedApps(): List<AppSummary>? = apps.peek(Unit)

    /** One app, or null if it's gone (removed, hidden, or never existed). Gone isn't cached. */
    suspend fun app(id: String): AppDetail? = try {
        details.get(id) { api.app(id) ?: throw Gone() }
    } catch (_: Gone) {
        null
    }
    fun cachedApp(id: String): AppDetail? = details.peek(id)

    /** Early on the week may be empty: Home falls back to all-time (SPEC §4.4 note). */
    suspend fun homeFeed(): HomeFeed = home.get(Unit) {
        val week = leaderboard(Period.Week, HOME_ROWS)
        val rows = week.ifEmpty { leaderboard(Period.All, HOME_ROWS) }
        HomeFeed(rows, week.isNotEmpty(), rows.firstOrNull()?.let { app(it.appId) })
    }
    fun cachedHomeFeed(): HomeFeed? = home.peek(Unit)

    suspend fun appSource(appId: String): SourceInfo? = api.appSource(appId)
    suspend fun recentReports(appId: String): List<Report> = api.recentReports(appId)
    suspend fun lookupCode(code: String): CodeHit? = api.lookupCode(code)

    /** A like or unlike went through: every cached copy of the app's count moves by [change]. */
    fun likeChanged(appId: String, change: Int) {
        details.update(appId) { it.copy(likeCount = it.likeCount + change) }
        apps.updateAll { list -> list.map { if (it.id == appId) it.copy(likeCount = it.likeCount + change) else it } }
        boards.updateAll { list ->
            list.map { if (it.appId == appId) it.copy(likeCount = it.likeCount + change, periodLikes = it.periodLikes + change) else it }
        }
        home.update(Unit) { f -> f.copy(hero = f.hero?.let { if (it.id == appId) it.copy(likeCount = it.likeCount + change) else it }) }
    }

    private class Gone : Exception()

    companion object {
        /** Same as Loader.STALE_AFTER_MS. */
        const val TTL_MS = 60_000L
        const val HOME_ROWS = 6
    }
}
