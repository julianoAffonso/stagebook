package br.app.stagebook.data

import android.content.Context
import androidx.core.content.edit
import br.app.stagebook.domain.BandCrypto
import br.app.stagebook.domain.BandProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The band over the internet (no server of ours: the same ntfy.sh as the 3 words, all encrypted), with **resend until
 * it arrives**:
 * - whoever accepts a send through the 3 words joins the band and sends back an "ok"; the sender keeps the "ok" and
 *   starts trusting them too (the same trust as the local network) and answers "welcome", so the other stops repeating;
 *   a band invite lets in only the first one (see [admit]);
 * - between band devices, each pair has its own inbox; the receiver sends back a receipt; with no receipt, the sender
 *   resends once the service has deleted it (12 h);
 * - when they meet on the same Wi-Fi (rehearsal, show), whatever is pending goes through right away.
 *
 * **Battery** (user's request): nothing runs with the app closed; on open, it tries once; the Wi-Fi search to catch up
 * lasts 30 s and only happens with something pending (never on stage); resending only after 12 h; each pending item
 * gives up after 30 days or 5 resends.
 */
@Singleton
class BandInternet @Inject constructor(
    @ApplicationContext context: Context,
    private val cloud: SetlistCloud,
    private val trust: BandTrust,
    private val identity: DeviceIdentity,
    private val inbox: BandInbox,
    private val connectivity: Connectivity,
    private val link: BandLink,
    private val links: ReceiveLinks = ReceiveLinks(context),
) {
    /** One of my sends to a member's inbox, until the receipt arrives. */
    @Serializable
    private data class Out(val id: String, val to: String, val list: String, val songs: List<SetlistCloud.SharedSong>, val at: Long, val sentAt: Long, val tries: Int = 1)

    /** One of my sends through the 3 words (to collect the "ok" of whoever accepts); [invite]: a band invite. */
    @Serializable
    private data class MyCode(val code: String, val until: Long, val invite: Boolean = false)

    /** A send through the words that I accepted: my "ok" keeps repeating until the sender says welcome. */
    @Serializable
    private data class Accepted(val code: String, val from: String, val until: Long)

    /** One of my invites someone already took ([id]): nobody else joins with it. */
    @Serializable
    private data class UsedInvite(val code: String, val id: String, val until: Long)

    private val prefs = context.getSharedPreferences("band_net", Context.MODE_PRIVATE)
    // the queue carries every song sent, once per member: a file of its own instead of the prefs (audit 01/11)
    private val outFile = java.io.File(context.filesDir, OUT_FILE)
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = backgroundScope(Dispatchers.IO)   // errors logged, never a crash on stage
    private val lock = Mutex()
    private val usedLock = Any()   // the used invites: claimed from the sync and from the Wi-Fi

    // declared before [init]: its coroutines already use them
    private val syncDeferred = java.util.concurrent.atomic.AtomicBoolean(false)
    internal val syncRuns = java.util.concurrent.atomic.AtomicInteger()   // passes that ran (the tests count them)

    init {
        // the words' "ok" arriving over the local network: checked against my saved sends
        link.codeAckHandler = { hello, body ->
            val found = myCodes().firstNotNullOfOrNull { c -> cloud.checkAckBody(body, listOf(c.code))?.let { c.code to it } }
            val h = found?.second
            when {
                found == null || h == null || h.id != hello.id -> false
                trust.isMember(h.id) -> { trust.add(h.id, h.name, h.key); true }
                else -> admit(found.first, listOf(h)).isNotEmpty()   // an invite someone else took says no
            }
        }
        // a band member showed up on the Wi-Fi: deliver whatever is pending for them (without waiting for the service)
        // the stage closed with an automatic sync put off: it runs now, once
        scope.launch { link.stageOpen.collect { open -> if (!open && syncDeferred.getAndSet(false)) sync(force = false) } }
        scope.launch { link.onlineMembers.collect { peers -> if (peers.isNotEmpty()) settleOnLan(peers) } }
        // the show on screen, the app in front and nobody of the band on this Wi-Fi: what they send only comes over the
        // internet, and that queue was read on app open alone, so a setlist sent during a show sat there until the
        // end (show of 12/12). Read now and then, and only then: with someone on the Wi-Fi, or off stage, nothing runs
        scope.launch {
            kotlinx.coroutines.flow.combine(link.stageOpen, link.inFront, link.onlineMembers) { stage, front, peers -> stage && front && peers.isEmpty() }
                .distinctUntilChanged()
                .collectLatest { alone ->
                    while (alone) {
                        kotlinx.coroutines.delay(stagePollMs)
                        if (trust.members.value.isEmpty() || !isOnline()) continue
                        stagePolls.incrementAndGet()
                        lock.withLock { runCatching { syncInternet(inboxOnly = true) } }
                    }
                }
        }
    }

    internal var stagePollMs = STAGE_POLL_MS
    internal var isOnline: () -> Boolean = { connectivity.isOnline() }
    internal val stagePolls = java.util.concurrent.atomic.AtomicInteger()   // looks at the queue during a show (the tests count them)

    private fun <T> load(key: String, ser: kotlinx.serialization.KSerializer<T>): List<T> =
        runCatching { json.decodeFromString(ListSerializer(ser), prefs.getString(key, null) ?: return emptyList()) }.getOrDefault(emptyList())

    private fun <T> save(key: String, ser: kotlinx.serialization.KSerializer<T>, list: List<T>) =
        prefs.edit { putString(key, json.encodeToString(ListSerializer(ser), list)) }

    private fun loadOut(): List<Out> =
        runCatching { json.decodeFromString(ListSerializer(Out.serializer()), outFile.readText()) }.getOrDefault(emptyList())

    private fun saveOut(list: List<Out>) {
        runCatching { outFile.replaceAtomically(json.encodeToString(ListSerializer(Out.serializer()), list).toByteArray()) }
            .onFailure { android.util.Log.w("BandInternet", "couldn't save the send queue", it) }
    }

    private fun now() = System.currentTimeMillis()
    private fun outbox() = loadOut().filter { now() - it.at < KEEP_MS && it.tries <= MAX_TRIES }
    private fun myCodes() = load(KEY_CODES, MyCode.serializer()).filter { it.until > now() }
    private fun accepted() = load(KEY_ACCEPTED, Accepted.serializer()).filter { it.until > now() }

    private fun pairKey(member: BandTrust.Member): ByteArray? =
        BandCrypto.publicKey(member.key)?.let { BandCrypto.pairKey(identity.privateKey, identity.id, it, member.id) }

    /**
     * One of my sends through the 3 words: kept for 30 days to collect the "ok"s of whoever accepts (also on the local
     * network). Its link never opens this device's own receive screen (the person may copy their own message).
     */
    fun remember(code: String, invite: Boolean = false) {
        links.markSeen(code)
        // under the same lock as the sync: the sync writes its lists back at the end and would drop this (audit 30/10)
        scope.launch { lock.withLock { save(KEY_CODES, MyCode.serializer(), myCodes() + MyCode(code, now() + KEEP_MS, invite)) } }
    }

    /**
     * I accepted a send through the words: the sender joins the band; my "ok" goes now and repeats until they confirm.
     * An [invite]'s "ok" only repeats while the invite can be taken (it counts for nothing after that).
     */
    fun accepted(code: String, from: BandProtocol.Hello?, invite: Boolean = false) {
        from ?: return
        if (from.id == identity.id) return   // never my own device as a member of my band
        trust.add(from.id, from.name, from.key)
        val until = now() + if (invite) ACK_WINDOW_MS else KEEP_MS
        // the "ok" waits for a running sync instead of being overwritten by its end (lost when the first ack failed)
        scope.launch {
            lock.withLock { save(KEY_ACCEPTED, Accepted.serializer(), accepted().filterNot { it.code == code } + Accepted(code, from.id, until)) }
            cloud.ack(code)
        }
    }

    /**
     * Who of [acks] (the "ok"s for my send [code], oldest first) joins the band now, already added to it. A setlist
     * send lets in everyone who accepts; an invite only the first one this device sees, while it lasts (user, 07/11):
     * later "ok"s for it are ignored, even after a restart. Someone already in the band doesn't use it up.
     */
    internal fun admit(code: String, acks: List<BandProtocol.Hello>): List<BandProtocol.Hello> {
        val mine = myCodes().firstOrNull { it.code == code }
        val fresh = acks.filterNot { trust.isMember(it.id) }.distinctBy { it.id }
        val joining = when {
            mine == null || !mine.invite -> fresh
            now() - (mine.until - KEEP_MS) >= ACK_WINDOW_MS -> emptyList()   // the invite is over
            else -> fresh.take(1).filter { claim(code, it.id, mine.until) }
        }
        joining.forEach { trust.add(it.id, it.name, it.key) }
        return joining
    }

    // marks the invite as taken by [id]; false if someone already took it (the sync and the Wi-Fi may race)
    private fun claim(code: String, id: String, until: Long): Boolean = synchronized(usedLock) {
        val used = load(KEY_USED, UsedInvite.serializer()).filter { it.until > now() }
        if (used.any { it.code == code }) return false
        save(KEY_USED, UsedInvite.serializer(), used + UsedInvite(code, id, until))
        true
    }

    /**
     * The codes worth asking the internet about: the send stays on the server 12 h (nobody accepts after that) and an
     * "ok" another 12 h, so older codes only cost one request each, every sync, holding the lock (audit 01/11). The
     * "ok" on the local network still counts for the whole 30 days (an invite's, only while the invite lasts).
     */
    internal fun recentCodes(codes: List<Pair<String, Long>>, now: Long): List<String> =
        codes.filter { (_, until) -> now - (until - KEEP_MS) < ACK_WINDOW_MS }.map { it.first }

    /** The "ok"s for one of my sends: whoever accepted joins the band (and gets a welcome). Returns the new names. */
    suspend fun checkAcks(code: String): List<String> = admit(code, cloud.acks(code)).map { h ->
        trust.member(h.id)?.let(::pairKey)?.let { cloud.welcome(it, h.id) }
        h.name
    }

    /**
     * On app open: a single pass (internet, if available) and, with something pending, 30 s of Wi-Fi search to catch
     * up.
     */
    fun onAppOpen() = sync(force = false)

    /**
     * "Sync with the band" (Import menu): the same pass, right away without waiting to reopen the app; the Wi-Fi search
     * runs even with nothing pending (there may be news from someone nearby).
     */
    fun syncNow() = sync(force = true)

    // on stage there is no download and no lyrics swap (StageGate's rule): the automatic pass waits for the stage to close;
    // the person's own "Sync" ([force]) goes on
    private fun sync(force: Boolean) {
        if (!force && link.stageOpen.value) { syncDeferred.set(true); return }
        scope.launch {
            lock.withLock {
                syncRuns.incrementAndGet()
                val pending = outbox().isNotEmpty() || accepted().isNotEmpty()
                if (trust.members.value.isNotEmpty() && connectivity.isOnline()) runCatching { syncInternet() }
                if ((pending || force) && trust.members.value.isNotEmpty()) link.burst()
            }
        }
    }

    // [inboxOnly]: the look during a show, one request per member: the 3 words' "ok"s and my own repeated "ok" wait for
    // the app's next open
    private suspend fun syncInternet(inboxOnly: Boolean = false) {
        if (!inboxOnly) {
            recentCodes(myCodes().map { it.code to it.until }, now()).forEach { runCatching { checkAcks(it) } }
            accepted().forEach { runCatching { cloud.ack(it.code) } }   // repeats the "ok" until the welcome arrives
        }
        val seenBefore = prefs.getStringSet(KEY_SEEN, emptySet()).orEmpty()
        val seen = seenBefore.toMutableSet()
        var out = outbox()
        var acc = accepted()
        val since = mutableMapOf<String, String>()   // each member's cursor, written once at the end (audit 01/11)
        try {
            trust.members.value.forEach { m ->
                val key = pairKey(m) ?: return@forEach
                val got = cloud.fetchPair(key, prefs.getString("$KEY_SINCE${m.id}", null)) { pid -> "${m.id}|$pid" in seen } ?: return@forEach
                // they asked for songs missing from the setlist I sent (T12): answers with the ones I have, in a songs
                // package
                got.requests.forEach { wanted -> answerRequest(key, m.id, wanted) }
                got.packages.forEach { (pid, text, songs) ->
                    // a repeat (a resend that arrived twice) doesn't come in again; the receipt goes anyway
                    if (seen.add("${m.id}|$pid")) inbox.add(m.id, m.name, text, songs, got.breaks[pid])
                    cloud.receipt(key, m.id, pid)
                }
                out = out.filterNot { it.to == m.id && it.id in got.receipts }
                if (got.welcome) acc = acc.filterNot { it.from == m.id }
                got.last?.let { since[m.id] = it }
            }
            // no receipt and the service already deleted it (12 h): send again, with the same id
            out = out.map { o ->
                if (now() - o.sentAt < RESEND_AFTER_MS) return@map o
                val m = trust.member(o.to) ?: return@map o
                val key = pairKey(m) ?: return@map o
                val ok = cloud.sendToPair(key, o.to, java.util.Base64.getDecoder().decode(o.list), o.songs, o.id)
                if (ok) o.copy(sentAt = now(), tries = o.tries + 1) else o
            }
        } finally {
            // also when a member's fetch fails halfway: what already arrived keeps its cursor and its "seen"
            saveOut(out)
            prefs.edit {
                putString(KEY_ACCEPTED, json.encodeToString(ListSerializer(Accepted.serializer()), acc))
                // the newest ones stay: a set has no order, and "the last 300" of it dropped any (audit 22/11)
                putStringSet(KEY_SEEN, (seenBefore.toList() + (seen - seenBefore)).takeLast(MAX_SEEN).toSet())
                since.forEach { (id, last) -> putString("$KEY_SINCE$id", last) }
                // someone who left the band leaves no cursor behind (they only added up)
                val members = trust.members.value.map { it.id }.toSet()
                prefs.all.keys.filter { it.startsWith(KEY_SINCE) && it.removePrefix(KEY_SINCE) !in members }.forEach { remove(it) }
            }
        }
    }

    /**
     * Answers a member's request for songs that came over the internet: the songs here, each as the copy asked for (lyrics
     * only goes without the chords, as on the Wi-Fi), in a songs package to their inbox. false = nothing here, or it didn't go.
     */
    internal suspend fun answerRequest(key: ByteArray, memberId: String, wanted: List<BandLink.Wanted>): Boolean {
        val (list, songs) = link.onlineAnswer(wanted) ?: return false
        return cloud.sendToPair(key, memberId, list, songs, UUID.randomUUID().toString())
    }

    // on the same Wi-Fi: sends with no receipt go directly (and leave the queue); my pending "ok" too. The lock is held
    // only to read and to write, never while sending over the Wi-Fi (a member out of reach took up to 15 s with the
    // lock, and every sync and "accepted" waited), and nothing is written when nothing went (this runs at every change
    // of who is online)
    internal suspend fun settleOnLan(peers: List<BandLink.Peer>) {
        val ids = peers.associateBy { it.id }
        val (out, acc) = lock.withLock { outbox() to accepted() }
        val sentOut = out.filter { o ->
            val peer = ids[o.to] ?: return@filter false
            val body = link.packageFor(o.to, java.util.Base64.getDecoder().decode(o.list), o.songs) ?: return@filter false
            link.sendTo(peer, body)
        }.map { it.id to it.to }.toSet()
        val sentAcc = acc.filter { a ->
            val peer = ids[a.from] ?: return@filter false
            val body = cloud.ackBody(a.code) ?: return@filter false
            link.sendTo(peer, body, BandProtocol.Kind.CODE_ACK)
        }.map { it.code to it.from }.toSet()
        if (sentOut.isEmpty() && sentAcc.isEmpty()) return
        lock.withLock {
            // what changed meanwhile (a send queued, a receipt) stays: only what went leaves the queue
            if (sentOut.isNotEmpty()) saveOut(outbox().filterNot { (it.id to it.to) in sentOut })
            if (sentAcc.isNotEmpty()) save(KEY_ACCEPTED, Accepted.serializer(), accepted().filterNot { (it.code to it.from) in sentAcc })
        }
    }

    /**
     * Sends to band members not in [skip] (already got it over Wi-Fi), keeping it until the receipt; returns how many
     * it went to.
     */
    suspend fun sendToBand(list: ByteArray, songs: List<SetlistCloud.SharedSong>, skip: Set<String>): Int = lock.withLock {
        val targets = trust.members.value.filterNot { it.id in skip }
        val listB64 = java.util.Base64.getEncoder().encodeToString(list)
        val sent = targets.mapNotNull { m ->
            val key = pairKey(m) ?: return@mapNotNull null
            val id = UUID.randomUUID().toString().take(8)
            val ok = cloud.sendToPair(key, m.id, list, songs, id)
            // even if it didn't go now (no internet), it stays in the queue: goes on app open or when they meet on the
            // Wi-Fi
            Out(id, m.id, listB64, songs, now(), if (ok) now() else 0L) to ok
        }
        saveOut(outbox() + sent.map { it.first })
        sent.count { it.second }
    }

    /** How many sends are waiting for a receipt (for the screen, if needed). */
    fun pendingCount() = outbox().size

    /**
     * Asks the setlist's sender (a band member) online for the missing songs (T12). They answer when their app syncs,
     * and the songs arrive in "Received from the band". false = not in the band or no internet.
     */
    suspend fun requestSongs(memberId: String, wanted: List<BandLink.Wanted>): Boolean {
        val m = trust.member(memberId) ?: return false
        val key = pairKey(m) ?: return false
        return runCatching { cloud.requestFromPair(key, m.id, wanted) }.getOrDefault(false)
    }

    private companion object {
        const val OUT_FILE = "band_outbox.json"
        const val KEY_CODES = "codes"
        const val KEY_ACCEPTED = "accepted"
        const val KEY_USED = "used_invites"
        const val KEY_SINCE = "since_"
        const val KEY_SEEN = "seen"
        const val KEEP_MS = 30L * 24 * 60 * 60 * 1000      // gives up after 30 days
        const val ACK_WINDOW_MS = 26L * 60 * 60 * 1000      // 12 h of the send + 12 h of the "ok" + a margin
        const val RESEND_AFTER_MS = 12L * 60 * 60 * 1000   // the service keeps it 12 h: no resending before that
        const val MAX_TRIES = 5
        const val MAX_SEEN = 300
        const val STAGE_POLL_MS = 90_000L   // during a show with nobody on the Wi-Fi: little battery and data on a weak tablet
    }
}
