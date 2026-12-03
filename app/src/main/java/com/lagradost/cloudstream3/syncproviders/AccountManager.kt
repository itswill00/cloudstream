package com.lagradost.cloudstream3.syncproviders

import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.syncproviders.providers.Addic7ed
import com.lagradost.cloudstream3.syncproviders.providers.AniListApi
import com.lagradost.cloudstream3.syncproviders.providers.KitsuApi
import com.lagradost.cloudstream3.syncproviders.providers.LocalList
import com.lagradost.cloudstream3.syncproviders.providers.MALApi
import com.lagradost.cloudstream3.syncproviders.providers.OpenSubtitlesApi
import com.lagradost.cloudstream3.syncproviders.providers.SimklApi
import com.lagradost.cloudstream3.syncproviders.providers.SubDlApi
import com.lagradost.cloudstream3.syncproviders.providers.SubSourceApi
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.AppUtils.toJson
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.videoskip.AnimeSkipAuth
import java.util.concurrent.TimeUnit

abstract class AccountManager {
    companion object {
        const val NONE_ID: Int = -1
        val malApi = MALApi()
        val kitsuApi = KitsuApi()
        val aniListApi = AniListApi()
        val simklApi = SimklApi()
        val localListApi = LocalList()

        val openSubtitlesApi = OpenSubtitlesApi()
        val addic7ed = Addic7ed()
        val subDlApi = SubDlApi()
        val subSourceApi = SubSourceApi()
        val animeSkipApi = AnimeSkipAuth()

        var cachedAccounts: MutableMap<String, Array<AuthData>> = mutableMapOf()
        var cachedAccountIds: MutableMap<String, Int> = mutableMapOf()

        @Volatile
        private var cachedAccountIndex: String? = null

        const val ACCOUNT_TOKEN = "auth_tokens"
        const val ACCOUNT_IDS = "auth_ids"
        // Encrypted replacement for ACCOUNT_TOKEN. The old key is only read for migration.
        const val ACCOUNT_TOKEN_SECURE = "auth_tokens_secure"

        fun accounts(prefix: String): Array<AuthData> {
            require(prefix != "NONE")
            val account = DataStoreHelper.currentAccount
            val cacheKey = "$prefix/$account"

            val encrypted = getKey<String>(ACCOUNT_TOKEN_SECURE, cacheKey)
            if (encrypted != null) {
                val decrypted = SecureAccountStore.decrypt(encrypted)
                if (decrypted != null) {
                    return runCatching { parseJson<Array<AuthData>>(decrypted) }.getOrNull()
                        ?: arrayOf()
                }
            }

            // Migrate plaintext tokens written by older versions.
            val legacy = getKey<Array<AuthData>>(ACCOUNT_TOKEN, cacheKey) ?: return arrayOf()
            updateAccounts(prefix, legacy)
            removeKey(ACCOUNT_TOKEN, cacheKey)
            return legacy
        }

        fun updateAccounts(prefix: String, array: Array<AuthData>) {
            require(prefix != "NONE")
            val cacheKey = "$prefix/${DataStoreHelper.currentAccount}"
            val encrypted = SecureAccountStore.encrypt(array.toJson())
            if (encrypted != null) {
                setKey(ACCOUNT_TOKEN_SECURE, cacheKey, encrypted)
                // Do not leave a plaintext copy behind after migration.
                removeKey(ACCOUNT_TOKEN, cacheKey)
            } else {
                // Encryption unavailable: keep the legacy behaviour rather than lose the login.
                setKey(ACCOUNT_TOKEN, cacheKey, array)
            }
            synchronized(cachedAccounts) {
                cachedAccounts[prefix] = array
            }
            cachedAccountIndex = DataStoreHelper.currentAccount
        }

        fun updateAccountsId(prefix: String, id: Int) {
            require(prefix != "NONE")
            setKey(ACCOUNT_IDS, "${prefix}/${DataStoreHelper.currentAccount}", id)
            synchronized(cachedAccountIds) {
                cachedAccountIds[prefix] = id
            }
            cachedAccountIndex = DataStoreHelper.currentAccount
        }

        val allApis = arrayOf(
            SyncRepo(malApi),
            SyncRepo(kitsuApi),
            SyncRepo(aniListApi),
            SyncRepo(simklApi),
            SyncRepo(localListApi),
            SubtitleRepo(openSubtitlesApi),
            SubtitleRepo(addic7ed),
            SubtitleRepo(subDlApi),
            PlainAuthRepo(animeSkipApi),
            SubtitleRepo(subSourceApi)
        )

        /**
         * Rebuilds both auth caches for the currently selected local profile.
         * Must be called whenever the selected profile changes or settings are restored,
         * otherwise the previous profile's tokens stay visible.
         */
        fun reload() {
            val data = mutableMapOf<String, Array<AuthData>>()
            val ids = mutableMapOf<String, Int>()
            for (api in allApis) {
                data.put(api.idPrefix, accounts(api.idPrefix))
                ids.put(
                    api.idPrefix,
                    getKey<Int>(
                        ACCOUNT_IDS,
                        "${api.idPrefix}/${DataStoreHelper.currentAccount}",
                        NONE_ID
                    ) ?: NONE_ID
                )
            }
            // Mutate the existing maps instead of replacing them: callers synchronize on
            // these instances and would otherwise keep locking a stale map.
            synchronized(cachedAccounts) {
                cachedAccounts.clear()
                cachedAccounts.putAll(data)
            }
            synchronized(cachedAccountIds) {
                cachedAccountIds.clear()
                cachedAccountIds.putAll(ids)
            }
            cachedAccountIndex = DataStoreHelper.currentAccount
        }

        /** Reloads if the selected profile changed since the caches were built. */
        fun ensureCurrentAccount() {
            if (cachedAccountIndex != DataStoreHelper.currentAccount) reload()
        }

        init {
            reload()
        }

        /** Removes every persisted token/id belonging to a deleted local profile. */
        fun removeAccountData(keyIndex: Int) {
            for (api in allApis) {
                val cacheKey = "${api.idPrefix}/$keyIndex"
                removeKey(ACCOUNT_TOKEN, cacheKey)
                removeKey(ACCOUNT_TOKEN_SECURE, cacheKey)
                removeKey(ACCOUNT_IDS, cacheKey)
            }
        }

        // I do not want to place this in the init block as JVM initialization order is weird, and it may cause exceptions
        // accessing other classes
        fun initMainAPI() {
            LoadResponse.malIdPrefix = malApi.idPrefix
            LoadResponse.kitsuIdPrefix = kitsuApi.idPrefix
            LoadResponse.aniListIdPrefix = aniListApi.idPrefix
            LoadResponse.simklIdPrefix = simklApi.idPrefix
        }

        val subtitleProviders = arrayOf(
            SubtitleRepo(openSubtitlesApi),
            SubtitleRepo(addic7ed),
            SubtitleRepo(subDlApi),
            SubtitleRepo(subSourceApi)
        )
        val syncApis = arrayOf(
            SyncRepo(malApi),
            SyncRepo(kitsuApi),
            SyncRepo(aniListApi),
            SyncRepo(simklApi),
            SyncRepo(localListApi)
        )

        const val APP_STRING = "cloudstreamapp"
        const val APP_STRING_REPO = "cloudstreamrepo"
        const val APP_STRING_PLAYER = "cloudstreamplayer"

        // Instantly start the search given a query
        const val APP_STRING_SEARCH = "cloudstreamsearch"

        // Instantly resume watching a show
        const val APP_STRING_RESUME_WATCHING = "cloudstreamcontinuewatching"

        const val APP_STRING_SHARE = "csshare"

        fun secondsToReadable(seconds: Int, completedValue: String): String {
            var secondsLong = seconds.toLong()
            val days = TimeUnit.SECONDS
                .toDays(secondsLong)
            secondsLong -= TimeUnit.DAYS.toSeconds(days)

            val hours = TimeUnit.SECONDS
                .toHours(secondsLong)
            secondsLong -= TimeUnit.HOURS.toSeconds(hours)

            val minutes = TimeUnit.SECONDS
                .toMinutes(secondsLong)
            secondsLong -= TimeUnit.MINUTES.toSeconds(minutes)
            if (minutes < 0) {
                return completedValue
            }
            //println("$days $hours $minutes")
            return "${if (days != 0L) "$days" + "d " else ""}${if (hours != 0L) "$hours" + "h " else ""}${minutes}m"
        }
    }
}