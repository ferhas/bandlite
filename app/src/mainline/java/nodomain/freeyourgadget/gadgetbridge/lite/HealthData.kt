/*  Copyright (C) 2026 BandLite contributors

    This file is part of BandLite, a simplified front end based on Gadgetbridge.

    BandLite is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as published
    by the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>. */
package nodomain.freeyourgadget.gadgetbridge.lite

import nodomain.freeyourgadget.gadgetbridge.GBApplication
import nodomain.freeyourgadget.gadgetbridge.database.DBHandler
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice
import nodomain.freeyourgadget.gadgetbridge.model.ActivitySample
import nodomain.freeyourgadget.gadgetbridge.model.SleepSession
import java.time.LocalDate
import java.time.ZoneId

/** 一次心率测量：当天第几分钟、每分钟多少次。 */
data class HrPoint(val minute: Int, val bpm: Int)

data class SleepSummary(
    val totalMinutes: Int,
    val deepMinutes: Int,
    val lightMinutes: Int,
    val remMinutes: Int,
    val awakeMinutes: Int,
    /** 除最长的一段以外，其余睡眠的分钟数。 */
    val napMinutes: Int,
    /** 最长一段睡眠的起止时间（毫秒）。 */
    val bedTime: Long,
    val wakeTime: Long,
)

data class HeartSummary(
    val average: Int,
    val min: Int,
    val max: Int,
    val latest: HrPoint,
    val points: List<HrPoint>,
)

/** 一天的数据。没有记录的项目是 null，不当作 0。 */
data class DayHealth(
    val date: LocalDate,
    val steps: Int?,
    val distanceMeters: Int,
    val sleep: SleepSummary?,
    val heart: HeartSummary?,
)

data class Trend(val average: Int?, val min: Int?, val max: Int?, val daysWithData: Int)

object HealthData {
    /** 睡眠按醒来的日子归类：前一天 18 点到当天 18 点之间结束的，都算当天。 */
    private const val SLEEP_DAY_CUTOFF_HOUR = 18

    fun loadDay(device: GBDevice, date: LocalDate): DayHealth =
        GBApplication.acquireDbReadOnly().use { loadDay(it, device, date) }

    fun loadDays(device: GBDevice, lastDay: LocalDate, count: Int): List<DayHealth> =
        GBApplication.acquireDbReadOnly().use { db ->
            (count - 1 downTo 0).map { loadDay(db, device, lastDay.minusDays(it.toLong())) }
        }

    private fun loadDay(db: DBHandler, device: GBDevice, date: LocalDate): DayHealth {
        val zone = ZoneId.systemDefault()
        val coordinator = device.deviceCoordinator
        val from = date.atStartOfDay(zone).toEpochSecond().toInt()
        val to = date.plusDays(1).atStartOfDay(zone).toEpochSecond().toInt() - 1
        val samples = coordinator.getSampleProvider(device, db.daoSession)
            // 按分钟归集的读法会把零点前一分钟算进当天，所以读原始记录并严格按时间截取
            ?.getAllActivitySamplesHighRes(from, to).orEmpty()
            .filter { it.timestamp in from..to }

        val sleepFrom = date.minusDays(1).atTime(SLEEP_DAY_CUTOFF_HOUR, 0).atZone(zone).toEpochSecond().toInt()
        val sleepTo = date.atTime(SLEEP_DAY_CUTOFF_HOUR, 0).atZone(zone).toEpochSecond().toInt()
        val sessions = coordinator.getSleepSessionProvider(device, db.daoSession)
            .getSleepSessionsEndingIn(sleepFrom, sleepTo)

        return summarize(date, from, samples, sessions)
    }

    fun summarize(
        date: LocalDate,
        dayStart: Int,
        samples: List<ActivitySample>,
        sessions: List<SleepSession>,
    ): DayHealth {
        var steps = 0L
        var hasSteps = false
        var distanceCm = 0L
        val points = ArrayList<HrPoint>()
        for (sample in samples.sortedBy { it.timestamp }) {
            if (sample.steps >= 0) {
                hasSteps = true
                steps += sample.steps
            }
            if (sample.distanceCm > 0) distanceCm += sample.distanceCm
            if (sample.heartRate in 30..240) {
                val point = HrPoint((sample.timestamp - dayStart) / 60, sample.heartRate)
                // 运动时几秒一条，每分钟只留最后一条，免得拉偏平均值
                if (points.lastOrNull()?.minute == point.minute) points[points.lastIndex] = point else points.add(point)
            }
        }
        return DayHealth(
            date = date,
            steps = if (hasSteps) steps.toInt() else null,
            distanceMeters = (distanceCm / 100).toInt(),
            sleep = summarizeSleep(sessions),
            heart = if (points.isEmpty()) null else HeartSummary(
                average = Math.round(points.sumOf { it.bpm }.toDouble() / points.size).toInt(),
                min = points.minOf { it.bpm },
                max = points.maxOf { it.bpm },
                latest = points.maxBy { it.minute },
                points = points,
            ),
        )
    }

    private fun summarizeSleep(sessions: List<SleepSession>): SleepSummary? {
        val valid = sessions.filter { it.totalSleepDuration >= 60 }
        val main = valid.maxByOrNull { it.totalSleepDuration } ?: return null
        val total = valid.sumOf { it.totalSleepDuration }
        val deep = valid.sumOf { it.deepSleepDuration }
        val rem = valid.sumOf { it.remSleepDuration }
        return SleepSummary(
            totalMinutes = (total / 60).toInt(),
            deepMinutes = (deep / 60).toInt(),
            // 没有分期的睡眠并入浅睡，这样各项相加等于总时长
            lightMinutes = (total / 60 - deep / 60 - rem / 60).toInt(),
            remMinutes = (rem / 60).toInt(),
            awakeMinutes = (valid.sumOf { it.awakeSleepDuration } / 60).toInt(),
            napMinutes = (total / 60 - main.totalSleepDuration / 60).toInt(),
            bedTime = main.startTime,
            wakeTime = main.endTime,
        )
    }

    /** 只用有记录的日子算平均，没戴的日子不拉低结果。 */
    fun trend(values: List<Int?>): Trend {
        val present = values.filterNotNull()
        if (present.isEmpty()) return Trend(null, null, null, 0)
        return Trend(
            Math.round(present.sumOf { it.toLong() }.toDouble() / present.size).toInt(),
            present.min(), present.max(), present.size
        )
    }
}
