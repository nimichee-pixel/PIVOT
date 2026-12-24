package com.example.data.remote

import android.net.Uri
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class NominatimAddressResult(
    @Json(name = "display_name") val displayName: String = "",
    @Json(name = "lat") val lat: String = "",
    @Json(name = "lon") val lon: String = "",
    @Json(name = "address") val address: NominatimAddressDetails? = null
)

@JsonClass(generateAdapter = true)
data class NominatimAddressDetails(
    @Json(name = "house_number") val houseNumber: String? = null,
    @Json(name = "road") val road: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "town") val town: String? = null,
    @Json(name = "village") val village: String? = null,
    @Json(name = "state") val state: String? = null,
    @Json(name = "postcode") val postcode: String? = null
)

@JsonClass(generateAdapter = true)
data class ResoOdataResponse(
    @Json(name = "value") val value: List<ResoPropertyRecord>? = null
)

@JsonClass(generateAdapter = true)
data class ResoPropertyRecord(
    @Json(name = "ListingId") val listingId: String? = null,
    @Json(name = "UnparsedAddress") val unparsedAddress: String? = null,
    @Json(name = "City") val city: String? = null,
    @Json(name = "StateOrProvince") val stateOrProvince: String? = null,
    @Json(name = "PostalCode") val postalCode: String? = null,
    @Json(name = "ListPrice") val listPrice: Double? = null,
    @Json(name = "LivingArea") val livingArea: Double? = null,
    @Json(name = "BedroomsTotal") val bedroomsTotal: Double? = null,
    @Json(name = "BathroomsTotalInteger") val bathroomsTotal: Double? = null,
    @Json(name = "YearBuilt") val yearBuilt: Int? = null,
    @Json(name = "LotSizeSquareFeet") val lotSizeSqft: Double? = null,
    @Json(name = "DaysOnMarket") val daysOnMarket: Int? = null
)

data class MlsPullResult(
    val mlsNumber: String,
    val sourceLabel: String,
    val streetAddress: String,
    val cityStateZip: String,
    val listPrice: Double,
    val sqft: Long,
    val beds: Double,
    val baths: Double,
    val yearBuilt: Long,
    val lotSqft: Long,
    val daysOnMarket: Long
)

@JsonClass(generateAdapter = true)
data class ResoMemberOdataResponse(
    @Json(name = "value") val value: List<ResoMemberRecord>? = null
)

@JsonClass(generateAdapter = true)
data class ResoMemberRecord(
    @Json(name = "MemberMlsId") val memberMlsId: String? = null,
    @Json(name = "MemberFirstName") val firstName: String? = null,
    @Json(name = "MemberLastName") val lastName: String? = null,
    @Json(name = "OfficeName") val officeName: String? = null,
    @Json(name = "MemberDirectPhone") val directPhone: String? = null,
    @Json(name = "MemberPreferredPhone") val preferredPhone: String? = null,
    @Json(name = "MemberEmail") val email: String? = null,
    @Json(name = "MemberAddress1") val address1: String? = null,
    @Json(name = "MemberCity") val city: String? = null,
    @Json(name = "MemberStateOrProvince") val stateOrProvince: String? = null,
    @Json(name = "MemberPostalCode") val postalCode: String? = null
)

data class MlsMemberPullResult(
    val mlsId: String,
    val firstName: String,
    val lastName: String,
    val brokerage: String,
    val phone: String,
    val email: String,
    val address: String
)

interface PropertyNetworkApi {
    @GET("search")
    suspend fun searchAddress(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("limit") limit: Int = 5
    ): List<NominatimAddressResult>

    @GET
    suspend fun fetchResoProperty(
        @Url fullUrl: String,
        @Header("Authorization") bearerAuth: String
    ): ResoOdataResponse

    @GET
    suspend fun fetchResoMember(
        @Url fullUrl: String,
        @Header("Authorization") bearerAuth: String
    ): ResoMemberOdataResponse
}

