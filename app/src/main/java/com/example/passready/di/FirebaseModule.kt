package com.example.passready.di

import com.example.passready.data.admin.AdminAuth
import com.example.passready.data.admin.FirebaseAdminAuth
import com.example.passready.data.sources.CloudPolicySource
import com.example.passready.data.sources.FirestorePolicySource
import com.example.passready.data.suggestions.CurrentUser
import com.example.passready.data.suggestions.FirebaseCurrentUser
import com.example.passready.data.suggestions.FirestoreSuggestionRepository
import com.example.passready.data.suggestions.SuggestionRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Firebase objects. They are configured from app/google-services.json by the google-services plugin. */
@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FirebaseBindingsModule {

    @Binds
    abstract fun bindAdminAuth(impl: FirebaseAdminAuth): AdminAuth

    @Binds
    abstract fun bindCloudPolicySource(impl: FirestorePolicySource): CloudPolicySource

    @Binds
    abstract fun bindCurrentUser(impl: FirebaseCurrentUser): CurrentUser

    @Binds
    abstract fun bindSuggestionRepository(impl: FirestoreSuggestionRepository): SuggestionRepository
}
