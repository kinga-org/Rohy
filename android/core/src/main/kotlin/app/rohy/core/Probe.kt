package app.rohy.core

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** A computer whose pairing window is open, found while pairing by code. */
class ProbeResult(val host: String, val port: Int, val name: String, val publicKey: ByteArray)

/**
 * Asks one address whether a Rohy computer with an open pairing window answers there: `hello`, read
 * `welcome`, close. Consumes neither the QR token nor a code try on the computer.
 */
object Probe {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1, TimeUnit.SECONDS)
        .build()

    /** Blocking: call off the main thread. Null when nothing answers or the window is closed. */
    fun probe(host: String, port: Int, identity: Identity, timeoutMillis: Long = 1_500): ProbeResult? {
        val result = AtomicReference<ProbeResult?>()
        val done = CountDownLatch(1)
        val hello = Hello(pk = Base64Url.encode(identity.publicKey), n = Base64Url.encode(Random.bytes(RohyProtocol.NONCE_LENGTH)), name = "")
        val request = Request.Builder().url("ws://$host:$port${RohyProtocol.PATH}").build()
        val socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(json.encodeToString(Hello.serializer(), hello))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val welcome = runCatching { json.decodeFromString(Welcome.serializer(), text) }.getOrNull()
                val key = welcome?.pk?.let(Base64Url::decode)?.takeIf { it.size == 32 }
                if (welcome?.t == "welcome" && welcome.status == Welcome.PAIRING && key != null) {
                    result.set(ProbeResult(host, port, welcome.name?.takeIf { it.isNotBlank() } ?: host, key))
                }
                webSocket.close(1000, null)
                done.countDown()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = done.countDown()

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = done.countDown()
        })
        done.await(timeoutMillis, TimeUnit.MILLISECONDS)
        socket.cancel()
        return result.get()
    }
}
