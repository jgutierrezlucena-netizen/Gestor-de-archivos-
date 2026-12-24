package com.example.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.UpdateReleaseInfo
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    val name: String,
    @Json(name = "browser_download_url") val browserDownloadUrl: String
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "published_at") val publishedAt: String? = null,
    val assets: List<GitHubAssetDto> = emptyList()
)

interface GitHubReleasesApi {
    @Headers(
        "Accept: application/vnd.github+json",
        "User-Agent: MiGestor-Android"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<GitHubReleaseDto>
}

class UpdateService(private val context: Context) {

    companion object {
        const val DEFAULT_GITHUB_OWNER = "jgutierrezlucena-netizen"
        const val DEFAULT_GITHUB_REPO = "Gestor-de-archivos-"

        internal fun formatHttpError(code: Int, message: String?): String = when (code) {
            404 -> "Error 404: repo privado o sin releases"
            403 -> "Error 403: acceso denegado o límite de GitHub API alcanzado"
            401 -> "Error 401: se requiere autenticación para este repositorio"
            else -> "Error $code: ${message?.takeIf { it.isNotBlank() } ?: "respuesta inesperada de GitHub"}"
        }
    }

    val currentVersion: String = "v${com.example.BuildConfig.VERSION_NAME}"

    private val api: GitHubReleasesApi by lazy {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val client = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubReleasesApi::class.java)
    }

    suspend fun checkForUpdates(
        owner: String = DEFAULT_GITHUB_OWNER,
        repo: String = DEFAULT_GITHUB_REPO
    ): Result<UpdateReleaseInfo> =
        withContext(Dispatchers.IO) {
            try {
                val safeOwner = owner.trim().ifEmpty { DEFAULT_GITHUB_OWNER }
                val safeRepo = repo.trim().ifEmpty { DEFAULT_GITHUB_REPO }
                val response = api.getLatestRelease(safeOwner, safeRepo)

                if (response.code() != 200) {
                    return@withContext Result.failure(
                        IllegalStateException(formatHttpError(response.code(), response.message()))
                    )
                }

                val release = response.body()
                    ?: return@withContext Result.failure(
                        IllegalStateException("Error 200: respuesta vacía de GitHub Releases")
                    )

                val installedClean = com.example.BuildConfig.VERSION_NAME.trim().trimStart('v', 'V')
                val remoteClean = release.tagName.trim().trimStart('v', 'V')
                if (remoteClean.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("El release más reciente no tiene un tag_name válido")
                    )
                }

                val apkAsset = release.assets.firstOrNull { asset ->
                    asset.name.endsWith(".apk", ignoreCase = true) &&
                        asset.browserDownloadUrl.isNotBlank()
                }
                val latestLabel = "v$remoteClean"
                Result.success(
                    UpdateReleaseInfo(
                        currentVersion = "v$installedClean",
                        latestVersion = latestLabel,
                        hasUpdate = isNewerVersion(installedClean, remoteClean),
                        releaseNotes = release.body?.take(280)?.ifBlank { "Nueva versión disponible en GitHub Releases." }
                            ?: "Nueva versión disponible en GitHub Releases.",
                        apkDownloadUrl = apkAsset?.browserDownloadUrl.orEmpty(),
                        publishedAt = release.publishedAt?.substringBefore('T') ?: ""
                    )
                )
            } catch (e: Exception) {
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: e.javaClass.simpleName
                Result.failure(IllegalStateException(detail, e))
            }
        }

    fun openApkDownload(url: String) {
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
            "No hay un archivo .apk disponible para descargar en este lanzamiento."
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun isNewerVersion(current: String, candidate: String): Boolean {
        val curClean = current.trim().trimStart('v', 'V').substringBefore('-')
        val newClean = candidate.trim().trimStart('v', 'V').substringBefore('-')
        val curParts = curClean.split('.').mapNotNull { it.toIntOrNull() }
        val newParts = newClean.split('.').mapNotNull { it.toIntOrNull() }
        if (newParts.isEmpty()) return false
        val maxLen = maxOf(curParts.size, newParts.size)
        for (i in 0 until maxLen) {
            val c = curParts.getOrElse(i) { 0 }
            val n = newParts.getOrElse(i) { 0 }
            if (n > c) return true
            if (n < c) return false
        }
        return false
    }
}
