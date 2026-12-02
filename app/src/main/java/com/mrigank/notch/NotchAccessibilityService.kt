package com.mrigank.notch

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * M1: logs only. No counting, no overlay.
 * Logs every event from the target apps, plus window changes from any app (so we can see "leaving").
 */
class NotchAccessibilityService : AccessibilityService() {

    private var lastSnapshotAt = 0L

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            notificationTimeout = DetectionConfig.EVENT_NOTIFICATION_TIMEOUT_MS
        }
        running = true
        DebugLog.add("service connected")
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        val type = e.eventType
        val typeName = AccessibilityEvent.eventTypeToString(type)

        if (pkg !in DetectionConfig.TARGET_PACKAGES) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                DebugLog.add("$pkg $typeName cls=${e.className}")
            }
            return
        }
        val srcId = e.source?.viewIdResourceName
        // Chrome's url bar changes are content-changed events: always log them (no text), even with Verbose off.
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && !DebugLog.verbose &&
            srcId != DetectionConfig.CHROME_URL_BAR_ID) return

        val line = StringBuilder("$pkg $typeName id=$srcId cls=${e.className}")
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            line.append(" from=${e.fromIndex} to=${e.toIndex} items=${e.itemCount}")
            if (Build.VERSION.SDK_INT >= 28) line.append(" dy=${e.scrollDeltaY}")
        }
        DebugLog.add(line.toString())

        val snapshotWorthy = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            type == AccessibilityEvent.TYPE_VIEW_SCROLLED
        if (snapshotWorthy && e.eventTime - lastSnapshotAt >= SNAPSHOT_THROTTLE_MS) {
            lastSnapshotAt = e.eventTime
            DebugLog.add("  on screen [$pkg:id/…]: ${viewIdsOnScreen(pkg)}")
        }
        if (snapshotWorthy && pkg in DetectionConfig.VIEWER_IDS) {
            settledPkg = pkg
            handler.removeCallbacks(settled)
            handler.postDelayed(settled, DetectionConfig.SETTLE_MS)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var settledPkg: String? = null
    private val settled = Runnable { settledPkg?.let { DebugLog.add("  settled $it: ${viewerText(it)}") } }

    /**
     * DISCOVERY ONLY (E28): visible text/descriptions from nodes inside the Reels/Shorts viewer, to find a
     * per-reel identity. Allowed under E24 (viewer nodes only). Must be removed before any shared build.
     */
    private fun viewerText(pkg: String): String {
        val ids = DetectionConfig.VIEWER_IDS[pkg] ?: return "no viewer IDs configured"
        val root = rootInActiveWindow ?: return "no active window"
        val viewer = ids.firstNotNullOfOrNull { root.findAccessibilityNodeInfosByViewId(it).firstOrNull() }
            ?: return "viewer NOT on screen"
        val parts = mutableListOf<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { addLast(viewer) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val n = stack.removeLast()
            val t = n.text?.toString().orEmpty()
            val d = n.contentDescription?.toString().orEmpty()
            if (n.isVisibleToUser && (t.isNotBlank() || d.isNotBlank())) {
                parts += "${n.viewIdResourceName?.substringAfter(":id/") ?: "-"}{t=${t.take(60)} d=${d.take(60)}}"
            }
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let(stack::addLast)
        }
        return "viewer on screen, text: " + parts.joinToString(" | ").ifEmpty { "(none)" }
    }

    /** All distinct view IDs in the active window, in screen-tree order. Own-package prefix stripped. */
    private fun viewIdsOnScreen(pkg: String): String {
        val root = rootInActiveWindow ?: return "(no active window)"
        val ids = LinkedHashSet<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { addLast(root) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < MAX_NODES) {
            val node = stack.removeLast()
            node.viewIdResourceName?.let { ids += it.removePrefix("$pkg:id/") }
            for (i in node.childCount - 1 downTo 0) node.getChild(i)?.let(stack::addLast)
        }
        return if (ids.isEmpty()) "(no view IDs)" else ids.joinToString(", ")
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(settled)
        running = false
        DebugLog.add("service destroyed")
        super.onDestroy()
    }

    companion object {
        @Volatile var running = false
        private const val SNAPSHOT_THROTTLE_MS = 1000L // debug-only, not a detection rule
        private const val MAX_NODES = 3000             // guard against huge trees
    }
}
