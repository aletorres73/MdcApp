package com.mdcapp.data.service

import com.mdcapp.domain.entities.RemoteInitConfig
import com.mdcapp.domain.entities.RemotePlansConfig
import com.mdcapp.domain.entities.RemoteSubscriptionConfig
import com.mdcapp.domain.repositories.IDatabaseRepository
import io.github.aakira.napier.Napier

class InitService(
    private val db: IDatabaseRepository
) {
    companion object {
        const val PATH = "appConfig/android/releases"
        const val SUBSCRIPTION_DOC_PATH = "appConfig/android/subscription_config/current"
    }

    suspend fun init(): RemoteInitConfig {
        return try {
            val doc = db.getCollection(PATH, RemoteInitConfig.serializer())
                .sortedByDescending { it.versionCode }
                .firstOrNull()
                ?: RemoteInitConfig()

            Napier.i("InitService --- init: $doc")
            doc
        } catch (e: Exception) {
            Napier.e("InitService --- init error: ${e.message}", e)
            RemoteInitConfig()
        }
    }

    suspend fun fetchRemotePlansConfig(): RemotePlansConfig {
        return fetchSubscriptionConfig().plans
    }

    suspend fun fetchSubscriptionConfig(): RemoteSubscriptionConfig {
        return try {
            val directDoc =
                db.getDocument(SUBSCRIPTION_DOC_PATH, RemoteSubscriptionConfig.serializer())
            if (directDoc != null) {
                Napier.i("InitService --- fetchSubscriptionConfig directDoc: $directDoc")
                return directDoc
            }
            RemoteSubscriptionConfig()
        } catch (e: Exception) {
            Napier.e("InitService --- fetchSubscriptionConfig error: ${e.message}", e)
            RemoteSubscriptionConfig()
        }
    }
}
