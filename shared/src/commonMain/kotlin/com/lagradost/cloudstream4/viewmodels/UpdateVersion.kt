package com.lagradost.cloudstream4.viewmodels

/**
 * Turns a release or app version label into a comparable integer.
 *
 * Accepts plain versions ("1.3.0"), tags ("v1.3.0"), asset names
 * ("StreamNest-1.3.0") and suffixed builds ("1.3.0-stable").
 */
fun parseVersionScore(version: String?): Int? {
    val match = Regex("""(\d+)\.(\d+)\.(\d+)""").find(version ?: return null) ?: return null
    val major = match.groupValues[1].toIntOrNull() ?: return null
    val minor = match.groupValues[2].toIntOrNull() ?: return null
    val patch = match.groupValues[3].toIntOrNull() ?: return null
    return major * 100_000_000 + minor * 10_000 + patch
}

/**
 * True only when [latest] is strictly newer than [current].
 *
 * Returning false for equal, older or unparseable versions is what keeps the
 * app from offering an update to the version that is already installed.
 */
fun isNewerVersion(latest: String?, current: String?): Boolean {
    val latestScore = parseVersionScore(latest) ?: return false
    val currentScore = parseVersionScore(current) ?: return false
    return latestScore > currentScore
}
