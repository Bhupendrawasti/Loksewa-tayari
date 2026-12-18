package com.bhupendra.hamroloksewa.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class RemotePost(val id: String?, val title: String?, val content: String?, val published: String?)
interface ContentApi {
    @GET("feeds/posts/default") suspend fun posts(@Query("alt") alt: String = "json", @Query("max-results") limit: Int = 50): BloggerResponse
}
data class BloggerResponse(val feed: BloggerFeed?)
data class BloggerFeed(val entry: List<BloggerEntry>?)
data class BloggerEntry(val id: BloggerText?, val title: BloggerText?, val content: BloggerText?, val published: BloggerText?)
data class BloggerText(val t: String? = null, val type: String? = null, val value: String? = null) {
    fun text(): String = value ?: t ?: ""
}
fun createApi(): ContentApi {
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    return Retrofit.Builder().baseUrl("https://example.blogspot.com/").addConverterFactory(MoshiConverterFactory.create(moshi)).build().create(ContentApi::class.java)
}
