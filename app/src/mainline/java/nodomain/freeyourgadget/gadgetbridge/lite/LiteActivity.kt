/*  Copyright (C) 2026 BandLite contributors

    This file is part of BandLite, a simplified front end based on Gadgetbridge.

    BandLite is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as published
    by the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>. */
package nodomain.freeyourgadget.gadgetbridge.lite

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nodomain.freeyourgadget.gadgetbridge.GBApplication
import nodomain.freeyourgadget.gadgetbridge.R
import nodomain.freeyourgadget.gadgetbridge.activities.AboutActivity
import nodomain.freeyourgadget.gadgetbridge.activities.BackupRestoreProgressActivity
import nodomain.freeyourgadget.gadgetbridge.activities.devicesettings.DeviceSettingsActivity
import nodomain.freeyourgadget.gadgetbridge.activities.devicesettings.DeviceSettingsPreferenceConst.PREF_HEARTRATE_AUTOMATIC_ENABLE
import nodomain.freeyourgadget.gadgetbridge.activities.devicesettings.DeviceSettingsPreferenceConst.PREF_LIFTWRIST_NOSHED
import nodomain.freeyourgadget.gadgetbridge.activities.discovery.DiscoveryActivityV2
import nodomain.freeyourgadget.gadgetbridge.devices.DeviceManager
import nodomain.freeyourgadget.gadgetbridge.devices.huawei.HuaweiConstants.PREF_HUAWEI_TRUSLEEP
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice
import nodomain.freeyourgadget.gadgetbridge.model.ActivityUser
import nodomain.freeyourgadget.gadgetbridge.model.RecordedDataTypes
import nodomain.freeyourgadget.gadgetbridge.util.GBPrefs
import org.slf4j.LoggerFactory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 唯一的主界面：今天、趋势、设置三页。 */
class LiteActivity : AppCompatActivity() {
    private enum class Page(val title: Int, val icon: Int) {
        TODAY(R.string.lite_today, R.drawable.lite_ic_today),
        TREND(R.string.lite_trends, R.drawable.lite_ic_trend),
        SETTINGS(R.string.lite_settings, R.drawable.lite_ic_settings),
    }

    private class StatusViews(val dot: View, val title: TextView, val detail: TextView)

    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var tabs: LinearLayout
    private var page = Page.TODAY
    private var day: LocalDate = LocalDate.now()
    private var lastSeenToday: LocalDate = LocalDate.now()
    private var trendDays = 7
    private var loadJob: Job? = null

    /** 只在打开应用和翻日期时播放表盘动画，后台刷新数据时不播。 */
    private var animateDial = true

    /** 状态栏区域单独保存引用，连接状态变化时只改文字，不重建整页。 */
    private var status: StatusViews? = null
    private var syncButton: View? = null
    private var syncLabel: TextView? = null
    private var syncIcon: ImageView? = null
    private var connectButton: TextView? = null
    private var shownDevices: List<String> = emptyList()

    private val prefs get() = GBApplication.getPrefs()

