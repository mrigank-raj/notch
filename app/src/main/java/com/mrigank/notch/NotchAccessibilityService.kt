package com.mrigank.notch

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.time.LocalDate
import java.time.ZoneId

/**
 * Counts reels in the Instagram app, YouTube app and Chrome, saves daily totals (M2), shows the pill (M4) and
 * tracks viewer time (M6).
 * Flow: events → settle (apps) or url bar change (Chrome) → read viewer → DetectionEngine → DayStore + pill.
 */
class NotchAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: DayStore
    private val engine = DetectionEngine { surface -> onCount(surface) }

    private var settlePkg: String? = null
    private var burstMaxJump = 0  // largest |scroll delta| on the swipe source since the last settle (P42)
    private var anySwipeScroll = false // a swipe-source scroll happened (used when scroll deltas are unavailable, API < 28)
    private var pageJumpPx = Int.MAX_VALUE
    private var igIndex = -1      // last Instagram pager index (identity, E34)
    private var lastActiveDate: String? = null
    private var lastSnapshotAt = 0L
    private lateinit var pill: PillOverlay
    private lateinit var settings: LimitStore
    private lateinit var timer: SessionTimer
    private lateinit var alerts: AlertStore
    private val watch = BrokenWatch(DetectionConfig.BROKEN_WINDOW_MS, DetectionConfig.BROKEN_MIN_SWIPES) // M7
    private var pillUp = false // the pill is showing (to record each appearance once)
    private var anyScroll: String? = null // the front Instagram/YouTube app that scrolled since the last settle (M7, E17)
    private var todayTotal = 0     // pill number: today's total across surfaces (P3)
    // Screen on/off only TRIGGER an update; the pill reads the real state each time (E56). USER_PRESENT
    // was not delivered reliably on NP1, so unlocking is picked up via the window-list change it causes.
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = updatePill()
    }

    private val settled = Runnable {
        val jump = if (Build.VERSION.SDK_INT >= 28) burstMaxJump >= pageJumpPx else anySwipeScroll
        if (anySwipeScroll) timer.swipe(System.currentTimeMillis())
        if (anySwipeScroll) DebugLog.add("settled: maxJump=${burstMaxJump}px (page jump if >= ${pageJumpPx}px) -> ${if (jump) "JUMP" else "no jump"}")
        burstMaxJump = 0; anySwipeScroll = false
        settlePkg?.let { observeApp(it, jump) }
        // M7: every settled scroll burst is a swipe for the watch, whatever view sent it (an update may have renamed the viewer)
        anyScroll?.let {
            val now = SystemClock.elapsedRealtime()
            if (watch.swipe(it, now)) brokenAlert() else DebugLog.add("watch: ${watch.tally(now)}")
        }
        anyScroll = null
    }
    private val recheck = Runnable { settlePkg?.let { observeApp(it, false) } }

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply { notificationTimeout = DetectionConfig.EVENT_NOTIFICATION_TIMEOUT_MS }
        store = DayStore.get(this)
        timer = SessionTimer(DetectionConfig.SESSION_IDLE_MS, ZoneId.systemDefault()) { date, surface, seconds ->
            store.addSeconds(date, surface, seconds)
        }
        pill = PillOverlay(this) { minutesToday() }
        alerts = AlertStore(this)
        settings = LimitStore(this)
        val screen = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, screen, RECEIVER_NOT_EXPORTED)
        else registerReceiver(screenReceiver, screen)
        pageJumpPx = (screenHeightPx() * DetectionConfig.PAGE_JUMP_MIN_SCREEN_FRACTION).toInt()
        heartbeat()
        running = true
        DebugLog.add("service connected, page jump threshold ${pageJumpPx}px")
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        // Window list changed (e.g. Home pressed: on Android 15 System UI runs that transition). Re-check the front app.
        if (e.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (engine.viewerOpen) checkLeft()
            else frontApp()?.let { if (it !in WATCHED) watchAway("front app is ${label(it)}") } // M7: left the app
            updatePill(); return
        }
        val pkg = e.packageName?.toString() ?: return
        heartbeat()
        val type = e.eventType

        if (DebugLog.verbose && pkg in DetectionConfig.DISCOVERY_PACKAGES) discoveryLog(e, pkg)
        if (pkg !in DetectionConfig.TARGET_PACKAGES) { // includes Notch itself: opening it leaves the viewer
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg !in DetectionConfig.IGNORED_PACKAGES) {
                checkLeft()
            }
            return
        }
        val srcId = e.source?.viewIdResourceName
        debugLog(e, pkg, srcId)

        when (pkg) {
            DetectionConfig.CHROME -> {
                watchAway("chrome event") // the watch covers the apps only (E15)
                if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    closeApp("chrome in front")
                    readUrlBar()?.let(engine::chromeUrl)
                    refreshChromeTop()
                } else if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && srcId == DetectionConfig.CHROME_URL_BAR_ID) {
                    e.source?.text?.toString()?.let(engine::chromeUrl)
                    refreshChromeTop()
                }
            }
            else -> { // Instagram / YouTube app
                // M7: only the app actually in front counts. Instagram sends events from the background too, and those
                // restarted the YouTube window before it reached 5 minutes (found on NP1, E84).
                val inFront = pkg == watch.app || frontApp() == pkg
                if (inFront && watch.foreground(pkg, SystemClock.elapsedRealtime())) DebugLog.add("watch: start (${label(pkg)})")
                if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) engine.leftChrome()
                if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    if (inFront) anyScroll = pkg
                    if (srcId in DetectionConfig.IG_REELS_VIEWER_IDS && e.toIndex >= 0) igIndex = e.toIndex
                    if (srcId == DetectionConfig.YT_SWIPE_SOURCE_ID || srcId in DetectionConfig.IG_REELS_VIEWER_IDS) {
                        anySwipeScroll = true
                        if (Build.VERSION.SDK_INT >= 28) burstMaxJump = maxOf(burstMaxJump, kotlin.math.abs(e.scrollDeltaY))
                    }
                }
                if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED || type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    settlePkg = pkg
                    handler.removeCallbacks(recheck)
                    handler.removeCallbacks(settled)
                    handler.postDelayed(settled, DetectionConfig.SETTLE_MS)
                }
            }
        }
        updatePill()
    }

    /**
     * Pill on while any viewer is open and the screen is on and unlocked (L14, P19, P27, E56).
     * The viewer timer follows the same condition (L22): it stops on screen off, lock or leaving the viewer.
     */
    private fun updatePill() {
        val usable = getSystemService(PowerManager::class.java).isInteractive &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val surface = engine.openApp ?: Surface.CHROME.takeIf { engine.chromeOpen }
        val now = System.currentTimeMillis()
        if (!usable) watchAway("screen off or locked") // ends the visit (M7)
        if (usable && surface != null) {
            timer.viewing(surface, now)
            pill.show(todayTotal, todayLimit(), pillTopPx())
            if (!pillUp) { // onboarding's test step waits for this (M8, P76)
                pillUp = true
                getSharedPreferences(OnboardingActivity.PREFS, MODE_PRIVATE).edit().putLong(OnboardingActivity.PILL_SHOWN_AT, now).apply()
            }
        } else {
            timer.stop(now)
            pill.hide(); pillUp = false
        }
    }

    /** Today's tracked minutes for the peek and limit-crossed cards, including the running part (P58). */
    private fun minutesToday(): Int {
        timer.flush(System.currentTimeMillis())
        return roundMinutes(store.seconds(LocalDate.now().toString()))
    }

    /** Read the app viewer and feed the engine. Re-checks while a missing identity may still be loading (E36). */
    private fun observeApp(pkg: String, pageJump: Boolean) {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return // another window is active (e.g. shade): can't tell, change nothing
        val (surface, identity) = when (pkg) {
            DetectionConfig.YOUTUBE -> DetectionConfig.YT_SHORTS_VIEWER_IDS
                .firstNotNullOfOrNull { id -> root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser } }
                ?.let { Surface.YOUTUBE to ytIdentityFrom(visibleDescriptions(it)) } ?: (null to null)
            DetectionConfig.INSTAGRAM ->
                if (DetectionConfig.IG_REELS_VIEWER_IDS.any { id -> root.findAccessibilityNodeInfosByViewId(id).any { it.isVisibleToUser } }) {
                    Surface.INSTAGRAM to igIndex.takeIf { it >= 0 }
                } else null to null
            else -> return
        }
        val wasOpen = engine.openApp
        if (surface != null) DebugLog.add("observe ${surface.key}: identity ${if (identity == null) "MISSING" else "ok"}, jump=$pageJump") // no text (P34)
        if (engine.observe(surface, identity, pageJump, SystemClock.uptimeMillis())) {
            handler.postDelayed(recheck, DetectionConfig.MISSING_IDENTITY_RECHECK_MS)
        }
        if (wasOpen != null && surface == null) DebugLog.add("viewer closed (${wasOpen.key})")
        updatePill()
    }

    private val leftRecheck = Runnable { checkLeft(retry = false) }

    /**
     * Close only if the ACTIVE APP window belongs to another app (P27, E31, E55). Verified on NP1:
     * - shade down: no app window is listed at all -> unknown -> keep (P19)
     * - Home: YouTube's mini-player window stays listed on top but inactive; the launcher is active -> close (P41)
     * - other apps' overlays are never the active app window -> ignored (P27)
     * If the active app is still a reels app it may be mid-transition, so look again once.
     */
    private fun checkLeft(retry: Boolean = true) {
        val owner = frontApp() ?: run {           // no active app window (shade, lock screen): can't tell
            if (retry) { handler.removeCallbacks(leftRecheck); handler.postDelayed(leftRecheck, DetectionConfig.LEFT_RECHECK_MS) }
            return
        }
        if (DebugLog.verbose) DebugLog.add("checkLeft retry=$retry front=${label(owner)} windows=" + windows.joinToString { w ->
            "[t${w.type} L${w.layer}${if (w.isActive) " active" else ""}${if (w.isFocused) " focused" else ""} ${label(w.root?.packageName?.toString())}]" })
        if (owner in DetectionConfig.TARGET_PACKAGES) { // overlay app, or the exit animation hasn't finished yet
            if (retry) { handler.removeCallbacks(leftRecheck); handler.postDelayed(leftRecheck, DetectionConfig.LEFT_RECHECK_MS) }
            return
        }
        closeApp("other app in front")
        engine.leftChrome()
        watchAway("other app in front")
        updatePill()
    }

    /** Debug label for a package: target apps by name, anything else just "other" (E24: no other apps' names). */
    private fun label(pkg: String?) = when (pkg) {
        null -> "none"; DetectionConfig.INSTAGRAM -> "instagram"; DetectionConfig.YOUTUBE -> "youtube"; DetectionConfig.CHROME -> "chrome"
        DetectionConfig.GOOGLE_APP -> "google-app"
        else -> "other"
    }

    /** Package of the ACTIVE application window, or null if none is active (needs flagRetrieveInteractiveWindows). */
    private fun frontApp(): String? =
        windows.firstOrNull { it.isActive && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            ?.root?.packageName?.toString()

    private fun closeApp(why: String) {
        val wasOpen = engine.openApp ?: return
        handler.removeCallbacks(settled); handler.removeCallbacks(recheck)
        engine.observe(null, null, false, SystemClock.uptimeMillis())
        DebugLog.add("viewer closed (${wasOpen.key}): $why")
    }

    private fun onCount(surface: Surface) {
        val now = java.time.LocalDateTime.now() // one clock read: date and quarter always agree at midnight (E9)
        val today = now.toLocalDate().toString()
        store.increment(today, surface)
        store.incrementQuarter(today, (now.hour * 60 + now.minute) / 15) // P70
        todayTotal = store.counts(today).values.sum()
        DebugLog.add("COUNT +1 ${surface.key} (today: $todayTotal)")
        timer.swipe(System.currentTimeMillis()) // a new reel is a swipe (Chrome has no scroll signal)
        watch.counted(SystemClock.elapsedRealtime()); alerts.clear() // detection works: restart the watch, drop the banner (M7)
        // Nudge only from a counted reel, so never while inside Notch (P14). Once per limit value per day (E23).
        val limit = todayLimit()
        if (shouldNudge(todayTotal, limit, settings.nudged(today))) {
            settings.addNudged(today, limit)
            pill.nudge(todayTotal, limit)
            Haptics.limitCrossed(this) // "thud-thud" (P81, replaces P13's 300 ms buzz)
            DebugLog.add("NUDGE: limit $limit crossed at $todayTotal")
        }
    }

    /** M7 watch: the visit ended; logged only when it actually restarts the window. */
    private fun watchAway(why: String) {
        if (watch.foreground(null, SystemClock.elapsedRealtime())) DebugLog.add("watch: stop ($why)")
    }

    /** M7: 5+ min, 20+ settled swipes, no count. Banner flag for today; notification at most once a day (P5, P21). */
    private fun brokenAlert() {
        val posted = alerts.raise(LocalDate.now().toString())
        DebugLog.add("BROKEN-DETECTION ALERT: ${DetectionConfig.BROKEN_WINDOW_MS / 60000} min, ${DetectionConfig.BROKEN_MIN_SWIPES} settled swipes, 0 counts; notification ${if (posted) "posted" else "not posted (sent today already, or no permission)"}")
    }

    private var chromeTopPx = 0 // bottom edge of Chrome's top controls, refreshed on Chrome events

    /** Pill top edge = where the reel content starts + per-surface gap (P64). */
    private fun pillTopPx(): Int {
        val surface = engine.openApp ?: Surface.CHROME
        val contentTop = if (surface == Surface.CHROME && chromeTopPx > 0) chromeTopPx else statusBarPx()
        return contentTop + ((DetectionConfig.PILL_GAP_DP[surface] ?: 10) * resources.displayMetrics.density).toInt()
    }

    /** Chrome: bottom of the top controls (address bar), else the url bar's bottom (P64). */
    private fun refreshChromeTop() {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != DetectionConfig.CHROME) return
        val node = root.findAccessibilityNodeInfosByViewId(DetectionConfig.CHROME_TOP_CONTROLS_ID).firstOrNull { it.isVisibleToUser }
            ?: root.findAccessibilityNodeInfosByViewId(DetectionConfig.CHROME_URL_BAR_ID).firstOrNull() ?: return
        val r = android.graphics.Rect(); node.getBoundsInScreen(r)
        if (r.bottom > 0) chromeTopPx = r.bottom
    }

    private fun statusBarPx(): Int =
        if (Build.VERSION.SDK_INT >= 30) getSystemService(WindowManager::class.java).maximumWindowMetrics.windowInsets
            .getInsets(android.view.WindowInsets.Type.statusBars()).top
        else resources.getIdentifier("status_bar_height", "dimen", "android").takeIf { it != 0 }
            ?.let(resources::getDimensionPixelSize) ?: (24 * resources.displayMetrics.density).toInt()

    private fun todayLimit(): Int = LocalDate.now().toString().let { settings.limits(it).limitOn(it) }

    /** Full display height in px (portrait). Page-jump threshold is a fraction of it (P42). */
    private fun screenHeightPx(): Int =
        if (Build.VERSION.SDK_INT >= 30) getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            .let { maxOf(it.width(), it.height()) } // longer side: reels are portrait even if we connect in landscape
        else resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) }

    /** Service heartbeat: today's date once per day (P23, E27). */
    private fun heartbeat() {
        val today = LocalDate.now().toString()
        if (today != lastActiveDate) { // new day (or service start): heartbeat + pill total from storage
            store.markActive(today); lastActiveDate = today
            store.setDayLimit(today, todayLimit()) // the day's limit, rewritten on every change (P70)
            todayTotal = store.counts(today).values.sum()
        }
    }

    private fun readUrlBar(): String? = rootInActiveWindow
        ?.findAccessibilityNodeInfosByViewId(DetectionConfig.CHROME_URL_BAR_ID)?.firstOrNull()?.text?.toString()

    /** Visible content descriptions inside the viewer, in tree order. Used in memory only (P34). */
    private fun visibleDescriptions(viewer: AccessibilityNodeInfo): List<String> {
        val descs = mutableListOf<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { addLast(viewer) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val n = stack.removeLast()
            n.contentDescription?.toString()?.takeIf { n.isVisibleToUser && it.isNotBlank() }?.let(descs::add)
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let(stack::addLast)
        }
        return descs
    }

    /** Debug log for target apps: package, event type, view ID, class. Never on-screen text (E24, P34). */
    private fun debugLog(e: AccessibilityEvent, pkg: String, srcId: String?) {
        val type = e.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && !DebugLog.verbose &&
            srcId != DetectionConfig.CHROME_URL_BAR_ID) return
        val line = StringBuilder("$pkg ${AccessibilityEvent.eventTypeToString(type)} id=$srcId cls=${e.className}")
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            line.append(" from=${e.fromIndex} to=${e.toIndex} items=${e.itemCount}")
            if (Build.VERSION.SDK_INT >= 28) line.append(" dy=${e.scrollDeltaY}")
        }
        DebugLog.add(line.toString())
        val snapshotWorthy = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || type == AccessibilityEvent.TYPE_VIEW_SCROLLED
        if (snapshotWorthy && e.eventTime - lastSnapshotAt >= SNAPSHOT_THROTTLE_MS) {
            lastSnapshotAt = e.eventTime
            DebugLog.add("  on screen [$pkg:id/…]: ${viewIdsOnScreen(pkg)}")
        }
    }

    private var lastDiscoveryAt = 0L

    /**
     * In-app browser discovery (Verbose only): event type, source view ID and class, scroll distances, and once a second
     * the view IDs and class names on screen plus whether a window title or a text node names instagram.com /
     * youtube.com. Logs those domain names only, never other screen text (E24, P34).
     */
    private fun discoveryLog(e: AccessibilityEvent, pkg: String) {
        val type = e.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && e.eventTime - lastDiscoveryAt < 1000) return
        val line = StringBuilder("disc ${label(pkg)} ${AccessibilityEvent.eventTypeToString(type)} id=${e.source?.viewIdResourceName} cls=${e.className}")
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED && Build.VERSION.SDK_INT >= 28) line.append(" dx=${e.scrollDeltaX} dy=${e.scrollDeltaY} from=${e.fromIndex} to=${e.toIndex}")
        DebugLog.add(line.toString())
        if (e.eventTime - lastDiscoveryAt < 1000) return
        lastDiscoveryAt = e.eventTime
        val ids = LinkedHashSet<String>(); val classes = LinkedHashSet<String>(); val domains = LinkedHashSet<String>()
        val root = rootInActiveWindow
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { root?.let(::addLast) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val n = stack.removeLast()
            n.viewIdResourceName?.let { ids += LONG_NUMBER.replace(it, "#") } // web IDs can hold reel numbers (P34): masked
            n.className?.toString()?.substringAfterLast('.')?.let { if (classes.size < 40) classes += it }
            listOf(n.text, n.contentDescription).forEach { t -> DOMAIN.find(t?.toString() ?: "")?.let { domains += it.value.lowercase() } }
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let(stack::addLast)
        }
        val titles = windows.mapNotNull { w -> w.title?.toString()?.let { t -> DOMAIN_WORD.find(t)?.value?.lowercase() } }
        DebugLog.add("  disc screen: front=${label(frontApp())} root=${label(root?.packageName?.toString())} domains=$domains titles=$titles nodes=$visited")
        DebugLog.add("  disc ids: ${ids.joinToString(", ")}")
        DebugLog.add("  disc classes: ${classes.joinToString(", ")}")
    }

    /** All distinct view IDs in the active window, in screen-tree order. Own-package prefix stripped. */
    private fun viewIdsOnScreen(pkg: String): String {
        val root = rootInActiveWindow ?: return "(no active window)"
        val ids = LinkedHashSet<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { addLast(root) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val node = stack.removeLast()
            node.viewIdResourceName?.let { ids += LONG_NUMBER.replace(it.removePrefix("$pkg:id/"), "#") } // web IDs can hold reel numbers (P34)
            for (i in node.childCount - 1 downTo 0) node.getChild(i)?.let(stack::addLast)
        }
        return if (ids.isEmpty()) "(no view IDs)" else ids.joinToString(", ")
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::pill.isInitialized) { timer.stop(System.currentTimeMillis()); pill.destroy(); unregisterReceiver(screenReceiver) }
        running = false
        DebugLog.add("service destroyed")
        super.onDestroy()
    }

    companion object {
        @Volatile var running = false
        private val WATCHED = setOf(DetectionConfig.INSTAGRAM, DetectionConfig.YOUTUBE)
        private const val SNAPSHOT_THROTTLE_MS = 1000L // debug-only, not a detection rule
        private const val MAX_NODES = 3000             // guard against huge trees
        private val DOMAIN = Regex("(instagram|youtube)[.]com", RegexOption.IGNORE_CASE)
        private val DOMAIN_WORD = Regex("instagram|youtube", RegexOption.IGNORE_CASE)
        private val LONG_NUMBER = Regex("[0-9]{6,}")
    }
}
