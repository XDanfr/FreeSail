package app.freesail.tv.data.repo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * A small in-memory cache with a time limit (plan §3.7). Catalog JSON is small,
 * so it lives in memory only; images are cached on disk by Coil.
 *
 * - [get] returns a value younger than [ttlMs] without fetching; otherwise it
 *   fetches. Callers asking for the same key at once share one fetch.
 * - [peek] returns what's there, however old: screens show it at once and
 *   refresh behind it (stale-while-revalidate, see Loader's `cached`).
 * - A failed fetch keeps the old value and throws, so the caller decides.
 */
class MemoryCache<K, V>(
    private val ttlMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Entry<V>(val value: V, val at: Long)

    // One lock for both maps, held only for short, non-suspending steps.
    private val entries = HashMap<K, Entry<V>>()
    private val inFlight = HashMap<K, CompletableDeferred<V>>()

    suspend fun get(key: K, fetch: suspend () -> V): V {
        var mine = false
        val waitFor: CompletableDeferred<V> = synchronized(this) {
            entries[key]?.let { if (clock() - it.at < ttlMs) return it.value }
            inFlight[key] ?: CompletableDeferred<V>().also { inFlight[key] = it; mine = true }
        }
        if (!mine) {
            return try {
                waitFor.await()
            } catch (e: CancellationException) {
                // The caller that was fetching went away (its screen closed). Unless
                // this caller was cancelled too, fetch for ourselves.
                currentCoroutineContext().ensureActive()
                get(key, fetch)
            }
        }
        try {
            val v = fetch()
            synchronized(this) { entries[key] = Entry(v, clock()); inFlight.remove(key) }
            waitFor.complete(v)
            return v
        } catch (e: Throwable) {
            synchronized(this) { inFlight.remove(key) }
            waitFor.completeExceptionally(e)
            throw e
        }
    }

    /** The cached value, however old, or null. */
    fun peek(key: K): V? = synchronized(this) { entries[key]?.value }

    /** Changes a cached value in place (a like), keeping its age. */
    fun update(key: K, change: (V) -> V): Unit = synchronized(this) {
        entries[key]?.let { entries[key] = Entry(change(it.value), it.at) }
    }

    /** Changes every cached value (a like count shown in several lists). */
    fun updateAll(change: (V) -> V): Unit = synchronized(this) {
        for ((k, e) in entries.entries.toList()) entries[k] = Entry(change(e.value), e.at)
    }

    fun invalidate(key: K) { synchronized(this) { entries.remove(key) } }

    fun clear() { synchronized(this) { entries.clear() } }
}
