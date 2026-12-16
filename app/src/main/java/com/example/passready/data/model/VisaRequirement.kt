package com.example.passready.data.model

/** What the traveller has to do. Each category has its own colour in the UI. */
enum class VisaCategory(val label: String) {
    VisaFree("Visa-free"),
    Eta("eTA"),
    EVisa("eVisa"),
    VisaOnArrival("Visa on arrival"),
    VisaRequired("Visa required"),
    NotAdmitted("Not admitted"),
    Other("Check conditions");

    companion object {
        /**
         * The API gives eVisa and visa on arrival the same colour (blue), so we look at the
         * rule's name first and only fall back to the API colour when the name is unknown.
         */
        fun from(ruleName: String, apiColor: String?): VisaCategory {
            val name = ruleName.lowercase().trimEnd('*').trim()
            return when {
                "not admitted" in name -> NotAdmitted
                "not required" in name || "visa-free" in name || "visa free" in name ||
                    "freedom of movement" in name -> VisaFree
                "on arrival" in name -> VisaOnArrival
                "evisa" in name || "e-visa" in name -> EVisa
                name == "eta" || name.startsWith("eta ") || "esta" in name ||
                    "electronic travel" in name || "waiver" in name -> Eta
                "required" in name -> VisaRequired
                else -> when (apiColor) {
                    "green" -> VisaFree
                    "yellow" -> Eta
                    "blue" -> EVisa
                    "red" -> VisaRequired
                    else -> Other
                }
            }
        }
    }
}

data class VisaRule(
    val name: String,
    val category: VisaCategory,
    val duration: String? = null,
    val link: String? = null,
    val note: String? = null,
)

/** A different rule for some travellers, e.g. holders of a US visa. */
data class VisaException(
    val rule: VisaRule,
    val condition: String? = null,
)

/** A required pre-arrival form, such as an arrival card. Not a visa. */
data class Registration(
    val name: String,
    val link: String? = null,
    val duration: String? = null,
    val note: String? = null,
)

data class DestinationFacts(
    val continent: String? = null,
    val capital: String? = null,
    val currency: String? = null,
    val phoneCode: String? = null,
    val timezone: String? = null,
) {
    val isEmpty: Boolean
        get() = listOf(continent, capital, currency, phoneCode, timezone).all { it == null }
}

data class VisaRequirement(
    val passport: Country,
    val destination: Country,
    val primaryRule: VisaRule,
    val secondaryRule: VisaRule? = null,
    val exceptions: List<VisaException> = emptyList(),
    val registrations: List<Registration> = emptyList(),
    val passportValidity: String? = null,
    val embassyUrl: String? = null,
    val facts: DestinationFacts = DestinationFacts(),
)

/** One group of the passport overview (every destination for one passport). */
data class OverviewGroup(
    val category: VisaCategory,
    val title: String,
    val countries: List<Country>,
)
