package com.mit.tradesim.core.network

import com.mit.tradesim.core.model.Order
import com.mit.tradesim.core.model.Portfolio
import com.mit.tradesim.core.model.StockQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class StockSearchResultItem(
    val symbol: String,
    val description: String,
    val type: String = "Common Stock"
)

@Serializable
data class StockSearchResponsePayload(
    val query: String,
    val results: List<StockSearchResultItem> = emptyList()
)

class ApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
) {
    private val authHeader: String get() = com.mit.tradesim.core.auth.AuthManager.getAuthHeader()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun checkHealth(): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/health")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getPortfolio(): Result<Portfolio> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/portfolio")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val portfolio = json.decodeFromString<Portfolio>(body)
                Result.success(portfolio)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPortfolioHistory(timeframe: String = "1D"): Result<List<com.mit.tradesim.core.model.PortfolioHistoryPoint>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/portfolio/history?timeframe=${timeframe.uppercase()}")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val res = json.decodeFromString<com.mit.tradesim.core.model.PortfolioHistoryResponse>(body)
                Result.success(res.points)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getQuote(symbol: String): Result<StockQuote> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/market/quote/${symbol.uppercase()}")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val quote = json.decodeFromString<StockQuote>(body)
                Result.success(quote)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchStocks(query: String): Result<List<StockSearchResultItem>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/market/search?q=${query.trim()}")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val searchResp = json.decodeFromString<StockSearchResponsePayload>(body)
                Result.success(searchResp.results)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        symbol: String,
        side: String,
        orderType: String = "MARKET",
        quantity: Double,
        targetPrice: Double? = null
    ): Result<Order> = withContext(Dispatchers.IO) {
        try {
            val targetPriceJson = if (targetPrice != null) """, "target_price": $targetPrice""" else ""
            val payload = """
                {
                    "symbol": "${symbol.uppercase()}",
                    "side": "${side.uppercase()}",
                    "order_type": "${orderType.uppercase()}",
                    "quantity": $quantity$targetPriceJson
                }
            """.trimIndent()

            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/orders")
                .header("Authorization", authHeader)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                if (!response.isSuccessful) {
                    return@use Result.failure(IOException("Order Failed: $body"))
                }
                val order = json.decodeFromString<Order>(body)
                Result.success(order)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(orderId: String): Result<Order> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/orders/$orderId")
                .header("Authorization", authHeader)
                .delete()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                if (!response.isSuccessful) return@use Result.failure(IOException("Cancel Failed: $body"))
                val order = json.decodeFromString<Order>(body)
                Result.success(order)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getOrders(): Result<List<Order>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/orders")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val orders = json.decodeFromString<List<Order>>(body)
                Result.success(orders)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCandles(symbol: String, timeframe: String = "1D"): Result<List<com.mit.tradesim.core.model.CandleItem>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/market/candles/${symbol.uppercase()}?timeframe=${timeframe.uppercase()}")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val candlesResp = json.decodeFromString<com.mit.tradesim.core.model.CandlesResponse>(body)
                Result.success(candlesResp.candles)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetAccount(): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/auth/reset-account")
                .header("Authorization", authHeader)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Watchlist API
    suspend fun getWatchlist(): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/watchlist")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val res = json.decodeFromString<com.mit.tradesim.core.model.WatchlistResponse>(body)
                Result.success(res.symbols)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleWatchlist(symbol: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/watchlist/${symbol.uppercase()}")
                .header("Authorization", authHeader)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val res = json.decodeFromString<com.mit.tradesim.core.model.WatchlistToggleResponse>(body)
                Result.success(res.is_favorite)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkWatchlist(symbol: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/watchlist/check/${symbol.uppercase()}")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val res = json.decodeFromString<com.mit.tradesim.core.model.WatchlistStatusResponse>(body)
                Result.success(res.is_favorite)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Screener API
    suspend fun getScreener(category: String = "ALL"): Result<List<StockQuote>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/market/screener?category=${category.uppercase()}")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val quotes = json.decodeFromString<List<StockQuote>>(body)
                Result.success(quotes)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Price Alerts API
    suspend fun getAlerts(): Result<List<com.mit.tradesim.core.model.PriceAlert>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/alerts")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val alerts = json.decodeFromString<List<com.mit.tradesim.core.model.PriceAlert>>(body)
                Result.success(alerts)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createAlert(symbol: String, targetPrice: Double, condition: String = "ABOVE"): Result<com.mit.tradesim.core.model.PriceAlert> = withContext(Dispatchers.IO) {
        try {
            val payload = """
                {
                    "symbol": "${symbol.uppercase()}",
                    "target_price": $targetPrice,
                    "condition": "${condition.uppercase()}"
                }
            """.trimIndent()
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/alerts")
                .header("Authorization", authHeader)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val alert = json.decodeFromString<com.mit.tradesim.core.model.PriceAlert>(body)
                Result.success(alert)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(alertId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/alerts/$alertId")
                .header("Authorization", authHeader)
                .delete()
                .build()
            client.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Notifications API
    suspend fun getNotifications(): Result<com.mit.tradesim.core.model.NotificationListResponse> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/notifications")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val body = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val res = json.decodeFromString<com.mit.tradesim.core.model.NotificationListResponse>(body)
                Result.success(res)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markNotificationAsRead(notificationId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/notifications/$notificationId/read")
                .header("Authorization", authHeader)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsAsRead(): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/notifications/read-all")
                .header("Authorization", authHeader)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                Result.success(response.isSuccessful)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendAIChat(requestPayload: com.mit.tradesim.core.model.AIChatRequest): Result<com.mit.tradesim.core.model.AIChatResponse> = withContext(Dispatchers.IO) {
        try {
            val bodyStr = json.encodeToString(com.mit.tradesim.core.model.AIChatRequest.serializer(), requestPayload)
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/ai/chat")
                .header("Authorization", authHeader)
                .post(bodyStr.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val resBody = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val aiResponse = json.decodeFromString<com.mit.tradesim.core.model.AIChatResponse>(resBody)
                Result.success(aiResponse)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAIStockAnalysis(symbol: String): Result<com.mit.tradesim.core.model.TradeSetup> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${NetworkConfig.baseUrl}/api/v1/ai/analyze/${symbol.uppercase()}")
                .header("Authorization", authHeader)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.failure(IOException("HTTP ${response.code}"))
                val resBody = response.body?.string() ?: return@use Result.failure(IOException("Empty body"))
                val setup = json.decodeFromString<com.mit.tradesim.core.model.TradeSetup>(resBody)
                Result.success(setup)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

