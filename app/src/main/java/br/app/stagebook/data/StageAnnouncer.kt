package br.app.stagebook.data

import br.app.stagebook.domain.StageAnnouncement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends Now Playing (the current song) on the local network to live and projection apps ([StageAnnouncement]): when it
 * changes and then every 10 s, while the stage is open. One small packet at a time (negligible cost). Only with a local
 * network on (Wi-Fi, cable or the phone's hotspot, user's request, 29/10): without it, it doesn't even try.
 */
@Singleton
class StageAnnouncer @Inject constructor(private val link: BandLink) {
    private val scope = backgroundScope(Dispatchers.IO)   // errors logged, never a crash on stage
    private var job: Job? = null

    /** A song is being announced (the repeat is alive). */
    val announcing: Boolean get() = job?.isActive == true

    // the network pieces, which a test replaces: is a local network on, where the announcement goes, and the sending
    internal var onLocalNetwork: () -> Boolean = link::onWifi
    internal var targets: () -> List<InetAddress> = link::broadcastTargets
    internal var send: (ByteArray, List<InetAddress>) -> Unit = { bytes, to ->
        DatagramSocket().use { s ->
            s.broadcast = true
            for (t in to) s.send(DatagramPacket(bytes, bytes.size, t, StageAnnouncement.PORT))
        }
    }

    fun announce(a: StageAnnouncement) {
        job?.cancel()
        job = scope.launch {
            val bytes = a.encode().toByteArray()
            while (isActive) {
                if (onLocalNetwork()) runCatching {
                    // each local network's broadcast, like the band beacon: 255.255.255.255 left only by the main
                    // network, so OBS on a phone's hotspot got nothing while the phone also had 4G (user, 02/11).
                    // With no local network to name, nothing goes: that address would leave by whatever network is
                    // the main one, the mobile one included (user, 05/12: the local network only)
                    val to = targets()
                    if (to.isNotEmpty()) send(bytes, to)
                }
                delay(StageAnnouncement.REPEAT_MS)
            }
        }
    }

    fun stop() { job?.cancel(); job = null }
}
