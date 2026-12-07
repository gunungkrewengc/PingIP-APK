package com.pingip.app

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale
import kotlin.math.roundToLong

data class PingConfig(
    val execMode: String = MODE_ROOT,
    val postToggleMode: String = POST_IP_CHANGE,
    val pingMethod: String = PING_HTTP_204,
    val pauseOnWifi: Boolean = true,
    val compactLog: Boolean = false,
    val airplaneDelaySec: Double = 0.0,
    val ipStabilizeSec: Double = 1.5,
    val ipWaitMaxSec: Double = 15.0,
    val cooldownSec: Double = 8.0,
    val intervalSec: Double = 0.5,
    val timeoutSec: Double = 2.0,
    val failThreshold: Int = 2,
    val antiLoopLimit: Int = 10,
    val antiLoopCooldownSec: Double = 30.0,
    val watcherSec: Double = 0.5,
    val shizukuRetrySec: Double = 2.0,
    val maxLogLines: Int = 50,
    val targetPrimary: String = "cp.cloudflare.com/generate_204",
    val targetBackup: String = "",
    val vpnPackageFilter: String = "xyz.easypro.httpcustom"
) {
    companion object {
        const val PREFS = "pingip_v4_prefs"
        const val MODE_ROOT = "root"
        const val MODE_SHIZUKU = "shizuku"
        const val MODE_ASSISTANT = "assistant"

        const val POST_IP_CHANGE = "ip_change"
        const val POST_COOLDOWN = "cooldown"

        const val PING_HTTP_204 = "http_204"
        const val PING_HTTPS_HEAD = "https_head"
        const val PING_TCP_443 = "tcp_443"

        fun parseSecInput(raw: String, fallback: Double): Double {
            val cleaned = raw.trim().replace(',', '.')
            val parsed = cleaned.toDoubleOrNull() ?: return fallback
            if (parsed.isNaN() || parsed.isInfinite()) return fallback
            return (parsed * 100.0).roundToLong() / 100.0
        }

        fun formatSec(sec: Double): String {
            val ms = (sec * 1000.0).roundToLong()
            return if (ms % 100L == 0L) {
                String.format(Locale.US, "%.1f", ms / 1000.0)
            } else {
                String.format(Locale.US, "%.2f", ms / 1000.0).trimEnd('0').trimEnd('.')
            }
        }

        private fun readPreciseSec(
            p: SharedPreferences,
            msKey: String,
            legacyFloatKey: String,
            defaultSec: Double,
            minSec: Double,
            maxSec: Double
        ): Double {
            val sec = if (p.contains(msKey)) {
                p.getLong(msKey, (defaultSec * 1000.0).roundToLong()) / 1000.0
            } else if (p.contains(legacyFloatKey)) {
                val legacy = p.getFloat(legacyFloatKey, defaultSec.toFloat()).toDouble()
                ((legacy * 100.0).roundToLong()) / 100.0
            } else {
                defaultSec
            }
            return sec.coerceIn(minSec, maxSec)
        }

        fun load(context: Context): PingConfig {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return PingConfig(
                execMode = p.getString("exec_mode", MODE_ROOT) ?: MODE_ROOT,
                postToggleMode = p.getString("post_toggle_mode", POST_IP_CHANGE) ?: POST_IP_CHANGE,
                pingMethod = p.getString("ping_method", PING_HTTP_204) ?: PING_HTTP_204,
                pauseOnWifi = p.getBoolean("pause_on_wifi", true),
                compactLog = p.getBoolean("compact_log", false),
                airplaneDelaySec = readPreciseSec(p, "airplane_delay_ms", "airplane_delay_sec", 0.0, 0.0, 30.0),
                ipStabilizeSec = readPreciseSec(p, "ip_stabilize_ms", "ip_stabilize_sec", 1.5, 0.0, 30.0),
                ipWaitMaxSec = readPreciseSec(p, "ip_wait_max_ms", "ip_wait_max_sec", 15.0, 2.0, 120.0),
                cooldownSec = readPreciseSec(p, "cooldown_ms", "cooldown_sec", 8.0, 0.5, 120.0),
                intervalSec = readPreciseSec(p, "interval_ms", "interval_sec", 0.5, 0.1, 60.0),
                timeoutSec = readPreciseSec(p, "timeout_ms", "timeout_sec", 2.0, 0.3, 15.0),
                failThreshold = p.getInt("fail_threshold", 2).coerceIn(1, 20),
                antiLoopLimit = p.getInt("anti_loop_limit", 10).coerceIn(0, 100),
                antiLoopCooldownSec = readPreciseSec(p, "anti_loop_cooldown_ms", "anti_loop_cooldown_sec", 30.0, 2.0, 300.0),
                watcherSec = readPreciseSec(p, "watcher_ms", "watcher_sec", 0.5, 0.1, 10.0),
                shizukuRetrySec = readPreciseSec(p, "shizuku_retry_ms", "shizuku_retry_sec", 2.0, 0.5, 15.0),
                maxLogLines = p.getInt("max_log_lines", 50).coerceIn(20, 500),
                targetPrimary = (p.getString("target_primary", "cp.cloudflare.com/generate_204")
                    ?: "cp.cloudflare.com/generate_204").trim().ifEmpty { "cp.cloudflare.com/generate_204" },
                targetBackup = (p.getString("target_backup", "") ?: "").trim(),
                vpnPackageFilter = (p.getString("vpn_package_filter", "xyz.easypro.httpcustom")
                    ?: "xyz.easypro.httpcustom").trim()
            )
        }

        fun save(context: Context, cfg: PingConfig) {
            fun toMs(sec: Double, min: Double, max: Double): Long =
                (sec.coerceIn(min, max) * 1000.0).roundToLong()

            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("exec_mode", cfg.execMode)
                .putString("post_toggle_mode", cfg.postToggleMode)
                .putString("ping_method", cfg.pingMethod)
                .putBoolean("pause_on_wifi", cfg.pauseOnWifi)
                .putBoolean("compact_log", cfg.compactLog)
                .putLong("airplane_delay_ms", toMs(cfg.airplaneDelaySec, 0.0, 30.0))
                .putLong("ip_stabilize_ms", toMs(cfg.ipStabilizeSec, 0.0, 30.0))
                .putLong("ip_wait_max_ms", toMs(cfg.ipWaitMaxSec, 2.0, 120.0))
                .putLong("cooldown_ms", toMs(cfg.cooldownSec, 0.5, 120.0))
                .putLong("interval_ms", toMs(cfg.intervalSec, 0.1, 60.0))
                .putLong("timeout_ms", toMs(cfg.timeoutSec, 0.3, 15.0))
                .putInt("fail_threshold", cfg.failThreshold.coerceIn(1, 20))
                .putInt("anti_loop_limit", cfg.antiLoopLimit.coerceIn(0, 100))
                .putLong("anti_loop_cooldown_ms", toMs(cfg.antiLoopCooldownSec, 2.0, 300.0))
                .putLong("watcher_ms", toMs(cfg.watcherSec, 0.1, 10.0))
                .putLong("shizuku_retry_ms", toMs(cfg.shizukuRetrySec, 0.5, 15.0))
                .putInt("max_log_lines", cfg.maxLogLines.coerceIn(20, 500))
                .putString("target_primary", cfg.targetPrimary.trim().ifEmpty { "cp.cloudflare.com/generate_204" })
                .putString("target_backup", cfg.targetBackup.trim())
                .putString("vpn_package_filter", cfg.vpnPackageFilter.trim())
                .apply()
        }
    }
}
