package com.example.skillsharex.network

import com.example.skillsharex.BuildConfig
import com.example.skillsharex.utils.SecureTokenStore
import okhttp3.ConnectionPool
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object AuthApiClient {

    // Configured via BuildConfig.API_BASE_URL (untracked local.properties API_BASE_URL_DEBUG
    // for dev; HTTPS-only API_BASE_URL_RELEASE for release builds).
    private val BASE_URL: String = BuildConfig.API_BASE_URL

    // Publicly accessible URL for constructing image paths
    val IMAGE_BASE_URL: String = BuildConfig.API_BASE_URL

    // Attaches Bearer token from hardware-backed Keystore store and handles 401 safely.
    // Never logs token values.
    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val path = original.url.encodedPath.lowercase()
        val builder = original.newBuilder()
            .header("X-Client-Type", "android")

        val isPublicAuthEntry = path.endsWith("/api/auth/login.php") ||
            path.endsWith("/api/auth/register.php") ||
            path.endsWith("/api/auth/verify_registration_otp.php") ||
            path.endsWith("/api/auth/resend_registration_otp.php") ||
            path.endsWith("/api/auth/request_password_otp.php") ||
            path.endsWith("/api/auth/verify_password_otp.php") ||
            path.endsWith("/api/auth/forgot_password.php")

        if (!isPublicAuthEntry) {
            SecureTokenStore.getCachedToken()?.let { token ->
                builder.header("Authorization", "Bearer $token")
            }
        }

        val response = chain.proceed(builder.build())
        if (response.code == 401 && !isPublicAuthEntry) {
            SecureTokenStore.clearToken()
            AuthEvents.notifyUnauthorized()
        }
        response
    }

    // Only log request/response summary lines in debug builds; always redact auth headers/cookies.
    private val logging = HttpLoggingInterceptor().apply {
        redactHeader("Authorization")
        redactHeader("Cookie")
        redactHeader("Set-Cookie")
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val httpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .addInterceptor(authInterceptor)
        .addInterceptor(logging)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val api: AuthApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .client(httpClient)
            .build()
            .create(AuthApi::class.java)
    }
}
