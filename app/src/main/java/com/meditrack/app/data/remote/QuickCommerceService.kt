package com.meditrack.app.data.remote

import android.net.Uri
import com.meditrack.app.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class QuickCommerceProduct(
    val id: String,
    val name: String,
    val brand: String,
    val quantity: String,
    val available: Boolean,
    val mrp: Double?,
    val offerPrice: Double?,
    val currency: String,
    val deeplink: String,
    val platform: String
)

data class QuickCommerceSearchResult(
    val query: String,
    val platform: String,
    val products: List<QuickCommerceProduct>,
    val fallbackLinks: List<Pair<String, String>>,
    val errorNote: String? = null
)

@Singleton
class QuickCommerceService @Inject constructor() {

    companion object {
        private const val SEARCH_URL = "https://api.quickcommerceapi.com/v1/search"
        private const val DEFAULT_LAT = 12.9716
        private const val DEFAULT_LON = 77.5946
        val SUPPORTED_PLATFORMS = listOf("PharmEasy", "Tata1mg", "ApolloPharmacy", "BlinkIt", "Zepto")
    }

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(jsonParser)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
    }

    suspend fun searchMedicineToBuy(
        medicineName: String,
        dosage: String = "",
        platform: String = "PharmEasy",
        lat: Double = DEFAULT_LAT,
        lon: Double = DEFAULT_LON
    ): QuickCommerceSearchResult = withContext(Dispatchers.IO) {
        val query = listOf(medicineName.trim(), dosage.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val fallbacks = buildFallbackLinks(query)
        val apiKey = BuildConfig.QUICK_COMMERCE_API_KEY

        if (apiKey.isBlank()) {
            return@withContext QuickCommerceSearchResult(
                query = query,
                platform = platform,
                products = emptyList(),
                fallbackLinks = fallbacks,
                errorNote = "Quick Commerce API key not configured. Use direct pharmacy links below."
            )
        }

        try {
            val response = client.get(SEARCH_URL) {
                header("X-API-Key", apiKey)
                parameter("q", query)
                parameter("lat", lat)
                parameter("lon", lon)
                parameter("platform", platform)
            }
            val bodyText = response.bodyAsText()
            if (!response.status.isSuccess()) {
                return@withContext QuickCommerceSearchResult(
                    query = query,
                    platform = platform,
                    products = emptyList(),
                    fallbackLinks = fallbacks,
                    errorNote = "Live store lookup returned ${response.status.value}. Use direct pharmacy links below."
                )
            }

            val products = parseProducts(bodyText, platform, fallbacks.first().second)
            QuickCommerceSearchResult(
                query = query,
                platform = platform,
                products = products,
                fallbackLinks = fallbacks,
                errorNote = if (products.isEmpty()) {
                    "No instant listings returned on $platform. Try another platform or buy directly below."
                } else {
                    null
                }
            )
        } catch (e: Exception) {
            QuickCommerceSearchResult(
                query = query,
                platform = platform,
                products = emptyList(),
                fallbackLinks = fallbacks,
                errorNote = "Offline or store timeout (${e.localizedMessage ?: "network error"}). Use direct links below."
            )
        }
    }

    private fun parseProducts(
        bodyText: String,
        platform: String,
        fallbackUrl: String
    ): List<QuickCommerceProduct> {
        val root = runCatching { jsonParser.parseToJsonElement(bodyText).jsonObject }.getOrNull()
            ?: return emptyList()
        val dataObj = root["data"] as? JsonObject ?: root
        val array = dataObj["products"] as? JsonArray ?: return emptyList()

        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (name.isBlank()) return@mapNotNull null

            QuickCommerceProduct(
                id = obj["id"]?.jsonPrimitive?.contentOrNull ?: name,
                name = name,
                brand = obj["brand"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                quantity = obj["quantity"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                available = (obj["available"] as? JsonPrimitive)?.booleanOrNull ?: true,
                mrp = (obj["mrp"] as? JsonPrimitive)?.doubleOrNull,
                offerPrice = (obj["offer_price"] as? JsonPrimitive)?.doubleOrNull,
                currency = obj["currency"]?.jsonPrimitive?.contentOrNull?.ifBlank { "INR" } ?: "INR",
                deeplink = obj["deeplink"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    .ifBlank { fallbackUrl },
                platform = platform
            )
        }.take(8)
    }

    private fun buildFallbackLinks(query: String): List<Pair<String, String>> {
        val encoded = Uri.encode(query)
        return listOf(
            "PharmEasy" to "https://pharmeasy.in/search/all?name=$encoded",
            "Tata 1mg" to "https://www.1mg.com/search/all?name=$encoded",
            "Apollo Pharmacy" to "https://www.apollopharmacy.in/search-medicines/$encoded"
        )
    }
}
