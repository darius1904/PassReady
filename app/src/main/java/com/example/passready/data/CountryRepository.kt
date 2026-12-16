  package com.example.passready.data

import com.example.passready.data.model.Country
import javax.inject.Inject
import javax.inject.Singleton

interface CountryRepository {
    /** Countries that can be picked as a passport or a destination. */
    fun getCountries(): List<Country>
}

/** Reads the bundled list — no network and no API key needed. */
@Singleton
class LocalCountryRepository @Inject constructor() : CountryRepository {
    override fun getCountries(): List<Country> = AllCountries
}
