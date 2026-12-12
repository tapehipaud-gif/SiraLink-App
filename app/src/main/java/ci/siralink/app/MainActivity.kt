package ci.siralink.app

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.net.NetworkInterface
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private var pendingHostIp: String = ""
    private var pendingHostPort: Int = 51820

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            launchVpnService(pendingHostIp, pendingHostPort)
        } else {
            Toast.makeText(this, "Autorisation VPN refusée par Android", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
        }

        val title = TextView(this).apply {
            text = "SiraLink Native"
            textSize = 24f
            setPadding(0, 0, 0, 8)
        }
        val subtitle = TextView(this).apply {
            text = "Partage internet longue distance autonome (Wi-Fi / SIM)"
            textSize = 14f
            setPadding(0, 0, 0, 32)
        }

        val hostHeader = TextView(this).apply {
            text = "1. TÉLÉPHONE A : PARTAGER MA CONNEXION"
            textSize = 15f
            setPadding(0, 16, 0, 12)
        }
        val pinDisplay = TextView(this).apply {
            text = "PIN : ------"
            textSize = 22f
            setPadding(0, 8, 0, 16)
        }
        val btnHost = Button(this).apply {
            text = "Activer le partage & Générer PIN"
            setOnClickListener {
                val pin = Random.nextInt(100000, 999999).toString()
                val localIp = getDeviceIpAddress()
                startService(Intent(this@MainActivity, SiraHostRelayService::class.java).apply {
                    putExtra("PORT", 51820)
                })
                lifecycleScope.launch {
                    val ok = UpstashClient.setPinSession(pin, localIp, 51820, "Wi-Fi / SIM")
                    if (ok) {
                        pinDisplay.text = "PIN ACTIF : $pin (IP: $localIp)"
                        Toast.makeText(this@MainActivity, "Pont SiraLink publié !", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@MainActivity, "Erreur réseau Upstash", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        val clientHeader = TextView(this).apply {
            text = "2. TÉLÉPHONE B : RECEVOIR INTERNET"
            textSize = 15f
            setPadding(0, 48, 0, 12)
        }
        val pinInput = EditText(this).apply {
            hint = "Entrez le code PIN à 6 chiffres"
        }
        val btnConnect = Button(this).apply {
            text = "Connecter le tunnel VPN SiraLink"
            setOnClickListener {
                val pin = pinInput.text.toString().trim()
                if (pin.length != 6) {
                    Toast.makeText(this@MainActivity, "Entrez un PIN à 6 chiffres", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                lifecycleScope.launch {
                    val session = UpstashClient.getPinSession(pin)
                    if (session == null) {
                        Toast.makeText(this@MainActivity, "Code PIN introuvable ou expiré", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    pendingHostIp = session.optString("ip")
                    pendingHostPort = session.optInt("port", 51820)
                    prepareAndStartVpn()
                }
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(hostHeader)
        layout.addView(pinDisplay)
        layout.addView(btnHost)
        layout.addView(clientHeader)
        layout.addView(pinInput)
        layout.addView(btnConnect)

        root.addView(layout)
        setContentView(root)
    }

    private fun prepareAndStartVpn() {
        val intent = VpnService.prepare(this)
        if (intent != null) {
            vpnPermissionLauncher.launch(intent)
        } else {
            launchVpnService(pendingHostIp, pendingHostPort)
        }
    }

    private fun launchVpnService(ip: String, port: Int) {
        val serviceIntent = Intent(this, SiraVpnService::class.java).apply {
            putExtra("HOST_IP", ip)
            putExtra("HOST_PORT", port)
        }
        startService(serviceIntent)
        Toast.makeText(this, "Tunnel VPN SiraLink actif vers $ip !", Toast.LENGTH_LONG).show()
    }

    private fun getDeviceIpAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            for (intf in interfaces) {
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr.hostAddress?.indexOf(':') == -1) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        } catch (_: Exception) {}
        return "127.0.0.1"
    }
}
