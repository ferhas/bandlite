package nodomain.freeyourgadget.gadgetbridge.lite

import nodomain.freeyourgadget.gadgetbridge.database.DBHelper
import nodomain.freeyourgadget.gadgetbridge.devices.huawei.HuaweiSampleProvider
import nodomain.freeyourgadget.gadgetbridge.entities.HuaweiActivitySample
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice
import nodomain.freeyourgadget.gadgetbridge.model.ActivityKind
import nodomain.freeyourgadget.gadgetbridge.model.DeviceType
import nodomain.freeyourgadget.gadgetbridge.model.SleepSession
import nodomain.freeyourgadget.gadgetbridge.model.SleepStage
import nodomain.freeyourgadget.gadgetbridge.test.TestBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HealthDataTest : TestBase() {
    private val date = LocalDate.of(2026, 12, 26)
    private val dayStart = date.atStartOfDay(ZoneId.systemDefault()).toEpochSecond()

    private fun stage(kind: ActivityKind, fromMin: Int, toMin: Int) =
        SleepStage(kind, (dayStart + fromMin * 60) * 1000, (dayStart + toMin * 60) * 1000)

    @Test
    fun sleepSeparatesNapAndAddsUp() {
        val night = SleepSession(listOf(
            stage(ActivityKind.LIGHT_SLEEP, 43, 200),
            stage(ActivityKind.DEEP_SLEEP, 200, 300),
            stage(ActivityKind.AWAKE_SLEEP, 300, 310),
            stage(ActivityKind.REM_SLEEP, 310, 400),
            stage(ActivityKind.SLEEP_ANY, 400, 498),
        ))
        val nap = SleepSession(listOf(stage(ActivityKind.LIGHT_SLEEP, 800, 830)))
        val s = HealthData.summarize(date, dayStart.toInt(), emptyList(), listOf(nap, night)).sleep!!
        assertEquals(157 + 100 + 90 + 98 + 30, s.totalMinutes)
        assertEquals(s.totalMinutes, s.deepMinutes + s.lightMinutes + s.remMinutes)
        assertEquals(10, s.awakeMinutes)
        assertEquals(30, s.napMinutes)
        assertEquals((dayStart + 43 * 60) * 1000, s.bedTime)
        assertEquals((dayStart + 498 * 60) * 1000, s.wakeTime)
    }

    @Test
    fun missingDataIsNullNotZero() {
        val day = HealthData.summarize(date, dayStart.toInt(), emptyList(), emptyList())
        assertNull(day.steps)
        assertNull(day.sleep)
        assertNull(day.heart)
        assertEquals(Trend(null, null, null, 0), HealthData.trend(listOf(null, null)))
        assertEquals(Trend(300, 200, 400, 2), HealthData.trend(listOf(200, null, 400)))
    }

    @Test
    fun readsHuaweiSamplesFromDatabase() {
        val device = GBDevice("00:11:22:33:44:55", "HUAWEI Band 8-000", null, null, DeviceType.HUAWEIBAND8)
        val userId = DBHelper.getUser(daoSession).id!!
        val deviceId = DBHelper.getDevice(device, daoSession).id!!
        val provider = HuaweiSampleProvider(device, daoSession)
        fun add(minute: Int, steps: Int, hr: Int) {
            val ts = (dayStart + minute * 60).toInt()
            provider.addGBActivitySample(HuaweiActivitySample(
                ts, deviceId, userId, ts + 60, 0x0b.toByte(), 1, 0, steps, 5, 30, -1, hr, -1
            ))
        }
        add(600, 100, 60)
        add(660, 316, 80)
        add(1439, 7, -1)  // 当天最后一分钟
        add(1440, 999, 150) // 第二天，不能算进来
        add(-1, 888, 150)   // 前一天，不能算进来

        val day = HealthData.loadDay(device, date)
        assertEquals(423, day.steps)
        assertEquals(60, day.heart!!.min)
        assertEquals(80, day.heart!!.max)
        assertEquals(70, day.heart!!.average)
        assertEquals(HrPoint(660, 80), day.heart!!.latest)
        assertNull(day.sleep)
        assertEquals(3, HealthData.loadDays(device, date.plusDays(1), 3).size)
    }
}
