package app.yal.fit

import app.yal.fit.domain.FoodSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchTest {

    private val sample = """
        {"count":4,"products":[
          {"code":"111","product_name":"Rice","brands":"BrandA","nutriments":{"energy-kcal_100g":360,"proteins_100g":7.1}},
          {"code":"222","product_name":"Oats","nutriments":{"energy_100g":1548,"proteins_100g":13}},
          {"code":"333","nutriments":{"energy-kcal_100g":100,"proteins_100g":5}},
          {"code":"444","product_name":"Milk","nutriments":{"proteins_100g":3.3}}
        ]}
    """.trimIndent()

    @Test
    fun parsesNameBrandAndPer100g() {
        val hits = FoodSearch.parse(sample)
        // Product without a name and product without energy are both skipped.
        assertEquals(2, hits.size)
        assertEquals("Rice · BrandA", hits[0].name)
        assertEquals(360, hits[0].kcalPer100g)
        assertEquals(7, hits[0].proteinPer100g)
        assertEquals("111", hits[0].barcode)
    }

    @Test
    fun fallsBackToKilojoules() {
        val hits = FoodSearch.parse(sample)
        // 1548 kJ / 4.184 ≈ 370 kcal.
        assertEquals(370, hits[1].kcalPer100g)
        assertEquals(13, hits[1].proteinPer100g)
    }

    @Test
    fun malformedResponsesAreEmptyNotCrashes() {
        assertTrue(FoodSearch.parse("not json").isEmpty())
        assertTrue(FoodSearch.parse("{}").isEmpty())
        assertTrue(FoodSearch.parse("""{"products":[]}""").isEmpty())
    }

    @Test
    fun searchUrlIsTheTextSearchEndpointAndEncodesTheTerm() {
        val url = FoodSearch.searchUrl("peanut butter & jam")
        assertTrue(url.contains("/cgi/search.pl"))
        assertTrue(url.contains("peanut+butter"))
        assertTrue(url.contains("json=1"))
        assertTrue(url.contains("fields=code,product_name,brands,nutriments"))
    }

    @Test
    fun parsesSingleProductByBarcode() {
        val json = """{"status":1,"code":"737628064502","product":{"product_name":"Almond milk","brands":"Califia","nutriments":{"energy-kcal_100g":13,"proteins_100g":0.4}}}"""
        val hit = FoodSearch.parseProduct(json)
        assertEquals("Almond milk · Califia", hit?.name)
        assertEquals(13, hit?.kcalPer100g)
        assertEquals(0, hit?.proteinPer100g)
        assertEquals("737628064502", hit?.barcode)
        assertEquals("https://world.openfoodfacts.org/api/v2/product/3017620422003.json?fields=code,product_name,brands,nutriments",
            FoodSearch.barcodeUrl("3017620422003"))
    }

    @Test
    fun unknownBarcodeIsNullNotCrash() {
        assertNull(FoodSearch.parseProduct("""{"status":0,"code":"0000000000000","product":null}"""))
        assertNull(FoodSearch.parseProduct("garbage"))
        assertNull(FoodSearch.parseProduct("""{"status":1,"product":{"product_name":"No energy"}}"""))
    }
}
