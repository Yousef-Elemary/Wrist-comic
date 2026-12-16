package com.yousef.wristcomic

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass

object HC {
    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    )
}

data class Raw(
    val stepsByDay: Map<LocalDate, Long>,
    val steps: List<StepsRecord>,
    val hr: List<HeartRateRecord>,
    val rhr: List<RestingHeartRateRecord>,
    val spo2: List<OxygenSaturationRecord>,
    val sleep: List<SleepSessionRecord>,
    val workouts: List<ExerciseSessionRecord>,
)

object HealthRepo {

    suspend fun load(client: HealthConnectClient, granted: Set<String>): Raw {
        val z = ZoneId.systemDefault()
        val now = Instant.now()
        val today = LocalDate.now(z)
        val start28 = today.minusDays(27).atStartOfDay(z).toInstant()
        val start14 = today.minusDays(13).atStartOfDay(z).toInstant()

        fun ok(c: KClass<out Record>) = HealthPermission.getReadPermission(c) in granted

        val stepsOk = ok(StepsRecord::class)
        return Raw(
            stepsByDay = if (stepsOk) dailySteps(client, today.minusDays(27), today) else emptyMap(),
            steps = if (stepsOk) client.readAll<StepsRecord>(start14, now) else emptyList(),
            hr = if (ok(HeartRateRecord::class)) client.readAll<HeartRateRecord>(start28, now) else emptyList(),
            rhr = if (ok(RestingHeartRateRecord::class)) client.readAll<RestingHeartRateRecord>(start28, now) else emptyList(),
            spo2 = if (ok(OxygenSaturationRecord::class)) client.readAll<OxygenSaturationRecord>(start28, now) else emptyList(),
            sleep = if (ok(SleepSessionRecord::class)) client.readAll<SleepSessionRecord>(start28, now) else emptyList(),
            workouts = if (ok(ExerciseSessionRecord::class)) client.readAll<ExerciseSessionRecord>(start28, now) else emptyList(),
        )
    }

    // Aggregate API de-duplicates overlapping sources (phone + watch), raw sums would not.
    private suspend fun dailySteps(client: HealthConnectClient, from: LocalDate, to: LocalDate): Map<LocalDate, Long> {
        val res = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(from.atStartOfDay(), to.plusDays(1).atStartOfDay()),
                timeRangeSlicer = Period.ofDays(1),
            )
        )
        return res.associate { it.startTime.toLocalDate() to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
    }

    private suspend inline fun <reified T : Record> HealthConnectClient.readAll(from: Instant, to: Instant): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val resp = readRecords(
                ReadRecordsRequest(
                    recordType = T::class,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    pageSize = 5000,
                    pageToken = token,
                )
            )
            out += resp.records
            token = resp.pageToken
        } while (token != null && resp.records.isNotEmpty())
        return out
    }
}
