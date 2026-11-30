package com.corelarry.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class HcAvailability { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

@Singleton
class HealthConnectManager @Inject constructor(@ApplicationContext private val context: Context) {

    fun availability(): HcAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HcAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HcAvailability.UPDATE_REQUIRED
        else -> HcAvailability.UNAVAILABLE
    }

    val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    /** Read permissions the app must request for these types. */
    fun permissionsFor(types: Collection<HealthRecordType>): Set<String> = types.map { it.readPermission }.toSet()
}
