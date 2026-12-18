package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface RawFeedApiService {
    @GET
    suspend fun fetchRaw(@Url fullUrl: String): Response<ResponseBody>
}

data class BloggerFeedResponse(
    val version: String? = null,
    val encoding: String? = null,
    val feed: BloggerFeedDto? = null
)

data class BloggerFeedDto(
    val id: BloggerTextDto? = null,
    val title: BloggerTextDto? = null,
    val updated: BloggerTextDto? = null,
    @Json(name = "openSearch\$totalResults")
    val totalResults: BloggerTextDto? = null,
    @Json(name = "openSearch\$startIndex")
    val startIndex: BloggerTextDto? = null,
    @Json(name = "openSearch\$itemsPerPage")
    val itemsPerPage: BloggerTextDto? = null,
    val category: List<BloggerCategoryDto>? = null,
    val link: List<BloggerLinkDto>? = null,
    val entry: List<BloggerEntryDto>? = null
)

data class BloggerEntryDto(
    val id: BloggerTextDto? = null,
    val published: BloggerTextDto? = null,
    val updated: BloggerTextDto? = null,
    val category: List<BloggerCategoryDto>? = null,
    val title: BloggerTextDto? = null,
    val content: BloggerTextDto? = null,
    val summary: BloggerTextDto? = null,
    val link: List<BloggerLinkDto>? = null,
    @Json(name = "media\$thumbnail")
    val mediaThumbnail: BloggerMediaThumbnailDto? = null
)

data class BloggerTextDto(
    @Json(name = "\$t")
    val dollarT: String? = null,
    val type: String? = null,
    val value: String? = null
) {
    fun text(): String = (dollarT ?: value ?: "").trim()
}

data class BloggerCategoryDto(
    val term: String? = null,
    val scheme: String? = null
)

data class BloggerLinkDto(
    val rel: String? = null,
    val type: String? = null,
    val href: String? = null,
    val title: String? = null
)

data class BloggerMediaThumbnailDto(
    val url: String? = null,
    val height: String? = null,
    val width: String? = null
)

object RemoteNetworkClient {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val rawApi: RawFeedApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://bwloksewanotes.blogspot.com/")
            .client(okHttpClient)
            .build()
            .create(RawFeedApiService::class.java)
    }
}

object BloggerFeedParser {
    private val adapter by lazy {
        RemoteNetworkClient.moshi.adapter(BloggerFeedResponse::class.java)
    }

    fun parse(jsonString: String): Result<BloggerFeedResponse> = runCatching {
        val parsed = adapter.fromJson(jsonString)
            ?: throw IllegalStateException("Empty Blogger JSON response")
        if (parsed.feed == null) {
            throw IllegalStateException("Missing 'feed' object in Blogger JSON")
        }
        parsed
    }

    fun extractAlternateUrl(links: List<BloggerLinkDto>?): String {
        if (links.isNullOrEmpty()) return ""
        return links.firstOrNull { it.rel == "alternate" && it.type == "text/html" }?.href
            ?: links.firstOrNull { it.rel == "alternate" }?.href
            ?: ""
    }

    fun extractEnclosureLinks(links: List<BloggerLinkDto>?): List<BloggerLinkDto> {
        if (links.isNullOrEmpty()) return emptyList()
        return links.filter { it.rel == "enclosure" && !it.href.isNullOrBlank() }
    }
}
