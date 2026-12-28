package app.yal.fit.domain

import app.yal.fit.BuildConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/** One Open Food Facts hit, already converted to the numbers the logger needs. */
data class FoodHit(
    val name: String,
    /** Energy per 100 g in kcal (converted from kJ when the label only has kJ). */
    val kcalPer100g: Int,
    /** Protein per 100 g in grams. */
    val proteinPer100g: Int,
    val barcode: String = "",
)

/**
 * Text and barcode lookup against Open Food Facts (ODbL data, no key needed).
 *
 * Full-text search lives on the legacy `/cgi/search.pl` endpoint — the v2 API
 * only does structured filters — and it is rate-limited to about
 * 10 searches/minute/IP, so both paths are strictly user-triggered: one
 * request per tap or scan, never search-as-you-type. The barcode itself is
 * decoded on-device (ML Kit); only the resulting number is ever sent.
 */
object FoodSearch {

    // Open Food Facts asks every client to identify itself; a generic
    // HttpURLConnection agent gets blocked.
    private val USER_AGENT = "YAL/${BuildConfig.VERSION_NAME} (Android; Open Food Facts food search)"

    private val json = Json { ignoreUnknownKeys = true }

    fun searchUrl(term: String): String {
        val query = URLEncoder.encode(term, "UTF-8")
        return "https://world.openfoodfacts.org/cgi/search.pl" +
            "?search_terms=$query&search_simple=1&action=process&json=1&page_size=12" +
            "&fields=code,product_name,brands,nutriments"
    }

    fun barcodeUrl(code: String): String =
        "https://world.openfoodfacts.org/api/v2/product/" + code.trim() +
            ".json?fields=code,product_name,brands,nutriments"

    /**
     * Blocking HTTP call — run this on Dispatchers.IO. Throws [IOException] on
     * network or HTTP failure so the UI can tell "no connection" apart from
     * "no results".
     */
    fun search(term: String): List<FoodHit> = parse(get(searchUrl(term)))

    /** Blocking barcode lookup. Null when Open Food Facts has no such product. */
    fun byBarcode(code: String): FoodHit? = parseProduct(get(barcodeUrl(code)))

    /** Pure parsing, kept separate so it is unit-testable without a network. */
    fun parse(text: String): List<FoodHit> {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return emptyList()
        val products = runCatching { root["products"]?.jsonArray }.getOrNull()
            ?: return emptyList()
        val hits = mutableListOf<FoodHit>()
        for (item in products) {
            val product = item as? JsonObject ?: continue
            hits += hitFromProduct(product) ?: continue
            if (hits.size >= 8) break
        }
        return hits
    }

    /** Pure parsing of one `/api/v2/product/{code}` response. */
    fun parseProduct(text: String): FoodHit? {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return null
        val status = (root["status"] as? JsonPrimitive)?.content?.toIntOrNull()
        if (status != 1) return null
        val product = root["product"] as? JsonObject ?: return null
        val hit = hitFromProduct(product) ?: return null
        // The barcode lives at the root of a product response; some payloads
        // also carry it inside the product. Prefer the root when present.
        val rootCode = (root["code"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        return if (rootCode == null) hit else hit.copy(barcode = rootCode)
    }

    private fun hitFromProduct(product: JsonObject): FoodHit? {
        val name = product.text("product_name") ?: product.text("product_name_en")
            ?: return null
        val nutriments = product["nutriments"] as? JsonObject ?: return null
        val kcal = nutriments.number("energy-kcal_100g")
            ?: nutriments.number("energy_100g")?.let { it / 4.184 }
            ?: return null
        val protein = nutriments.number("proteins_100g") ?: 0.0
        val brand = product.text("brands")
        val displayName = if (brand == null) name else "$name · $brand"
        return FoodHit(
            name = displayName.trim(),
            kcalPer100g = kcal.roundToInt().coerceIn(0, 900),
            proteinPer100g = protein.roundToInt().coerceIn(0, 100),
            barcode = product.text("code") ?: "",
        )
    }

    private fun get(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("HTTP $status")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.number(key: String): Double? =
        (this[key] as? JsonPrimitive)?.content?.toDoubleOrNull()
}
