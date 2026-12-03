package com.busvision.app.data

import com.busvision.app.Config
import com.google.gson.FieldNamingPolicy
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface BusVisionApi {
    @GET("stops") suspend fun stops(): List<Stop>
    @GET("routes") suspend fun routes(): List<RouteInfo>
    @GET("buses") suspend fun buses(): LiveState
    @GET("plan") suspend fun plan(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
    ): PlanResponse
    @POST("chat") suspend fun chat(@Body req: ChatRequest): ChatResponse
}

object ApiClient {
    val api: BusVisionApi by lazy {
        val gson = GsonBuilder().setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create()
        val http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()
        Retrofit.Builder()
            .baseUrl(Config.BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(BusVisionApi::class.java)
    }
}
