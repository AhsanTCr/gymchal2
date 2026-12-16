package com.example.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

internal enum class NetworkAssessment {
    VALIDATED_ONLINE,
    UNVALIDATED_USABLE,
    DISCONNECTED
}

internal data class CapabilitySnapshot(
    val hasInternet: Boolean,
    val isValidated: Boolean,
    val isNotSuspended: Boolean,
    val isCaptivePortal: Boolean,
    val hasUsableTransport: Boolean
)

object NetworkConnectivityHelper {
    private const val OFFLINE_DEBOUNCE_MS = 1500L
    private const val PROBE_TIMEOUT_MS = 1200

    private val recheckTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    @Volatile
    private var lastVerifiedReachableMs: Long = 0L

    @Volatile
    private var lastProbeFailedMs: Long = 0L

    fun requestRecheck() {
        lastProbeFailedMs = 0L
        recheckTrigger.tryEmit(Unit)
    }

    internal fun evaluateCapabilities(snapshot: CapabilitySnapshot?): NetworkAssessment {
        if (snapshot == null || !snapshot.hasInternet || !snapshot.isNotSuspended) {
            return NetworkAssessment.DISCONNECTED
        }
        if (snapshot.isCaptivePortal && !snapshot.isValidated) {
            return NetworkAssessment.DISCONNECTED
        }
        if (snapshot.isValidated) {
            return NetworkAssessment.VALIDATED_ONLINE
        }
        return if (snapshot.hasUsableTransport) {
            NetworkAssessment.UNVALIDATED_USABLE
        } else {
            NetworkAssessment.DISCONNECTED
        }
    }

    private fun toSnapshot(caps: NetworkCapabilities?): CapabilitySnapshot? {
        caps ?: return null
        val notSuspended = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
        } else {
            true
        }
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

