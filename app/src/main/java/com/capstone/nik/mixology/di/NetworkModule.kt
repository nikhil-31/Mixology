package com.capstone.nik.mixology.di

import android.content.Context
import com.capstone.nik.mixology.BuildConfig
import com.capstone.nik.mixology.Network.AccountService
import com.capstone.nik.mixology.Network.AuthService
import com.capstone.nik.mixology.Network.BillingService
import com.capstone.nik.mixology.Network.RatingService
import com.capstone.nik.mixology.Network.RecipeService
import com.capstone.nik.mixology.Network.BarService
import com.capstone.nik.mixology.Network.SavedService
import com.capstone.nik.mixology.Network.ShoppingService
import com.capstone.nik.mixology.Network.ShoppingTripService
import com.capstone.nik.mixology.Network.ChatService
import com.capstone.nik.mixology.Network.CocktailService
import com.capstone.nik.mixology.Network.CocktailURLs
import com.capstone.nik.mixology.Network.NetworkMonitor
import com.capstone.nik.mixology.Network.ReachabilityInterceptor
import com.capstone.nik.mixology.Network.SessionAuthInterceptor
import com.capstone.nik.mixology.Network.TokenRefresher
import com.capstone.nik.mixology.data.SessionStore
import com.google.gson.Gson
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** The client the others are built from; nothing outside this module asks for it. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val CACHE_SIZE_BYTES = 10L * 1024 * 1024
    private const val TIMEOUT_SECONDS = 15L
    private const val CHAT_READ_TIMEOUT_MINUTES = 3L

    /**
     * The timeouts and connection pool every client starts from. The others are derived from
     * it with newBuilder(), so calls to the same host reuse one set of connections.
     */
    @Provides
    @Singleton
    @BaseClient
    fun provideBaseClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        @ApplicationContext context: Context,
        @BaseClient base: OkHttpClient,
        networkMonitor: NetworkMonitor,
    ): OkHttpClient {
        val builder = base.newBuilder()
            .cache(Cache(File(context.cacheDir, "http_cache"), CACHE_SIZE_BYTES))
            .addInterceptor(ReachabilityInterceptor(networkMonitor))
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(loggingInterceptor())
        }
        return builder.build()
    }

    /** For photos on other sites: no reachability reporting, since their faults say nothing about our server. */
    @Provides
    @Singleton
    @ImageClient
    fun provideImageClient(
        @ApplicationContext context: Context,
        @BaseClient base: OkHttpClient,
    ): OkHttpClient {
        val builder = base.newBuilder()
            .cache(Cache(File(context.cacheDir, "image_http_cache"), CACHE_SIZE_BYTES))
            // Its own queue, so a screen full of photos can't hold up calls to the server.
            .dispatcher(Dispatcher())
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(loggingInterceptor())
        }
        return builder.build()
    }

    @Provides
    @Singleton
    @AuthenticatedClient
    fun provideAuthenticatedClient(
        @BaseClient base: OkHttpClient,
        sessionStore: SessionStore,
        networkMonitor: NetworkMonitor,
        refresher: TokenRefresher,
    ): OkHttpClient {
        // ChatStreamer uses this client too, so the chat stream reports reachability.
        val builder = base.newBuilder()
            .cache(null)
            // Its own queue: a call waiting here for a new token must not take up the
            // per-host slots the token refresh, on the plain client, needs to get through.
            .dispatcher(Dispatcher())
            .readTimeout(CHAT_READ_TIMEOUT_MINUTES, TimeUnit.MINUTES)
            .addInterceptor(ReachabilityInterceptor(networkMonitor))
            .addInterceptor(SessionAuthInterceptor(sessionStore, refresher))
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(loggingInterceptor())
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    /**
     * Each Retrofit takes its client lazily: the client is built when the first call is
     * made, rather than when a service is injected at startup.
     */
    @Provides
    @Singleton
    fun provideRetrofit(client: Lazy<OkHttpClient>, gson: Gson): Retrofit = retrofit(client, gson)

    @Provides
    @Singleton
    @AuthenticatedClient
    fun provideAuthenticatedRetrofit(
        @AuthenticatedClient client: Lazy<OkHttpClient>,
        gson: Gson,
    ): Retrofit = retrofit(client, gson)

    @Provides
    @Singleton
    fun provideCocktailService(retrofit: Retrofit): CocktailService {
        return retrofit.create(CocktailService::class.java)
    }

    @Provides
    @Singleton
    fun provideAuthService(retrofit: Retrofit): AuthService {
        return retrofit.create(AuthService::class.java)
    }

    @Provides
    @Singleton
    fun provideChatService(@AuthenticatedClient retrofit: Retrofit): ChatService {
        return retrofit.create(ChatService::class.java)
    }

    @Provides
    @Singleton
    fun provideRatingService(@AuthenticatedClient retrofit: Retrofit): RatingService {
        return retrofit.create(RatingService::class.java)
    }

    @Provides
    @Singleton
    fun provideRecipeService(@AuthenticatedClient retrofit: Retrofit): RecipeService {
        return retrofit.create(RecipeService::class.java)
    }

    @Provides
    @Singleton
    fun provideSavedService(@AuthenticatedClient retrofit: Retrofit): SavedService {
        return retrofit.create(SavedService::class.java)
    }

    @Provides
    @Singleton
    fun provideBarService(@AuthenticatedClient retrofit: Retrofit): BarService {
        return retrofit.create(BarService::class.java)
    }

    @Provides
    @Singleton
    fun provideShoppingService(@AuthenticatedClient retrofit: Retrofit): ShoppingService {
        return retrofit.create(ShoppingService::class.java)
    }

    @Provides
    @Singleton
    fun provideShoppingTripService(@AuthenticatedClient retrofit: Retrofit): ShoppingTripService {
        return retrofit.create(ShoppingTripService::class.java)
    }

    @Provides
    @Singleton
    fun provideAccountService(@AuthenticatedClient retrofit: Retrofit): AccountService {
        return retrofit.create(AccountService::class.java)
    }

    @Provides
    @Singleton
    fun provideBillingService(@AuthenticatedClient retrofit: Retrofit): BillingService {
        return retrofit.create(BillingService::class.java)
    }

    private fun retrofit(client: Lazy<OkHttpClient>, gson: Gson): Retrofit {
        return Retrofit.Builder()
            .baseUrl(CocktailURLs.BASE_URL)
            .callFactory(object : Call.Factory {
                override fun newCall(request: Request): Call = client.get().newCall(request)
            })
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    private fun loggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
    }
}
