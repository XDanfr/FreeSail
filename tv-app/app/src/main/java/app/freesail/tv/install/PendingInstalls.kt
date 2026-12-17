package app.freesail.tv.install

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Installs handed to Android that haven't finished being dealt with, kept in
 * storage so they survive the process being killed (for example while
 * Android's confirm dialog is open).
 *
 * A record is written before the install session is committed, and moves:
 *
 *   PENDING  -> DUE      -> SENDING -> (deleted)   app install succeeded, being recorded
 *   PENDING  -> FAILED_UNSEEN       -> (deleted)   failed; deleted once a page has shown it
 *   PENDING  -> (deleted)                          self-update succeeded (nothing to record)
 *
 * Recording an install is AT MOST ONCE, not exactly once. The backend has no
 * idempotent way to record an install, so:
 *  - a record is resent only from DUE, i.e. when the request certainly never
 *    started or certainly never reached the server;
 *  - DUE -> SENDING is saved before the request goes out, and a record found
 *    in SENDING after the process died is dropped, not resent, because the
 *    server may or may not have stored it;
 *  - an unclear result (timeout after sending, 5xx) is dropped too.
 * So a successful install is never counted twice, and is lost only when the
 * process dies mid-request or the network fails in an unclear way.
 *
 * All changes happen under one lock and are saved synchronously. FreeSail runs
 * in a single process (no android:process in the manifest), so this lock is
 * enough to make the receiver, start-up and resume triggers safe together.
 */
class PendingInstalls(private val store: Store, private val clock: () -> Long = System::currentTimeMillis) {

    /** Where the records live. On a TV: SharedPreferences saved with commit(). */
    interface Store {
        fun read(): String?
        /** Saves synchronously; false if it couldn't be saved. */
        fun write(value: String): Boolean
    }

    @Serializable enum class Kind { APP, SELF }
    @Serializable enum class State { PENDING, DUE, SENDING, FAILED_UNSEEN }

    @Serializable
    data class Record(
        val sessionId: Int,
        val kind: Kind,
        val packageName: String,
        val appId: String? = null,
        val versionId: String? = null,
        val state: State = State.PENDING,
        val startedAt: Long,
        val attempts: Int = 0,
        val failureStatus: Int? = null,
        val failureMessage: String? = null,
    )

    /** What a success result meant. */
    enum class SuccessOutcome { UNKNOWN, IGNORED, RECORD_DUE, SELF_DONE }

    /** The result of one attempt to record an install. */
    enum class SendResult { SENT, RETRY, DROP }

    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(Record.serializer())

    private fun load(): MutableList<Record> =
        store.read()?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }?.toMutableList() ?: mutableListOf()

    private fun save(records: List<Record>): Boolean = store.write(json.encodeToString(serializer, records))

    private inline fun <T> edit(block: (MutableList<Record>) -> T): T = synchronized(lock) {
        val records = load()
        val result = block(records)
        save(records)
        result
    }

    fun all(): List<Record> = synchronized(lock) { load() }

    /** Saves a new PENDING record. Returns false if it couldn't be saved (the session must then not be committed). */
    fun add(record: Record): Boolean = synchronized(lock) {
        val records = load()
        records.removeAll { it.sessionId == record.sessionId }
        records += record.copy(state = State.PENDING, startedAt = clock())
        save(records)
    }

    /** Android reported success for [sessionId]. Safe to call twice: only a PENDING record moves on. */
    fun onSuccess(sessionId: Int, packageName: String?): Pair<SuccessOutcome, Record?> = edit { records ->
        val i = records.indexOfFirst { it.sessionId == sessionId }
        if (i < 0) return@edit SuccessOutcome.UNKNOWN to null
        val r = records[i]
        if (r.state != State.PENDING) return@edit SuccessOutcome.IGNORED to r
        if (packageName != null && packageName != r.packageName) {
            records.removeAt(i) // Android installed something other than what we asked for: never record it
            return@edit SuccessOutcome.IGNORED to r
        }
        if (r.kind == Kind.SELF || r.appId == null) {
            records.removeAt(i)
            return@edit SuccessOutcome.SELF_DONE to r
        }
        val due = r.copy(state = State.DUE)
        records[i] = due
        SuccessOutcome.RECORD_DUE to due
    }

    /** Android reported a failure for [sessionId]. Returns the record if it moved to FAILED_UNSEEN. */
    fun onFailure(sessionId: Int, status: Int, message: String?): Record? = edit { records ->
        val i = records.indexOfFirst { it.sessionId == sessionId }
        if (i < 0 || records[i].state != State.PENDING) return@edit null
        val failed = records[i].copy(state = State.FAILED_UNSEEN, failureStatus = status, failureMessage = message)
        records[i] = failed
        failed
    }

    /**
     * Claims every DUE record by moving it to SENDING. Only the caller that
     * claims a record sends it. Fails closed: if SENDING couldn't be saved,
     * nothing is returned and nothing may be sent. (Otherwise storage would
     * still say DUE while the request went out, and a restart would send it
     * again.) The records then stay DUE in storage and are tried later.
     */
    fun claimDue(): List<Record> = synchronized(lock) {
        val records = load()
        val claimed = mutableListOf<Record>()
        for (i in records.indices) {
            val r = records[i]
            if (r.state == State.DUE) {
                val sending = r.copy(state = State.SENDING, attempts = r.attempts + 1)
                records[i] = sending
                claimed += sending
            }
        }
        if (claimed.isEmpty()) return emptyList()
        if (save(records)) claimed else emptyList()
    }

    /** Ends a send that [claimDue] started. Always leaves SENDING. */
    fun finishSend(sessionId: Int, result: SendResult) = edit { records ->
        val i = records.indexOfFirst { it.sessionId == sessionId }
        if (i < 0 || records[i].state != State.SENDING) return@edit
        val r = records[i]
        val keep = result == SendResult.RETRY && r.attempts < MAX_ATTEMPTS && clock() - r.startedAt < MAX_AGE_MS
        if (keep) records[i] = r.copy(state = State.DUE) else records.removeAt(i)
    }

    /**
     * Removes records that can't make progress any more.
     *  - [processStart]: also drops SENDING records. Only call this when the
     *    process has just started, before anything could be sending.
     *  - PENDING whose session no longer exists, after an hour: dropped
     *    (committed sessions are never abandoned here).
     *  - DUE and FAILED_UNSEEN older than a day: dropped.
     */
    fun sweep(processStart: Boolean, sessionExists: (Int) -> Boolean) = edit { records ->
        val now = clock()
        records.removeAll { r ->
            val age = now - r.startedAt
            when (r.state) {
                State.SENDING -> processStart
                State.PENDING -> age > PENDING_GRACE_MS && !sessionExists(r.sessionId)
                State.DUE, State.FAILED_UNSEEN -> age > MAX_AGE_MS
            }
        }
    }

    /** The newest unseen failure for an app package, if any (left in place until [acknowledge]). */
    fun unseenFailure(kind: Kind, packageName: String?): Record? = synchronized(lock) {
        load().filter { it.kind == kind && it.state == State.FAILED_UNSEEN && (packageName == null || it.packageName == packageName) }
            .maxByOrNull { it.startedAt }
    }

    /** A page (or Settings) has shown the failure: forget it. */
    fun acknowledge(kind: Kind, packageName: String?) = edit { records ->
        records.removeAll { it.kind == kind && it.state == State.FAILED_UNSEEN && (packageName == null || it.packageName == packageName) }
    }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val MAX_AGE_MS = 24L * 60 * 60 * 1000
        const val PENDING_GRACE_MS = 60L * 60 * 1000
    }
}