        return CapabilitySnapshot(
            hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            isNotSuspended = notSuspended,
            isCaptivePortal = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
            hasUsableTransport = hasTransport
        )
    }

    @Suppress("DEPRECATION")
    private fun assessBestActiveNetwork(
        cm: ConnectivityManager,
        hintNetwork: Network? = null,
        hintCapabilities: NetworkCapabilities? = null
    ): NetworkAssessment {
        var best = NetworkAssessment.DISCONNECTED

        fun consider(assessment: NetworkAssessment) {
            when (assessment) {
                NetworkAssessment.VALIDATED_ONLINE -> best = NetworkAssessment.VALIDATED_ONLINE
                NetworkAssessment.UNVALIDATED_USABLE -> {
                    if (best == NetworkAssessment.DISCONNECTED) {
                        best = NetworkAssessment.UNVALIDATED_USABLE
                    }
                }
                NetworkAssessment.DISCONNECTED -> Unit
            }
        }

        if (hintCapabilities != null) {
            consider(evaluateCapabilities(toSnapshot(hintCapabilities)))
        } else if (hintNetwork != null) {
            consider(evaluateCapabilities(toSnapshot(runCatching { cm.getNetworkCapabilities(hintNetwork) }.getOrNull())))
        }

        val active = runCatching { cm.activeNetwork }.getOrNull()
        if (active != null) {
            consider(evaluateCapabilities(toSnapshot(runCatching { cm.getNetworkCapabilities(active) }.getOrNull())))
        }

        if (best == NetworkAssessment.DISCONNECTED) {
            val allNetworks = runCatching { cm.allNetworks }.getOrNull().orEmpty()
            for (net in allNetworks) {
                val snap = toSnapshot(runCatching { cm.getNetworkCapabilities(net) }.getOrNull())
                consider(evaluateCapabilities(snap))
                if (best == NetworkAssessment.VALIDATED_ONLINE) break
            }
        }
        return best
    }

    fun isConnectedToInternet(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            when (assessBestActiveNetwork(cm)) {
                NetworkAssessment.VALIDATED_ONLINE -> {
                    lastVerifiedReachableMs = System.currentTimeMillis()
                    lastProbeFailedMs = 0L
                    true
                }
                NetworkAssessment.UNVALIDATED_USABLE -> {
                    // Treat usable non-captive active transport as online unless a probe just failed
                    val now = System.currentTimeMillis()
                    val probeRecentlyFailed = lastProbeFailedMs > 0L && (now - lastProbeFailedMs) < 12_000L
                    !probeRecentlyFailed
                }
                NetworkAssessment.DISCONNECTED -> false
            }
        }.getOrDefault(false)
    }

    suspend fun verifyOnlineNow(context: Context): Boolean {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        return when (assessBestActiveNetwork(cm)) {
            NetworkAssessment.VALIDATED_ONLINE -> {
                lastVerifiedReachableMs = System.currentTimeMillis()
                lastProbeFailedMs = 0L
                true
            }
            NetworkAssessment.UNVALIDATED_USABLE -> {
                val reachable = probeInternetReachable()
                val now = System.currentTimeMillis()
                if (reachable) {
                    lastVerifiedReachableMs = now
                    lastProbeFailedMs = 0L
                } else {
                    lastProbeFailedMs = now
                }
                reachable
            }
            NetworkAssessment.DISCONNECTED -> false
        }
    }

    private suspend fun probeInternetReachable(): Boolean = withContext(Dispatchers.IO) {
        val targets = listOf("1.1.1.1" to 443, "8.8.8.8" to 443)
        for ((host, port) in targets) {
            val ok = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), PROBE_TIMEOUT_MS)
                    true
                }
            }.getOrDefault(false)
            if (ok) return@withContext true
        }
        false
    }

    fun observeIsOnline(context: Context): Flow<Boolean> = callbackFlow {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        trySend(isConnectedToInternet(appContext))

        if (cm == null) {
            close()
            return@callbackFlow
        }

        var offlineDebounceJob: Job? = null
        var probeJob: Job? = null

        fun emitOnlineImmediate() {
            offlineDebounceJob?.cancel()
            probeJob?.cancel()
            lastVerifiedReachableMs = System.currentTimeMillis()
            lastProbeFailedMs = 0L
            trySend(true)
        }

        fun scheduleOfflineIfUnrecovered() {
            if (offlineDebounceJob?.isActive == true) return
            offlineDebounceJob = launch {
                delay(OFFLINE_DEBOUNCE_MS)
                val rechecked = assessBestActiveNetwork(cm)
                when (rechecked) {
                    NetworkAssessment.VALIDATED_ONLINE -> emitOnlineImmediate()
                    NetworkAssessment.UNVALIDATED_USABLE -> {
                        if (probeInternetReachable()) {
                            emitOnlineImmediate()
                        } else {
                            lastProbeFailedMs = System.currentTimeMillis()
                            trySend(false)
                        }
                    }
                    NetworkAssessment.DISCONNECTED -> trySend(false)
                }
            }
        }

        fun evaluateAndDispatch(
            hintNetwork: Network? = null,
            hintCapabilities: NetworkCapabilities? = null
        ) {
            when (assessBestActiveNetwork(cm, hintNetwork, hintCapabilities)) {
                NetworkAssessment.VALIDATED_ONLINE -> emitOnlineImmediate()
                NetworkAssessment.UNVALIDATED_USABLE -> {
                    offlineDebounceJob?.cancel()
                    probeJob?.cancel()
                    probeJob = launch {
                        val reachable = probeInternetReachable()
                        if (reachable) {
                            lastVerifiedReachableMs = System.currentTimeMillis()
                            lastProbeFailedMs = 0L
                            trySend(true)
                        } else {
                            // Re-check capabilities once more in case validation just settled
                            if (assessBestActiveNetwork(cm) == NetworkAssessment.VALIDATED_ONLINE) {
                                emitOnlineImmediate()
                            } else {
                                lastProbeFailedMs = System.currentTimeMillis()
                                scheduleOfflineIfUnrecovered()
                            }
                        }
                    }
                }
                NetworkAssessment.DISCONNECTED -> {
                    probeJob?.cancel()
                    scheduleOfflineIfUnrecovered()
                }
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                evaluateAndDispatch(hintNetwork = network)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                evaluateAndDispatch(hintNetwork = network, hintCapabilities = networkCapabilities)
            }

            override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                if (blocked) {
                    scheduleOfflineIfUnrecovered()
                } else {
                    evaluateAndDispatch(hintNetwork = network)
                }
            }

            override fun onLost(network: Network) {
                evaluateAndDispatch()
            }

            override fun onUnavailable() {
                evaluateAndDispatch()
            }
        }

        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
        }.isSuccess

        // Perform initial active probe if initial state is unvalidated
        evaluateAndDispatch()

        val recheckCollector = launch {
            recheckTrigger.collect {
                evaluateAndDispatch()
            }
        }

        awaitClose {
            offlineDebounceJob?.cancel()
            probeJob?.cancel()
            recheckCollector.cancel()
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }.distinctUntilChanged()
}
