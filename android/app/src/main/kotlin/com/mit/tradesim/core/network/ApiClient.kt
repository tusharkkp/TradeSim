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
}
