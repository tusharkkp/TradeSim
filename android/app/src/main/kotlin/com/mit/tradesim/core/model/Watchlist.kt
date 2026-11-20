package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class WatchlistResponse(
    val symbols: List<String> = emptyList()
)

@Serializable
data class WatchlistToggleResponse(
    val symbol: String,
    val is_favorite: Boolean,
    val message: String
)

@Serializable
data class WatchlistStatusResponse(
    val symbol: String,
    val is_favorite: Boolean
)
