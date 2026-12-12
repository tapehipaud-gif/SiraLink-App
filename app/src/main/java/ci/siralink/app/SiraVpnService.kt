package ci.siralink.app

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

class SiraVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    @Volatile private var isRunning = false
    private var tunnelThread: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val hostIp = intent?.getStringExtra("HOST_IP") ?: return START_NOT_STICKY
        val hostPort = intent?.getIntExtra("HOST_PORT", 51820) ?: 51820
        startVpnTunnel(hostIp, hostPort)
        return START_STICKY
    }

    private fun startVpnTunnel(hostIp: String, hostPort: Int) {
        if (isRunning) return
        isRunning = true

        val builder = Builder()
            .setSession("SiraLink Tunnel")
            .addAddress("10.10.0.2", 24)
            .addDnsServer("1.1.1.1")
            .addDnsServer("8.8.8.8")
            .addRoute("0.0.0.0", 0)
            .setMtu(1400)

        vpnInterface = builder.establish()

        tunnelThread = Thread {
            val fd = vpnInterface ?: return@Thread
            val input = FileInputStream(fd.fileDescriptor)
            val udpSocket = DatagramSocket()
            protect(udpSocket)

            try {
                val targetAddr = InetAddress.getByName(hostIp)
                val packet = ByteBuffer.allocate(32767)

                while (isRunning && !Thread.interrupted()) {
                    val length = input.read(packet.array())
                    if (length > 0) {
                        val outPacket = DatagramPacket(packet.array(), length, targetAddr, hostPort)
                        udpSocket.send(outPacket)
                        packet.clear()
                    }
                }
            } catch (e: Exception) {
                Log.e("SiraVpnService", "Erreur tunnel: ${e.message}")
            } finally {
                udpSocket.close()
            }
        }.apply { start() }
    }

    override fun onDestroy() {
        isRunning = false
        tunnelThread?.interrupt()
        vpnInterface?.close()
        super.onDestroy()
    }
}
