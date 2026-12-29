package com.android.consumely.data.remote.openfoodfacts

import com.android.consumely.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object ProductRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Consumely/${BuildConfig.VERSION_NAME} (Android)")
                .build()
            chain.proceed(request)
        }
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://world.openfoodfacts.org/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val api = retrofit.create(OpenFoodFactsApi::class.java)

    /**
     * Fetches the product name for a barcode. Returns Result.success(null) when the barcode is
     * not present in Open Food Facts, and Result.failure on network/HTTP errors.
     */
    suspend fun fetchProductName(barcode: String): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.getProductByBarcode(barcode)
            when {
                response.isSuccessful -> {
                    val body = response.body()
                    val product = body?.product
                    if (body?.status == 1 && product != null) {
                        val name = product.productNameDe?.takeIf { it.isNotBlank() }
                            ?: product.productNameEn?.takeIf { it.isNotBlank() }
                            ?: product.productName?.takeIf { it.isNotBlank() }
                        val brand = product.brands?.takeIf { it.isNotBlank() }
                        if (name != null) {
                            if (brand != null && !name.startsWith(brand, ignoreCase = true)) {
                                "$brand $name"
                            } else {
                                name
                            }
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                }
                response.code() == 404 -> null
                else -> error("OpenFoodFacts request failed: ${response.code()}")
            }
        }
    }
}
