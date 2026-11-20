package com.mit.tradesim.core.network

import android.util.Log
import com.mit.tradesim.core.model.StockQuote
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import okhttp3.*
import java.util.concurrent.TimeUnit

class WebSocketManager(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
) {
    private val tag = "TradeSimWS"
    private var webSocket: WebSocket? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _ticksFlow = MutableSharedFlow<StockQuote>(extraBufferCapacity = 64)
    val ticksFlow: SharedFlow<StockQuote> = _ticksFlow.asSharedFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val subscribedSymbols = mutableSetOf<String>()
    private var reconnectJob: Job? = null

    fun connect() {
        if (_isConnected.value) return

        val request = Request.Builder()
            .url(NetworkConfig.wsUrl)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                Log.d(tag, "Connected to WebSocket: ${NetworkConfig.wsUrl}")
                _isConnected.value = true
                reconnectJob?.cancel()

                // Resubscribe to existing symbols
                if (subscribedSymbols.isNotEmpty()) {
                    subscribe(subscribedSymbols.toList())
                }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                try {
                    // Try to decode quote message
                    if (text.contains("\"symbol\"") && text.contains("\"price\"")) {
                        val quote = json.decodeFromString<StockQuote>(text)
                        _ticksFlow.tryEmit(quote)
                    }
                } catch (e: Exception) {
                    Log.d(tag, "Non-quote WS message received: $text")
                }
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(1000, null)
                _isConnected.value = false
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                _isConnected.value = false
                scheduleReconnect()
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                Log.w(tag, "WebSocket failure: ${t.message}")
                _isConnected.value = false
                scheduleReconnect()
            }
        })
    }

    fun subscribe(symbols: List<String>) {
        subscribedSymbols.addAll(symbols.map { it.uppercase() })
        val symbolsArray = symbols.joinToString(separator = "\", \"", prefix = "[\"", postfix = "\"]")
        val payload = """{"action": "subscribe", "symbols": $symbolsArray}"""
        webSocket?.send(payload)
    }

    fun disconnect() {
        reconnectJob?.cancel()
        webSocket?.close(1000, "App closed")
        webSocket = null
        _isConnected.value = false
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(3000)
            Log.d(tag, "Attempting WebSocket reconnect...")
            connect()
        }
    }
}
