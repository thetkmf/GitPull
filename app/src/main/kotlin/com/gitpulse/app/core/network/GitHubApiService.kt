package com.gitpulse.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class SearchRepositoriesResponse(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubRepoDto> = emptyList()
)

@Serializable
data class GitHubRepoDto(
    @SerialName("full_name") val fullName: String,
    val name: String,
    val owner: GitHubOwnerDto,
    val description: String? = null,
    val language: String? = null,
    @SerialName("stargazers_count") val stargazersCount: Int = 0,
    @SerialName("forks_count") val forksCount: Int = 0,
    @SerialName("open_issues_count") val openIssuesCount: Int = 0,
    @SerialName("subscribers_count") val subscribersCount: Int = 0,
    @SerialName("default_branch") val defaultBranch: String = "main",
    val topics: List<String> = emptyList(),
    val license: GitHubLicenseDto? = null,
    val homepage: String? = null,
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("clone_url") val cloneUrl: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class GitHubLicenseDto(
    @SerialName("spdx_id") val spdxId: String? = null,
    val name: String? = null
)

@Serializable
data class GitHubOwnerDto(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String
)

@Serializable
data class GitHubUserDto(
    val login: String,
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String,
    val bio: String? = null,
    val followers: Int = 0,
    val following: Int = 0,
    @SerialName("public_repos") val publicRepos: Int = 0,
    @SerialName("html_url") val htmlUrl: String
)

interface GitHubApiService {
    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String,
        @Query("sort") sort: String? = "stars",
        @Query("order") order: String = "desc",
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 25
    ): SearchRepositoriesResponse

    @GET("repos/{owner}/{repo}")
    suspend fun getRepositoryDetail(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubRepoDto

    @Headers("Accept: application/vnd.github.html+json")
    @GET("repos/{owner}/{repo}/readme")
    suspend fun getRepositoryReadmeHtml(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<ResponseBody>

    @GET("user")
    suspend fun getAuthenticatedUser(): GitHubUserDto

    @GET("user/starred")
    suspend fun getStarredRepositories(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 30,
        @Query("sort") sort: String = "created",
        @Query("direction") direction: String = "desc"
    ): List<GitHubRepoDto>

    @PUT("user/starred/{owner}/{repo}")
    suspend fun starRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>

    @DELETE("user/starred/{owner}/{repo}")
    suspend fun unstarRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>
}
