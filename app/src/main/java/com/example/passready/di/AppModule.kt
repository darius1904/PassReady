package com.example.passready.di

import com.example.passready.BuildConfig
import com.example.passready.data.CountryRepository
import com.example.passready.data.LocalCountryRepository
import com.example.passready.data.RemoteVisaRepository
import com.example.passready.data.VisaRepository
import com.example.passready.data.location.DeviceLocationRepository
import com.example.passready.data.location.LocationRepository
import com.example.passready.data.map.AssetWorldMapRepository
import com.example.passready.data.map.WorldMapRepository
import com.example.passready.data.sources.DefaultVisaPolicyRepository
import com.example.passready.data.sources.VisaPolicyRepository
import com.example.passready.data.remote.VisaApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Named
import javax.inject.Singleton

const val RAPIDAPI_KEY = "rapidApiKey"

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    /** From local.properties; empty when not set. */
    @Provides
    @Named(RAPIDAPI_KEY)
    fun provideApiKey(): String = BuildConfig.RAPIDAPI_KEY

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun provideOkHttpClient(@Named(RAPIDAPI_KEY) apiKey: String): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("x-rapidapi-key", apiKey)
                .header("x-rapidapi-host", VisaApi.HOST)
                .build()
            chain.proceed(request)
        }
        .build()

    @Provides
    @Singleton
    fun provideVisaApi(client: OkHttpClient, json: Json): VisaApi = Retrofit.Builder()
        .baseUrl(VisaApi.BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(VisaApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindCountryRepository(impl: LocalCountryRepository): CountryRepository

    @Binds
    abstract fun bindVisaRepository(impl: RemoteVisaRepository): VisaRepository

    @Binds
    abstract fun bindWorldMapRepository(impl: AssetWorldMapRepository): WorldMapRepository

    @Binds
    abstract fun bindLocationRepository(impl: DeviceLocationRepository): LocationRepository

    @Binds
    abstract fun bindVisaPolicyRepository(impl: DefaultVisaPolicyRepository): VisaPolicyRepository
}