class MlsAndAddressClient {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "PIVOTAndroid/1.0")
                .build()
            chain.proceed(req)
        }
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val api: PropertyNetworkApi = Retrofit.Builder()
        .baseUrl("https://nominatim.openstreetmap.org/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(PropertyNetworkApi::class.java)

    suspend fun lookupAddress(query: String): Result<List<NominatimAddressResult>> = runCatching {
        require(query.isNotBlank()) { "Enter a street address or city to look up." }
        api.searchAddress(query.trim())
    }

    /**
     * Connects to a real RESO Web API (OData v4) MLS feed when the user supplies
     * their brokerage/MLS endpoint URL and Bearer access token.
     */
    suspend fun pullFromResoMls(
        endpointBaseUrl: String,
        bearerToken: String,
        mlsNumber: String
    ): Result<MlsPullResult> = runCatching {
        val cleanBase = endpointBaseUrl.trim().trimEnd('/')
        val cleanMls = mlsNumber.trim()
        require(cleanBase.startsWith("https://")) { "RESO MLS endpoint must start with https://" }
        require(bearerToken.isNotBlank()) { "Enter your RESO MLS Bearer token." }
        require(cleanMls.isNotBlank()) { "Enter an MLS Listing ID." }

        val odataMls = cleanMls.replace("'", "''")
        val encodedFilter = Uri.encode("ListingId eq '$odataMls'")
        val url = "$cleanBase/Property?\$filter=$encodedFilter&\$top=1"
        val authHeader = if (bearerToken.startsWith("Bearer ", ignoreCase = true)) {
            bearerToken.trim()
        } else {
            "Bearer ${bearerToken.trim()}"
        }

        val response = api.fetchResoProperty(url, authHeader)
        val record = response.value?.firstOrNull()
            ?: error("No MLS listing found for ID $cleanMls")

        val cityStateZip = listOfNotNull(
            record.city?.takeIf { it.isNotBlank() },
            listOfNotNull(
                record.stateOrProvince?.takeIf { it.isNotBlank() },
                record.postalCode?.takeIf { it.isNotBlank() }
            ).joinToString(" ").takeIf { it.isNotBlank() }
        ).joinToString(", ")

        MlsPullResult(
            mlsNumber = record.listingId ?: cleanMls,
            sourceLabel = "RESO Web API",
            streetAddress = record.unparsedAddress.orEmpty(),
            cityStateZip = cityStateZip,
            listPrice = record.listPrice ?: 0.0,
            sqft = (record.livingArea ?: 0.0).toLong(),
            beds = record.bedroomsTotal ?: 0.0,
            baths = record.bathroomsTotal ?: 0.0,
            yearBuilt = (record.yearBuilt ?: 0).toLong(),
            lotSqft = (record.lotSizeSqft ?: 0.0).toLong(),
            daysOnMarket = (record.daysOnMarket ?: 0).toLong()
        )
    }

    suspend fun lookupMemberFromResoMls(
        endpointBaseUrl: String,
        bearerToken: String,
        memberMlsId: String
    ): Result<MlsMemberPullResult> = runCatching {
        val cleanBase = endpointBaseUrl.trim().trimEnd('/')
        val cleanId = memberMlsId.trim()
        require(cleanBase.startsWith("https://")) { "RESO MLS endpoint must start with https://" }
        require(bearerToken.isNotBlank()) { "Load MLS API credentials first to auto-fill from MLS." }
        require(cleanId.isNotBlank()) { "Enter your MLS ID #." }

        val odataId = cleanId.replace("'", "''")
        val encodedFilter = Uri.encode("MemberMlsId eq '$odataId'")
        val url = "$cleanBase/Member?\$filter=$encodedFilter&\$top=1"
        val authHeader = if (bearerToken.startsWith("Bearer ", ignoreCase = true)) {
            bearerToken.trim()
        } else {
            "Bearer ${bearerToken.trim()}"
        }
        val response = api.fetchResoMember(url, authHeader)
        val record = response.value?.firstOrNull()
            ?: error("No MLS member record found for ID $cleanId. Please enter your details manually.")
        val address = listOfNotNull(
            record.address1?.takeIf { it.isNotBlank() },
            record.city?.takeIf { it.isNotBlank() },
            listOfNotNull(
                record.stateOrProvince?.takeIf { it.isNotBlank() },
                record.postalCode?.takeIf { it.isNotBlank() }
            ).joinToString(" ").takeIf { it.isNotBlank() }
        ).joinToString(", ")
        MlsMemberPullResult(
            mlsId = record.memberMlsId ?: cleanId,
            firstName = record.firstName.orEmpty(),
            lastName = record.lastName.orEmpty(),
            brokerage = record.officeName.orEmpty(),
            phone = record.preferredPhone.orEmpty().ifBlank { record.directPhone.orEmpty() },
            email = record.email.orEmpty(),
            address = address
        )
    }

    fun buildExternalListingUrl(portal: String, addressOrMls: String): String {
        val q = Uri.encode(addressOrMls.trim())
        return when (portal.uppercase()) {
            "ZILLOW" -> "https://www.zillow.com/homes/${q}_rb/"
            "REDFIN" -> "https://www.redfin.com/search#query=$q"
            "REALTOR" -> "https://www.realtor.com/realestateandhomes-search?search=$q"
            else -> "https://www.google.com/search?q=MLS+$q"
        }
    }
}
