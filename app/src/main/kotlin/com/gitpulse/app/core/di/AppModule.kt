package com.gitpulse.app.core.di

import android.content.Context
import androidx.room.Room
import com.gitpulse.app.BuildConfig
import com.gitpulse.app.core.auth.AuthTokenStore
import com.gitpulse.app.core.database.AiSummaryDao
import com.gitpulse.app.core.database.GitPulseDatabase
import com.gitpulse.app.core.database.ReadRepoDao
import com.gitpulse.app.core.database.RepoDetailDao
import com.gitpulse.app.core.database.StarSnapshotDao
import com.gitpulse.app.core.database.TrendingDao
import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.core.network.GitHubAuthService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(tokenStore: AuthTokenStore): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val req = if (original.url.host == "api.github.com") {
                    val builder = original.newBuilder()
                        .header("X-GitHub-Api-Version", "2022-11-28")
                    if (original.header("Accept") == null) {
                        builder.header("Accept", "application/vnd.github+json")
                    }
                    val token = tokenStore.getTokenBlocking()
                    if (!token.isNullOrBlank()) {
                        builder.header("Authorization", "Bearer $token")
                    }
                    builder.build()
                } else {
                    original
                }
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    @Named("github_api")
    fun provideApiRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    @Named("github_auth")
    fun provideAuthRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl("https://github.com/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideGitHubApiService(@Named("github_api") retrofit: Retrofit): GitHubApiService =
        retrofit.create(GitHubApiService::class.java)

    @Provides
    @Singleton
    fun provideGitHubAuthService(@Named("github_auth") retrofit: Retrofit): GitHubAuthService =
        retrofit.create(GitHubAuthService::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GitPulseDatabase =
        Room.databaseBuilder(
            context,
            GitPulseDatabase::class.java,
            "gitpulse.db"
        ).addMigrations(GitPulseDatabase.MIGRATION_3_4)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideTrendingDao(database: GitPulseDatabase): TrendingDao =
        database.trendingDao()

    @Provides
    @Singleton
    fun provideReadRepoDao(database: GitPulseDatabase): ReadRepoDao =
        database.readRepoDao()

    @Provides
    @Singleton
    fun provideAiSummaryDao(database: GitPulseDatabase): AiSummaryDao =
        database.aiSummaryDao()

    @Provides
    @Singleton
    fun provideRepoDetailDao(database: GitPulseDatabase): RepoDetailDao =
        database.repoDetailDao()

    @Provides
    @Singleton
    fun provideStarSnapshotDao(database: GitPulseDatabase): StarSnapshotDao =
        database.starSnapshotDao()
}
