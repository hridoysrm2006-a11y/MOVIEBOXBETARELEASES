package com.example.data.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Retrofit contract covering all MovieBox 2.0 streaming, discovery, and metadata endpoints.
 * Uses ResponseBody so heterogeneous JSON responses parse reliably without strict schema failures.
 */
interface StreamApiService {
    @GET("api/v1/home")
    suspend fun getHome(
        @Query("source") source: String = "all",
        @Query("lang") lang: String = "en",
    ): Response<ResponseBody>

    @GET("api/v1/reels")
    suspend fun getReels(
        @Query("type") type: String = "all",
        @Query("page") page: Int = 1,
    ): Response<ResponseBody>

    @GET("api/v1/categories")
    suspend fun getCategories(): Response<ResponseBody>

    @GET("api/v1/catalog")
    suspend fun getCatalog(
        @Query("category") category: String,
        @Query("page") page: Int = 1,
        @Query("source") source: String = "all",
    ): Response<ResponseBody>

    @GET("api/v1/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1,
        @Query("source") source: String = "all",
    ): Response<ResponseBody>

    @GET("api/v1/suggest")
    suspend fun suggest(
        @Query("q") query: String,
        @Query("source") source: String = "all",
    ): Response<ResponseBody>

    @GET("api/v1/updates-24h")
    suspend fun getUpdates24h(
        @Query("source") source: String = "all",
    ): Response<ResponseBody>

    @GET("api/v1/details")
    suspend fun getDetails(
        @Query("title") title: String? = null,
        @Query("url") url: String? = null,
        @Query("subjectId") subjectId: String? = null,
        @Query("detailPath") detailPath: String? = null,
        @Query("source") source: String? = null,
    ): Response<ResponseBody>

    @GET("api/v1/stream")
    suspend fun getStream(
        @Query("title") title: String? = null,
        @Query("subjectId") subjectId: String? = null,
        @Query("detailPath") detailPath: String? = null,
        @Query("source") source: String? = null,
        @Query("se") season: Int? = null,
        @Query("ep") episode: Int? = null,
    ): Response<ResponseBody>

    @GET("api/v1/captions")
    suspend fun getCaptions(
        @Query("subjectId") subjectId: String,
        @Query("streamId") streamId: String,
    ): Response<ResponseBody>

    @GET("api/v1/related")
    suspend fun getRelated(
        @Query("subjectId") subjectId: String,
    ): Response<ResponseBody>

    @GET("api/v1/comments")
    suspend fun getComments(
        @Query("subjectId") subjectId: String,
    ): Response<ResponseBody>

    @GET("api/v1/staff")
    suspend fun getStaff(
        @Query("staffId") staffId: String,
    ): Response<ResponseBody>

    @GET("api/v1/trending")
    suspend fun getTrending(): Response<ResponseBody>

    @GET("api/v1/ranking")
    suspend fun getRanking(
        @Query("list") list: String = "top",
        @Query("source") source: String = "all",
    ): Response<ResponseBody>

    @GET("api/v1/hot-search")
    suspend fun getHotSearch(): Response<ResponseBody>

    @GET("api/v1/filter")
    suspend fun filter(
        @Query("source") source: String = "all",
        @Query("cat") category: String? = null,
        @Query("genre") genre: String? = null,
        @Query("year") year: String? = null,
        @Query("page") page: Int = 1,
    ): Response<ResponseBody>

    @GET("api/v1/filter-options")
    suspend fun getFilterOptions(): Response<ResponseBody>

    @GET("api/v1/platform")
    suspend fun getPlatform(
        @Query("platform") platform: String,
        @Query("page") page: Int = 1,
    ): Response<ResponseBody>

    @GET("api/v1/upcoming")
    suspend fun getUpcoming(): Response<ResponseBody>

    // Sports data uses the existing Retrofit client, base URL and API-key interceptor.
    @GET("api/v1/sports/matches")
    suspend fun getSportsMatches(): Response<ResponseBody>

    @GET("api/v1/sports/leagues")
    suspend fun getSportsLeagues(): Response<ResponseBody>

    @GET("api/v1/bottom-tabs")
    suspend fun getBottomTabs(): Response<ResponseBody>

    @GET("api/v1/app-info")
    suspend fun getAppInfo(): Response<ResponseBody>

    @GET("api/v1/status")
    suspend fun getApiStatus(): Response<ResponseBody>
}
