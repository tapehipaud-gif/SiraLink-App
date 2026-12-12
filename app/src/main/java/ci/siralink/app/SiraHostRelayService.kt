package ci.siralink.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import java.net.DatagramPacket
import java.net.DatagramSocket

class SiraHostRelayService : Service() {

    @Volatile private var running = false
    private var relayThread: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val port = intent?.getIntExtra("PORT", 51820) ?: 51820
        startRelay(port)
        return START_STICKY
    }

    private fun startRelay(port: Int) {
        if (running) return
        running = true
        relayThread = Thread {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(port)
                val buf = ByteArray(32767)
                Log.i("SiraHostRelay", "Relais SiraLink actif sur le port $port")
                while (running && !Thread.interrupted()) {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                }
            } catch (e: Exception) {
                Log.e("SiraHostRelay", "Arrêt relais: ${e.message}")
            } finally {
                socket?.close()
            }
        }.apply { start() }
    }

    override fun onDestroy() {
        running = false
        relayThread?.interrupt()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
