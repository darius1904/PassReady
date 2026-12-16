package com.example.passready.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Travel Buddy "Visa Requirement" API on RapidAPI.
 * Docs: https://travel-buddy.ai/api/agents.md
 * Auth headers are added by the OkHttp interceptor in NetworkModule.
 */
interface VisaApi {

    /** Rules, registrations and destination facts for one passport → destination pair. */
    @POST("v2/visa/check")
    suspend fun checkVisa(@Body body: VisaCheckRequest): VisaCheckResponse

    /** One colour per destination for a passport. */
    @POST("v2/visa/map")
    suspend fun visaMap(@Body body: VisaMapRequest): VisaMapResponse

    companion object {
        const val HOST = "visa-requirement.p.rapidapi.com"
        const val BASE_URL = "https://$HOST/"
    }
}

// ---------- Requests ----------

@Serializable
data class VisaCheckRequest(val passport: String, val destination: String)

@Serializable
data class VisaMapRequest(val passport: String)

// ---------- /v2/visa/check ----------
// The API leaves out fields that have no value, so almost everything is nullable.

/** Note: an unknown pair comes back as HTTP 200 with `error = true` and a `message`. */
@Serializable
data class VisaCheckResponse(
    val data: VisaCheckData? = null,
    val error: Boolean = false,
    val message: String? = null,
)

@Serializable
data class VisaCheckData(
    val passport: PassportDto,
    val destination: DestinationDto,
    @SerialName("mandatory_registrations") val mandatoryRegistrations: List<RegistrationDto> = emptyList(),
    @SerialName("visa_rules") val visaRules: VisaRulesDto,
)

@Serializable
data class PassportDto(
    val code: String,
    val name: String? = null,
)

@Serializable
data class DestinationDto(
    val code: String,
    val name: String? = null,
    val continent: String? = null,
    val capital: String? = null,
    @SerialName("currency_code") val currencyCode: String? = null,
    val currency: String? = null,
    @SerialName("passport_validity") val passportValidity: String? = null,
    @SerialName("phone_code") val phoneCode: String? = null,
    val timezone: String? = null,
    @SerialName("embassy_url") val embassyUrl: String? = null,
)

@Serializable
data class RegistrationDto(
    val name: String,
    val duration: String? = null,
    val link: String? = null,
    val comment: String? = null,
    val note: String? = null,
)

@Serializable
data class VisaRulesDto(
    @SerialName("primary_rule") val primaryRule: RuleDto,
    @SerialName("secondary_rule") val secondaryRule: RuleDto? = null,
    @SerialName("exception_rules") val exceptionRules: List<ExceptionRuleDto> = emptyList(),
)

@Serializable
data class RuleDto(
    val name: String,
    val duration: String? = null,
    val color: String? = null,
    val link: String? = null,
    val comment: String? = null,
    val note: String? = null,
)

@Serializable
data class ExceptionRuleDto(
    val name: String,
    @SerialName("exception_type_name") val exceptionTypeName: String? = null,
    val duration: String? = null,
    val color: String? = null,
    val link: String? = null,
    val note: String? = null,
)

// ---------- /v2/visa/map ----------

@Serializable
data class VisaMapResponse(
    val data: VisaMapData? = null,
    val error: Boolean = false,
    val message: String? = null,
)

/** colors: "green" -> "AE,AG,AL", ... (comma-separated ISO codes). */
@Serializable
data class VisaMapData(
    val passport: String,
    val colors: Map<String, String> = emptyMap(),
)
