package com.minhsoora.tracker.companion

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Thin wrapper around the Health Connect client. This is the ONLY supported
 * way to read steps / heart rate / sleep / distance on modern Android -
 * there is no shell command, content provider, or Termux:API equivalent.
 * Every read here only returns data for permissions the user has actually
 * granted inside the Health Connect app's own permission screen; this class
 * never requests or infers anything beyond that.
 */
class HealthConnectBridge(private val context: Context) {

    companion object {
        val REQUIRED_PERMISSIONS = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
        )

        fun isAvailable(context: Context): Boolean =
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

        fun permissionRequestContract() = PermissionController.createRequestPermissionResultContract()
    }

    private val client: HealthConnectClient? =
        if (isAvailable(context)) HealthConnectClient.getOrCreate(context) else null

    suspend fun grantedPermissions(): Set<String> {
        val c = client ?: return emptySet()
        return c.permissionController.getGrantedPermissions()
    }

    /**
     * Reads everything new since [since] and returns one JSON object per
     * metric type that the user has actually granted, aggregated simply
     * (sum of steps/distance, latest heart rate sample, total sleep minutes).
     * Returns null for a metric the user hasn't granted - the caller must
     * never fabricate a value in that case.
     */
    suspend fun readSince(since: Instant): JSONObject {
        val result = JSONObject()
        val client = this.client ?: return result
        val granted = grantedPermissions()
        val now = Instant.now()
        val range = TimeRangeFilter.between(since, now)

        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            try {
                val records = client.readRecords(ReadRecordsRequest(StepsRecord::class, range)).records
                val total = records.sumOf { it.count }
                if (records.isNotEmpty()) result.put("steps", total)
            } catch (_: Exception) { /* leave key absent, never fake a 0 */ }
        }

        if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            try {
                val records = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range)).records
                val lastSample = records.lastOrNull()?.samples?.lastOrNull()
                if (lastSample != null) result.put("heartRateBpm", lastSample.beatsPerMinute)
            } catch (_: Exception) { }
        }

        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            try {
                val records = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records
                val totalMinutes = records.sumOf { ChronoUnit.MINUTES.between(it.startTime, it.endTime) }
                if (records.isNotEmpty()) result.put("sleepMinutes", totalMinutes)
            } catch (_: Exception) { }
        }

        if (HealthPermission.getReadPermission(DistanceRecord::class) in granted) {
            try {
                val records = client.readRecords(ReadRecordsRequest(DistanceRecord::class, range)).records
                val totalMeters = records.sumOf { it.distance.inMeters }
                if (records.isNotEmpty()) result.put("distanceMeters", totalMeters)
            } catch (_: Exception) { }
        }

        result.put("ts", now.toEpochMilli())
        return result
    }
}
