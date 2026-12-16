package com.example.passready.data.model

import kotlinx.serialization.Serializable

/** A country the visa API knows about. [code] is the ISO 3166-1 alpha-2 code (e.g. "RO"). */
@Serializable
data class Country(
    val code: String,
    val name: String,
) {
    /** Flag emoji built from the two regional-indicator letters of the ISO code. */
    val flag: String
        get() = code.uppercase()
            .filter { it in 'A'..'Z' }
            .map { Character.toChars(0x1F1E6 + (it - 'A')).concatToString() }
            .joinToString("")
}
