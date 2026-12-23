package erl.bilico.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import erl.bilico.data.network.BiliDns
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.Protocol
import java.net.InetAddress
import java.util.concurrent.TimeUnit

internal object AndroidBiliDns : Dns {
    @Volatile
    var enabled: Boolean = true

    private val delegate: BiliDns by lazy {
        BiliDns(
            context = AndroidPlatformBridge.requireAppContext(),
            enabledProvider = { enabled },
        )
    }

    override fun lookup(hostname: String): List<InetAddress> = delegate.lookup(hostname)
}

actual fun createPlatformHttpClient(
    block: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            dns(AndroidBiliDns)
            dispatcher(
                Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 16
                },
            )
            connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        }
    }
    block()
}

actual fun setPlatformHttpDnsEnabled(enabled: Boolean) {
    AndroidBiliDns.enabled = enabled
}

private fun checkWifiConnected(cm: ConnectivityManager?): Boolean {
    if (cm == null) return false
    return runCatching {
        val active = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(false)
}

@Composable
actual fun rememberIsWifiConnected(): Boolean {
    val context = LocalPlatformContext.current.androidContext
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var isWifi by remember(cm) { mutableStateOf(checkWifiConnected(cm)) }
    DisposableEffect(cm) {
        if (cm == null) {
            isWifi = false
            return@DisposableEffect onDispose {}
        }
        isWifi = checkWifiConnected(cm)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isWifi = checkWifiConnected(cm)
            }

            override fun onLost(network: Network) {
                isWifi = checkWifiConnected(cm)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                isWifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            }
        }
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
        }.isSuccess
        onDispose {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
    return isWifi
}
