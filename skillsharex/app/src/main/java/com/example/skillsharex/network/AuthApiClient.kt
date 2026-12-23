package com.example.skillsharex.network

import com.example.skillsharex.BuildConfig
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object AuthApiClient {

    // This should be the IP address of your computer running XAMPP
    // (Use "10.0.2.2" for the standard Android Emulator)
    private const val SERVER_IP = "192.168.63.111"
    private const val BASE_URL = "http://${SERVER_IP}/skillsharex_backend/"

    // Publicly accessible URL for constructing image paths
    const val IMAGE_BASE_URL = "http://${SERVER_IP}/skillsharex_backend/"

    // Only log request/response summary lines in debug builds to avoid blocking on large JSON bodies.
    private val logging = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val httpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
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