    private val device: GBDevice?
        get() = GBApplication.app().deviceManager.devices
            .firstOrNull { it.deviceCoordinator.supportsActivityTracking(it) }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                GBApplication.ACTION_NEW_DATA -> {
                    if (page != Page.SETTINGS) render(keepScroll = true)
                }
                DeviceManager.ACTION_DEVICES_CHANGED -> {
                    if (deviceKeys() != shownDevices) render(keepScroll = true) else updateStatus()
                }
                GBDevice.ACTION_DEVICE_CHANGED -> updateStatus()
                GBApplication.ACTION_QUIT -> finish()
            }
        }
    }

    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        connectIfPossible()
        updateStatus()
    }

    private val pickBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmImport(uri)
    }

    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) startBackupJob(uri, "export")
    }

    /**
     * 本界面自带大字排版，不再叠加系统的字体和显示放大，否则字会撑破版式。
     * 统一按屏宽 360 个单位排版，正文 19 个单位以上，关键数字 60 到 92 个单位。
     */
    override fun attachBaseContext(newBase: Context) {
        val metrics = newBase.resources.displayMetrics
        val config = Configuration(newBase.resources.configuration)
        config.fontScale = 1f
        config.densityDpi = (minOf(metrics.widthPixels, metrics.heightPixels) * 160 / DESIGN_WIDTH)
            .coerceAtMost(newBase.resources.configuration.densityDpi)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        savedInstanceState?.let {
            page = Page.entries[it.getInt("page")]
            day = LocalDate.ofEpochDay(it.getLong("day"))
            trendDays = it.getInt("trendDays")
        }
        applyDefaults()

        content = column().apply { setPadding(px(20), px(16), px(20), 0) }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content, MATCH_PARENT, WRAP_CONTENT)
        }
        tabs = LinearLayout(this).apply {
            background = rounded(R.color.lite_surface, 34f)
            setPadding(px(6), px(6), px(6), px(6))
            isClickable = true
        }
        // 导航浮在内容上面，底部渐隐，避免文字被硬切
        val base = color(R.color.lite_background)
        val dock = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(base, base, ColorUtils.setAlphaComponent(base, 0)))
            addView(tabs, MATCH_PARENT, WRAP_CONTENT)
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(base)
            addView(scroll, MATCH_PARENT, MATCH_PARENT)
            addView(dock, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            root.setPadding(bars.left, bars.top, bars.right, 0)
            dock.setPadding(px(16), px(28), px(16), bars.bottom + px(10))
            content.setPadding(px(20), px(16), px(20), bars.bottom + px(108))
            insets
        }
        setContentView(root)

        onBackPressedDispatcher.addCallback(this) {
            if (page != Page.TODAY) open(Page.TODAY) else finish()
        }
        render()
        requestNeededPermissions()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", page.ordinal)
        outState.putLong("day", day.toEpochDay())
        outState.putInt("trendDays", trendDays)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(GBApplication.ACTION_NEW_DATA)
            addAction(GBApplication.ACTION_QUIT)
            addAction(DeviceManager.ACTION_DEVICES_CHANGED)
            addAction(GBDevice.ACTION_DEVICE_CHANGED)
        }
        LocalBroadcastManager.getInstance(this).registerReceiver(receiver, filter)
        val today = LocalDate.now()
        if (day == lastSeenToday) day = today // 跨过零点后，“今天”要跟着变
        lastSeenToday = today
        render(keepScroll = true)
        GBApplication.deviceService().requestDeviceInfo()
        connectIfPossible()
    }

    override fun onStop() {
        LocalBroadcastManager.getInstance(this).unregisterReceiver(receiver)
        super.onStop()
    }

    /** 首次运行时跳过原版的欢迎和权限引导，并默认打开自动同步。 */
    private fun applyDefaults() {
        val raw = prefs.preferences
        val edit = raw.edit()
        if (raw.getBoolean("first_run", true)) edit.putBoolean("first_run", false)
        if (!raw.contains(PREF_LITE_READY)) {
            edit.putBoolean(PREF_LITE_READY, true)
                .putBoolean("permission_pestering", false)
                .putBoolean("show_changelog", false)
                .putBoolean(GBPrefs.PREF_AUTO_FETCH_ENABLED, true)
                .putString(GBPrefs.PREF_AUTO_FETCH_INTERVAL_LIMIT, "30")
        }
        edit.apply()
    }

    // region 连接与同步

    private fun hasBluetoothPermission() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        granted(Manifest.permission.BLUETOOTH_CONNECT)

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun requestNeededPermissions() {
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filterNot(::granted)
        if (wanted.isNotEmpty()) askPermissions.launch(wanted.toTypedArray())
    }

    private fun connectIfPossible() {
        val dev = device ?: return
        if (disconnectedByUser || !hasBluetoothPermission()) return
        if (dev.state == GBDevice.State.NOT_CONNECTED) GBApplication.deviceService(dev).connect()
    }

    private fun onSyncClicked() {
        val dev = device ?: return
        when {
            !hasBluetoothPermission() -> requestNeededPermissions()
            dev.isBusy -> Unit
            dev.isInitialized -> GBApplication.deviceService(dev).onFetchRecordedData(RecordedDataTypes.TYPE_SYNC)
            else -> {
                disconnectedByUser = false
                GBApplication.deviceService(dev).connect()
                toast(getString(R.string.lite_connecting_hint))
            }
        }
    }

    /** 手环不在附近时会一直等待重连，这时不算“正在连接”，按钮要能点。 */
    private fun isConnecting(dev: GBDevice) = !dev.isInitialized && dev.state !in setOf(
        GBDevice.State.NOT_CONNECTED, GBDevice.State.WAITING_FOR_RECONNECT, GBDevice.State.WAITING_FOR_SCAN
    )

    private fun updateStatus() {
        val dev = device ?: return
        val allowed = hasBluetoothPermission()
        val connecting = isConnecting(dev)
        val battery = dev.getBatteryLevel(0)
        status?.apply {
            title.setTextIfChanged(
                when {
                    !allowed -> getString(R.string.lite_no_permission)
                    dev.isBusy -> getString(R.string.lite_syncing)
                    dev.isInitialized -> getString(R.string.lite_connected)
                    connecting -> getString(R.string.lite_connecting)
                    else -> getString(R.string.lite_offline)
                }
            )
            detail.setTextIfChanged(
                when {
                    !allowed -> getString(R.string.lite_need_bluetooth)
                    dev.isInitialized -> if (battery in 0..100) getString(R.string.lite_battery, battery) else ""
                    connecting -> getString(R.string.lite_please_wait)
                    dev.state == GBDevice.State.NOT_CONNECTED -> ""
                    else -> getString(R.string.lite_auto_reconnect)
                }
            )
            detail.visibility = if (detail.text.isEmpty()) View.GONE else View.VISIBLE
            dot.background = rounded(if (allowed && dev.isInitialized) R.color.lite_ok else R.color.lite_text_secondary, 6f)
        }
        val waiting = allowed && (dev.isBusy || connecting)
        syncLabel?.setTextIfChanged(
            when {
                !allowed -> getString(R.string.lite_act_allow)
                dev.isBusy -> getString(R.string.lite_act_syncing)
                dev.isInitialized -> getString(R.string.lite_act_sync)
                connecting -> getString(R.string.lite_act_connecting)
                else -> getString(R.string.lite_act_connect)
            }
        )
        syncButton?.isEnabled = !waiting
        syncIcon?.apply {
            if (!waiting) clearAnimation() else if (animation == null) startAnimation(
                RotateAnimation(0f, 360f, Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f).apply {
                    duration = 1200
                    interpolator = LinearInterpolator()
                    repeatCount = Animation.INFINITE
                }
            )
        }
        connectButton?.setTextIfChanged(if (dev.state == GBDevice.State.NOT_CONNECTED) getString(R.string.lite_act_connect) else getString(R.string.lite_act_disconnect))
    }

    // endregion

    // region 页面

    private fun deviceKeys() = GBApplication.app().deviceManager.devices.map { it.address + it.aliasOrName }

    private fun open(target: Page) {
        page = target
        render()
    }

    private fun render(keepScroll: Boolean = false) {
        loadJob?.cancel()
        shownDevices = deviceKeys()
        renderTabs()
        val dev = device
        if (dev == null && page != Page.SETTINGS) {
            replaceContent(false) { welcome() }
            return
        }
        when (page) {
            Page.SETTINGS -> replaceContent(keepScroll) { settings(dev) }
            Page.TODAY -> load(keepScroll, { HealthData.loadDay(dev!!, day) }) { today(dev!!, it) }
            Page.TREND -> load(keepScroll, { HealthData.loadDays(dev!!, LocalDate.now(), trendDays) }) { trend(it) }
        }
    }

    private fun <T> load(keepScroll: Boolean, read: () -> T, show: LinearLayout.(T) -> Unit) {
        loadJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching(read).onFailure { LOG.error("Failed to load health data", it) }
            }
            result.onSuccess { data -> replaceContent(keepScroll) { show(data) } }
                .onFailure {
                    replaceContent(false) {
                        title(getString(R.string.lite_load_failed))
                        body(getString(R.string.lite_load_failed_body, it.message ?: it.javaClass.simpleName))
                    }
                }
        }
    }

    private fun replaceContent(keepScroll: Boolean, build: LinearLayout.() -> Unit) {
        val y = if (keepScroll) scroll.scrollY else 0
        status = null
        syncButton = null
        syncLabel = null
        syncIcon?.clearAnimation()
        syncIcon = null
        connectButton = null
        content.removeAllViews()
        content.build()
        updateStatus()
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun renderTabs() {
        tabs.removeAllViews()
        for (item in Page.entries) {
            val selected = item == page
            val tint = if (selected) R.color.lite_text else R.color.lite_text_secondary
            tabs.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = pressable(if (selected) R.color.lite_surface_high else R.color.lite_surface, 28f)
                addView(icon(item.icon, if (selected) R.color.lite_ok else tint), px(24), px(24))
                addView(text(getString(item.title), 20f, tint, bold = selected).apply { maxLines = 1; setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.lite_tab_text)) }, wrap(start = 7))
                isSelected = selected
                setOnClickListener { open(item) }
                asButton(if (selected) getString(R.string.lite_current_page, getString(item.title)) else getString(item.title))
            }, LinearLayout.LayoutParams(0, px(56), 1f))
        }
    }

    private fun LinearLayout.welcome() {
        heading(getString(R.string.lite_welcome), null)
        panel {
            title(getString(R.string.lite_from_gb))
            body(getString(R.string.lite_from_gb_body))
            button(getString(R.string.lite_import_backup), primary = true) { pickBackup.launch(BACKUP_TYPES) }
        }
        panel {
            title(getString(R.string.lite_first_time))
            body(getString(R.string.lite_first_time_body))
            button(getString(R.string.lite_find_band)) { startActivity(Intent(this@LiteActivity, DiscoveryActivityV2::class.java)) }
        }
    }

    private fun LinearLayout.today(dev: GBDevice, data: DayHealth) {
        val today = LocalDate.now()
        val isToday = day == today
        val row = heading(dayName(day, today), dayNote(day, today))
        row.addView(roundButton(R.drawable.lite_ic_prev, getString(R.string.lite_prev_day), R.color.lite_surface) { changeDay(-1) }, px(52), px(52))
        row.addView(roundButton(R.drawable.lite_ic_next, getString(R.string.lite_next_day), R.color.lite_surface) { changeDay(1) }.apply {
            isEnabled = !isToday
            alpha = if (isToday) 0.35f else 1f
        }, LinearLayout.LayoutParams(px(52), px(52)).apply { marginStart = px(10) })

        statusCard()

        val heart = data.heart
        val sleep = data.sleep
        val animate = animateDial
        animateDial = false
        addView(DayDial(
            context, heart, sleep,
            number = heart?.let { (if (isToday) it.latest.bpm else it.average).toString() } ?: getString(R.string.lite_no_heart),
            caption = if (isToday && heart != null) getString(R.string.lite_measured_at, minuteClock(heart.latest.minute)) else getString(R.string.lite_avg_heart),
            unit = getString(R.string.lite_bpm), markLatest = isToday, animate = animate,
        ).apply {
            contentDescription = when {
                heart == null -> getString(R.string.lite_no_heart_long)
                isToday -> getString(R.string.lite_heart_now_desc, heart.latest.bpm, minuteClock(heart.latest.minute))
                else -> getString(R.string.lite_heart_avg_desc, heart.average)
            }
        }, spaced(24))
        if (heart != null) {
            stats(getString(R.string.lite_average) to number(heart.average), getString(R.string.lite_lowest) to number(heart.min), getString(R.string.lite_highest) to number(heart.max))
        }

        card(getString(R.string.lite_sleep), R.drawable.lite_ic_sleep, R.color.lite_sleep, null, sleep?.let { duration(it.totalMinutes) }, getString(R.string.lite_no_sleep)) {
            sleep!!
            body(getString(R.string.lite_sleep_times, clock(sleep.bedTime), clock(sleep.wakeTime)))
            addView(SegmentBar(context, listOf(
                sleep.deepMinutes to color(R.color.lite_sleep),
                sleep.lightMinutes to color(R.color.lite_sleep_light),
                sleep.remMinutes to color(R.color.lite_sleep_rem),
            )).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, spaced(18))
            space(6)
            legend(getString(R.string.lite_deep), sleep.deepMinutes, R.color.lite_sleep)
            legend(getString(R.string.lite_light), sleep.lightMinutes, R.color.lite_sleep_light)
            if (sleep.remMinutes > 0) legend(getString(R.string.lite_rem), sleep.remMinutes, R.color.lite_sleep_rem)
            if (sleep.napMinutes > 0) body(getString(R.string.lite_nap, durationText(sleep.napMinutes)))
        }

        val goal = ActivityUser().stepsGoal
        card(getString(R.string.lite_steps), R.drawable.lite_ic_steps, R.color.lite_steps, null, data.steps?.let { number(it, getString(R.string.lite_steps_unit)) }, getString(R.string.lite_no_steps)) {
            val steps = data.steps!!
            addView(GoalBar(context, steps / goal.toFloat(), color(R.color.lite_steps)).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, spaced(16))
            space(4)
            body(if (steps >= goal) getString(R.string.lite_goal_reached, goal) else getString(R.string.lite_goal_left, goal, goal - steps))
            if (data.distanceMeters > 0) body(getString(R.string.lite_about_distance, distance(data.distanceMeters)))
        }
    }

    private fun changeDay(by: Long) {
        day = day.plusDays(by)
        animateDial = true
        render(keepScroll = true)
    }

    /** 连接状态和同步按钮。文字由 [updateStatus] 填。 */
    private fun LinearLayout.statusCard() {
        val card = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(R.color.lite_surface, 28f)
            setPadding(px(18), px(12), px(12), px(12))
        }
        card.addView(statusTexts(), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val image = icon(R.drawable.lite_ic_sync, R.color.lite_on_ok_container)
        val label = text("", 19f, R.color.lite_on_ok_container, bold = true).apply { maxLines = 1 }
        val button = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            minimumHeight = px(56)
            setPadding(px(16), 0, px(18), 0)
            background = pressable(R.color.lite_ok_container, 28f)
            addView(image, px(22), px(22))
            addView(label, wrap(start = 8))
            setOnClickListener { onSyncClicked() }
            asButton(null)
        }
        syncButton = button
        syncLabel = label
        syncIcon = image
        card.addView(button, wrap(start = 10))
        addView(card, spaced(18))
    }

    private fun statusTexts(): View {
        val dot = View(this)
        val title = text("", 21f, R.color.lite_text, bold = true)
        val detail = text("", 18f, R.color.lite_text_secondary)
        status = StatusViews(dot, title, detail)
        val first = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(dot, px(11), px(11))
            addView(title, wrap(start = 9))
        }
        return column().apply {
            addView(first)
            addView(detail, wrap(top = 2))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
    }

    private fun LinearLayout.trend(days: List<DayHealth>) {
        heading(getString(R.string.lite_trends), null)
        val row = LinearLayout(context).apply {
            background = rounded(R.color.lite_surface, 30f)
            setPadding(px(5), px(5), px(5), px(5))
        }
        for (count in listOf(7, 30)) {
            val selected = trendDays == count
            row.addView(text(getString(R.string.lite_last_days, count), 20f, if (selected) R.color.lite_text else R.color.lite_text_secondary, bold = selected).apply {
                gravity = Gravity.CENTER
                background = pressable(if (selected) R.color.lite_surface_high else R.color.lite_surface, 26f)
                setOnClickListener { if (trendDays != count) { trendDays = count; render(keepScroll = true) } }
                asButton(getString(R.string.lite_last_days, count).let { if (selected) getString(R.string.lite_selected, it) else it })
            }, LinearLayout.LayoutParams(0, px(52), 1f))
        }
        addView(row, spaced(18))

        val shortDate = DateTimeFormatter.ofPattern("M/d")
        val axis = if (days.size <= 7) {
            // 安卓的中文窄星期名全是“星”，所以用自己的文字
            val names = getString(R.string.lite_weekdays).split(",")
            days.mapIndexed { i, d -> i to names[d.date.dayOfWeek.value - 1] }
        } else {
            listOf(0, days.size / 2, days.size - 1).map { it to days[it].date.format(shortDate) }
        }

        fun describe(name: String, value: (DayHealth) -> String?) = getString(R.string.lite_chart_desc, name) + days.joinToString(getString(R.string.lite_list_separator)) {
            shortDay(it.date) + " " + (value(it) ?: getString(R.string.lite_no_record))
        }

        fun LinearLayout.basis(counted: List<Int?>, average: Trend) {
            if (average.daysWithData < counted.size) body(getString(R.string.lite_based_on_days, average.daysWithData))
        }

        val hearts = days.map { it.heart }
        val beats = hearts.map { it?.average }
        val heartTrend = HealthData.trend(beats)
        card(getString(R.string.lite_heart), R.drawable.lite_ic_heart, R.color.lite_heart, getString(R.string.lite_daily_average),
            heartTrend.average?.let { number(it, getString(R.string.lite_bpm)) }, getString(R.string.lite_no_records_period)) {
            addView(RangeBars(context, hearts, axis).apply {
                contentDescription = describe(getString(R.string.lite_heart)) { d ->
                    d.heart?.let { getString(R.string.lite_heart_day_desc, it.average, it.min, it.max) }
                }
            }, spaced(16))
            stats(getString(R.string.lite_lowest) to number(hearts.minOf { it?.min ?: Int.MAX_VALUE }), getString(R.string.lite_highest) to number(hearts.maxOf { it?.max ?: 0 }))
            space(4)
            body(getString(R.string.lite_heart_legend))
            basis(beats, heartTrend)
        }

        val nights = days.map { it.sleep?.totalMinutes }
        val sleepTrend = HealthData.trend(nights)
        card(getString(R.string.lite_sleep), R.drawable.lite_ic_sleep, R.color.lite_sleep, getString(R.string.lite_daily_average),
            sleepTrend.average?.let(::duration), getString(R.string.lite_no_records_period)) {
            addView(DayBars(context, nights, axis, color(R.color.lite_sleep), color(R.color.lite_sleep)).apply {
                contentDescription = describe(getString(R.string.lite_sleep)) { d -> d.sleep?.let { durationText(it.totalMinutes) } }
            }, spaced(16))
            stats(getString(R.string.lite_shortest) to duration(sleepTrend.min!!, 28f, 17f), getString(R.string.lite_longest) to duration(sleepTrend.max!!, 28f, 17f))
            basis(nights, sleepTrend)
        }

        val goal = ActivityUser().stepsGoal
        // 没戴手环的日子会记成 0 步，不算进平均
        val steps = days.map { d -> d.steps?.takeIf { it > 0 } }
        // 今天还没走完，不算进平均；只有今天有记录时才用今天的
        val finished = steps.dropLast(1).takeIf { past -> past.any { it != null } }
        val counted = finished ?: steps
        val stepTrend = HealthData.trend(counted)
        card(getString(R.string.lite_steps), R.drawable.lite_ic_steps, R.color.lite_steps, getString(R.string.lite_daily_average),
            stepTrend.average?.let { number(it, getString(R.string.lite_steps_unit)) }, getString(R.string.lite_no_records_period)) {
            addView(DayBars(context, steps, axis, color(R.color.lite_steps), color(R.color.lite_steps_dim), goal).apply {
                contentDescription = describe(getString(R.string.lite_steps)) { d -> d.steps?.takeIf { it > 0 }?.let { "$it " + getString(R.string.lite_steps_unit) } }
            }, spaced(16))
            stats(getString(R.string.lite_fewest) to number(stepTrend.min!!), getString(R.string.lite_most) to number(stepTrend.max!!),
                getString(R.string.lite_goal_met) to number(steps.count { it != null && it >= goal }, getString(R.string.lite_days_unit)))
            space(4)
            body(getString(R.string.lite_goal_line, goal))
            if (finished != null) body(getString(R.string.lite_excluding_today))
            basis(counted, stepTrend)
        }
    }

    private fun LinearLayout.settings(dev: GBDevice?) {
        heading(getString(R.string.lite_settings), null)
        if (dev != null) {
            panel {
                title(dev.aliasOrName)
                addView(statusTexts(), spaced(8))
                connectButton = button(getString(R.string.lite_act_disconnect)) {
                    if (dev.state == GBDevice.State.NOT_CONNECTED) {
                        disconnectedByUser = false
                        GBApplication.deviceService(dev).connect()
                    } else {
                        disconnectedByUser = true
                        GBApplication.deviceService(dev).disconnect()
                    }
                }
            }
            panel {
                title(getString(R.string.lite_daily_goal))
                val value = text("", 48f, R.color.lite_text).apply {
                    typeface = numberFont()
                    gravity = Gravity.CENTER
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                }
                fun show() { value.text = ActivityUser().stepsGoal.toString() }
                fun change(by: Int) {
                    val next = (ActivityUser().stepsGoal + by).coerceIn(1000, 50000)
                    prefs.preferences.edit().putString(ActivityUser.PREF_USER_STEPS_GOAL, next.toString()).apply()
                    if (dev.isInitialized) GBApplication.deviceService(dev).onSendConfiguration(ActivityUser.PREF_USER_STEPS_GOAL)
                    show()
                }
                show()
                val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(roundButton(R.drawable.lite_ic_minus, getString(R.string.lite_goal_minus), R.color.lite_surface_high) { change(-500) }, px(60), px(60))
                row.addView(value, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                row.addView(roundButton(R.drawable.lite_ic_plus, getString(R.string.lite_goal_plus), R.color.lite_surface_high) { change(500) }, px(60), px(60))
                addView(row, spaced(12))
            }
            rows {
                toggle(getString(R.string.lite_auto_sync), getString(R.string.lite_auto_sync_note),
                    prefs.getBoolean(GBPrefs.PREF_AUTO_FETCH_ENABLED, false)) {
                    prefs.preferences.edit().putBoolean(GBPrefs.PREF_AUTO_FETCH_ENABLED, it)
                        .putString(GBPrefs.PREF_AUTO_FETCH_INTERVAL_LIMIT, "30").apply()
                }
                val devicePrefs = GBApplication.getDeviceSpecificSharedPrefs(dev.address)
                fun bandToggle(name: String, note: String, key: String) =
                    toggle(name, note, devicePrefs.getBoolean(key, false)) {
                        devicePrefs.edit().putBoolean(key, it).apply()
                        if (dev.isInitialized) {
                            GBApplication.deviceService(dev).onSendConfiguration(key)
                        } else {
                            toast(if (key != PREF_HEARTRATE_AUTOMATIC_ENABLE) getString(R.string.lite_later_hint) else getString(R.string.lite_retry_hint))
                        }
                    }
                bandToggle(getString(R.string.lite_sleep_tracking), getString(R.string.lite_sleep_tracking_note), PREF_HUAWEI_TRUSLEEP)
                bandToggle(getString(R.string.lite_raise_wake), getString(R.string.lite_raise_wake_note), PREF_LIFTWRIST_NOSHED)
                bandToggle(getString(R.string.lite_all_day_heart), getString(R.string.lite_all_day_heart_note), PREF_HEARTRATE_AUTOMATIC_ENABLE)
            }
        }
        rows {
            link(getString(R.string.lite_export_backup)) {
                createBackup.launch(getString(R.string.lite_backup_name) + "_${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.zip")
            }
            link(getString(R.string.lite_import_backup)) { pickBackup.launch(BACKUP_TYPES) }
        }
        rows {
            if (!ignoresBatteryLimits()) link(getString(R.string.lite_allow_background)) { askIgnoreBatteryLimits() }
            if (dev != null) link(getString(R.string.lite_band_details)) { DeviceSettingsActivity.start(this@LiteActivity, dev) }
            link(if (dev == null) getString(R.string.lite_find_band) else getString(R.string.lite_add_band)) {
                startActivity(Intent(this@LiteActivity, DiscoveryActivityV2::class.java))
            }
            link(getString(R.string.lite_about)) { startActivity(Intent(this@LiteActivity, AboutActivity::class.java)) }
        }
        addView(text(getString(R.string.lite_footer),
            17f, R.color.lite_text_secondary).apply { setPadding(px(6), 0, px(6), 0) }, spaced(18))
    }

    private fun confirmImport(uri: Uri) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.lite_import_title))
            .setMessage(getString(R.string.lite_import_body))
            .setPositiveButton(getString(R.string.lite_act_import)) { _, _ ->
                GBApplication.deviceService().disconnect()
                startBackupJob(uri, "import")
            }
            .setNegativeButton(getString(R.string.lite_act_cancel), null)
            .show()
    }

    private fun startBackupJob(uri: Uri, action: String) {
        startActivity(Intent(this, BackupRestoreProgressActivity::class.java)
            .putExtra(BackupRestoreProgressActivity.EXTRA_URI, uri)
            .putExtra(BackupRestoreProgressActivity.EXTRA_ACTION, action)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
    }

    private fun ignoresBatteryLimits() =
        (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    @SuppressLint("BatteryLife")
    private fun askIgnoreBatteryLimits() =
        startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))

    // endregion

    // region 界面零件

    private fun px(value: Int) = dp(value.toFloat()).toInt()
    private fun color(id: Int) = ContextCompat.getColor(this, id)
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun spaced(top: Int) = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(top) }
    private fun wrap(start: Int = 0, top: Int = 0) = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
        marginStart = px(start)
        topMargin = px(top)
    }
    private fun LinearLayout.space(height: Int) = addView(View(context), MATCH_PARENT, px(height))

    private fun text(value: CharSequence, size: Float, tint: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color(tint))
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun TextView.setTextIfChanged(value: String) {
        if (text.toString() != value) text = value
    }

    private fun icon(id: Int, tint: Int) = ImageView(this).apply {
        setImageResource(id)
        imageTintList = ColorStateList.valueOf(color(tint))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun View.asButton(description: String?) {
        if (description != null) contentDescription = description
        ViewCompat.setAccessibilityDelegate(this, object : androidx.core.view.AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(
                host: View, info: androidx.core.view.accessibility.AccessibilityNodeInfoCompat
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = android.widget.Button::class.java.name
            }
        })
    }

    private fun rounded(fill: Int, radius: Float) =
        GradientDrawable().apply { cornerRadius = dp(radius); setColor(color(fill)) }

    private fun pressable(fill: Int, radius: Float) =
        RippleDrawable(ColorStateList.valueOf(color(R.color.lite_track)), rounded(fill, radius), null)

    /** 页面大标题，返回这一行，右侧可以再放按钮。 */
    private fun LinearLayout.heading(value: String, note: String?): LinearLayout {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val texts = column().apply {
            addView(text(value, 36f, R.color.lite_text, bold = true).apply {
                includeFontPadding = false
                ViewCompat.setAccessibilityHeading(this, true)
            })
            if (note != null) addView(text(note, 19f, R.color.lite_text_secondary), wrap(top = 2))
        }
        row.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(row, spaced(0))
        return row
    }

    private fun LinearLayout.title(value: String) = addView(
        text(value, 22f, R.color.lite_text, bold = true).apply { ViewCompat.setAccessibilityHeading(this, true) },
        spaced(0)
    )

    private fun LinearLayout.body(value: String) =
        addView(text(value, 19f, R.color.lite_text_secondary), spaced(6))

    private fun LinearLayout.button(label: String, primary: Boolean = false, action: () -> Unit): TextView {
        val view = text(label, 20f, if (primary) R.color.lite_on_ok_container else R.color.lite_text, bold = true).apply {
            gravity = Gravity.CENTER
            minHeight = px(56)
            setPadding(px(16), px(8), px(16), px(8))
            background = pressable(if (primary) R.color.lite_ok_container else R.color.lite_surface_high, 28f)
            setOnClickListener { action() }
            asButton(null)
        }
        addView(view, spaced(16))
        return view
    }

    private fun roundButton(image: Int, description: String, fill: Int, action: () -> Unit) =
        icon(image, R.color.lite_text).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(px(13), px(13), px(13), px(13))
            background = pressable(fill, 30f)
            setOnClickListener { action() }
            asButton(description)
        }

    /** 每行自带上下间距的列表。 */
    private fun LinearLayout.rows(build: LinearLayout.() -> Unit) {
        panel(build)
        getChildAt(childCount - 1).setPadding(px(20), px(6), px(20), px(6))
    }

    private fun LinearLayout.panel(build: LinearLayout.() -> Unit) {
        addView(column().apply {
            background = rounded(R.color.lite_surface, 28f)
            setPadding(px(20), px(18), px(20), px(20))
            build()
        }, spaced(16))
    }

    private fun LinearLayout.card(
        name: String, image: Int, tint: Int, note: String?, value: CharSequence?, empty: String,
        details: LinearLayout.() -> Unit
    ) = panel {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(icon(image, tint), px(26), px(26))
        row.addView(text(name, 22f, R.color.lite_text, bold = true).apply { ViewCompat.setAccessibilityHeading(this, true) },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = px(10) })
        if (note != null && value != null) row.addView(text(note, 18f, R.color.lite_text_secondary))
        addView(row, spaced(0))
        if (value == null) {
            body(empty)
        } else {
            addView(text(value, 60f, R.color.lite_text).apply {
                typeface = numberFont()
                includeFontPadding = false
                maxLines = 1
            }, spaced(8))
            details()
        }
    }

    /** 并排的几个小数字。 */
    private fun LinearLayout.stats(vararg items: Pair<String, CharSequence>) {
        val row = LinearLayout(context)
        val centered = this === content
        for ((name, value) in items) {
            row.addView(column().apply {
                if (centered) gravity = Gravity.CENTER_HORIZONTAL
                addView(text(name, 18f, R.color.lite_text_secondary), wrap())
                addView(text(value, 34f, R.color.lite_text).apply {
                    typeface = numberFont()
                    includeFontPadding = false
                    maxLines = 1
                }, wrap(top = 2))
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        addView(row, spaced(16))
    }

    private fun LinearLayout.legend(name: String, minutes: Int, tint: Int) {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(View(context).apply { background = rounded(tint, 6f) }, px(12), px(12))
        row.addView(text(name, 19f, R.color.lite_text_secondary),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = px(10) })
        row.addView(text(durationText(minutes), 19f, R.color.lite_text, bold = true))
        addView(row, spaced(10))
    }

    private fun LinearLayout.divider() {
        if (childCount > 0) addView(View(context).apply { setBackgroundColor(color(R.color.lite_line)) },
            LinearLayout.LayoutParams(MATCH_PARENT, px(1)))
    }

    private fun LinearLayout.toggle(name: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        divider()
        val switch = MaterialSwitch(context).apply {
            isChecked = checked
            contentDescription = name + getString(R.string.lite_list_separator) + hint
            setOnCheckedChangeListener { _, on -> onChange(on) }
        }
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, px(16), 0, px(16))
            setOnClickListener { switch.toggle() }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        row.addView(column().apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(text(name, 21f, R.color.lite_text, bold = true))
            addView(text(hint, 18f, R.color.lite_text_secondary), wrap(top = 2))
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(switch, wrap(start = 14))
        addView(row, MATCH_PARENT, WRAP_CONTENT)
    }

    private fun LinearLayout.link(label: String, action: () -> Unit) {
        divider()
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(64)
            background = pressable(R.color.lite_surface, 12f)
            setOnClickListener { action() }
            asButton(label)
        }
        row.addView(text(label, 21f, R.color.lite_text), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(icon(R.drawable.lite_ic_next, R.color.lite_text_secondary), px(22), px(22))
        addView(row, MATCH_PARENT, WRAP_CONTENT)
    }

    // endregion

    // region 文字

    private fun number(value: Int): CharSequence = value.toString()

    /** 数字大、单位小，如 416 步。 */
    private fun number(value: Int, unit: String): CharSequence = mixed(null, 21f, value.toString() to " $unit")

    private fun duration(minutes: Int) = duration(minutes, null, 21f)

    private fun duration(minutes: Int, size: Float?, unitSize: Float): CharSequence =
        if (minutes < 60) mixed(size, unitSize, "$minutes" to " " + getString(R.string.lite_minutes_unit))
        else mixed(size, unitSize, "${minutes / 60}" to " " + getString(R.string.lite_hours_unit) + " ", "${minutes % 60}" to " " + getString(R.string.lite_minutes_short))

    private fun mixed(size: Float?, unitSize: Float, vararg parts: Pair<String, String>): CharSequence = SpannableStringBuilder().apply {
        for ((big, small) in parts) {
            val start = length
            append(big)
            val middle = length
            append(small)
            if (size != null) setSpan(AbsoluteSizeSpan(dp(size).toInt()), start, middle, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(AbsoluteSizeSpan(dp(unitSize).toInt()), middle, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(color(R.color.lite_text_secondary)), middle, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun durationText(minutes: Int) =
        if (minutes < 60) getString(R.string.lite_duration_minutes, minutes) else getString(R.string.lite_duration_hours, minutes / 60, minutes % 60)

    private fun distance(meters: Int) = if (meters < 1000) getString(R.string.lite_meters, meters) else getString(R.string.lite_kilometers, meters / 1000.0)

    private fun clock(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

    private fun minuteClock(minute: Int) = String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60)

    private fun dayName(date: LocalDate, today: LocalDate): String {
        return when (date) {
            today -> getString(R.string.lite_today)
            today.minusDays(1) -> getString(R.string.lite_yesterday)
            else -> shortDay(date)
        }
    }

    private fun dayNote(date: LocalDate, today: LocalDate): String {
        val week = date.format(DateTimeFormatter.ofPattern(getString(R.string.lite_week_format), uiLocale))
        return if (date < today.minusDays(1)) week else getString(R.string.lite_date_and_week, shortDay(date), week)
    }

    /** 日期和星期跟界面文字用同一种语言，系统是其他语言时一起显示英文。 */
    private val uiLocale: Locale get() = Locale.forLanguageTag(getString(R.string.lite_locale))

    private fun shortDay(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern(getString(R.string.lite_date_format), uiLocale))

    // endregion

    companion object {
        private const val DESIGN_WIDTH = 360
        private val LOG = LoggerFactory.getLogger(LiteActivity::class.java)
        private const val PREF_LITE_READY = "bandlite_ready"
        private val BACKUP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

        /** 用户手动断开后，本次运行期间不再自动连回去。 */
        private var disconnectedByUser = false
    }
}
