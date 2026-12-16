/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util


data class GitHubReleaseItem(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String,
    val isNewer: Boolean,
    val downloadCount: Int,
    val downloadUrl: String?
)

data class GitHubContributor(
    val login: String,
    val avatarUrl: String,
    val htmlUrl: String,
    val contributions: Int
)

data class GitHubCommit(
    val sha: String,
    val message: String,
    val authorName: String,
    val date: String,
    val htmlUrl: String
)

data class GitHubRepoStats(
    val stars: Int,
    val forks: Int,
    val watchers: Int,
    val openIssues: Int,
    val defaultBranch: String,
    val licenseName: String
)

object GitHubApiService {
    // Orbit Touch: no network permission, update checks removed.
    suspend fun getAllReleases(currentVersion: String = ""): Result<List<GitHubReleaseItem>> = Result.success(emptyList())
    suspend fun getContributors(): Result<List<GitHubContributor>> = Result.success(emptyList())
    suspend fun getRecentCommits(limit: Int = 5): Result<List<GitHubCommit>> = Result.success(emptyList())
    suspend fun getRepoStats(): Result<GitHubRepoStats> =
        Result.failure(IllegalStateException("Network removed in Orbit Touch"))
    fun isNewerVersion(remoteTag: String, localVersion: String): Boolean = false
}
