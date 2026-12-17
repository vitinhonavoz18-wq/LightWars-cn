package com.lightwars.ar

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy

/**
 * Conexão direta entre dois celulares, sem internet (Google Nearby Connections:
 * Bluetooth + Wi-Fi Direct). Um celular hospeda (anuncia), o outro procura e conecta.
 */
class NearbyManager(context: Context, myName: String, private val listener: Listener) {

    interface Listener {
        fun onStatus(text: String)
        fun onConnected(peerName: String)
        fun onDisconnected()
        fun onMessage(message: Message)
    }

    private val client = Nearby.getConnectionsClient(context.applicationContext)
    private val myName = Message.sanitize(myName)
    private val strategy = Strategy.P2P_POINT_TO_POINT
    private val res = context.applicationContext.resources

    private var endpointId: String? = null
    private var pendingPeerName = ""
    private var requesting = false
    private var role: Role? = null

    private enum class Role { HOST, JOIN }

    val isConnected: Boolean get() = endpointId != null

    fun host() {
        role = Role.HOST
        val options = AdvertisingOptions.Builder().setStrategy(strategy).build()
        client.startAdvertising(myName, SERVICE_ID, lifecycle, options)
            .addOnSuccessListener { listener.onStatus(res.getString(R.string.status_hosting)) }
            .addOnFailureListener { fail(it) }
    }

    fun join() {
        role = Role.JOIN
        val options = DiscoveryOptions.Builder().setStrategy(strategy).build()
        client.startDiscovery(SERVICE_ID, discovery, options)
            .addOnSuccessListener { listener.onStatus(res.getString(R.string.status_searching)) }
            .addOnFailureListener { fail(it) }
    }

    fun send(message: Message) {
        val id = endpointId ?: return
        client.sendPayload(id, Payload.fromBytes(message.encode().toByteArray(Charsets.UTF_8)))
    }

    fun stop() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        endpointId = null
    }

    private fun fail(e: Exception) {
        Log.w(TAG, "Nearby error", e)
        listener.onStatus(res.getString(R.string.status_error, e.message ?: "?"))
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(id: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId != SERVICE_ID || endpointId != null || requesting) return
            requesting = true
            listener.onStatus(res.getString(R.string.status_found, info.endpointName))
            client.requestConnection(myName, id, lifecycle)
                .addOnFailureListener {
                    requesting = false
                    fail(it)
                }
        }

        override fun onEndpointLost(id: String) {}
    }

    private val lifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(id: String, info: ConnectionInfo) {
            if (endpointId != null) {
                client.rejectConnection(id) // Partida 1v1: recusa um terceiro aparelho.
                return
            }
            pendingPeerName = info.endpointName
            client.acceptConnection(id, payloads)
        }

        override fun onConnectionResult(id: String, result: ConnectionResolution) {
            requesting = false
            if (result.status.isSuccess) {
                endpointId = id
                client.stopAdvertising()
                client.stopDiscovery()
                listener.onConnected(pendingPeerName)
            } else {
                listener.onStatus(res.getString(R.string.status_retry))
            }
        }

        override fun onDisconnected(id: String) {
            if (id != endpointId) return
            endpointId = null
            listener.onDisconnected()
        }
    }

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(id: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            Message.decode(String(bytes, Charsets.UTF_8))?.let(listener::onMessage)
        }

        override fun onPayloadTransferUpdate(id: String, update: PayloadTransferUpdate) {}
    }

    companion object {
        private const val TAG = "NearbyManager"
        private const val SERVICE_ID = "com.lightwars.ar.LOCAL"
    }
}
