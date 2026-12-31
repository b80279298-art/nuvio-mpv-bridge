package com.nuvio.mpvbridge.players

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

class PlayerDiscovery(private val context: Context) {

    private val classifier = PlayerClassifier()

    fun discover(): List<PlayerInfo> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, RawPlayer>()

        val probes = listOf(
            Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("http://127.0.0.1:1/stream"), "video/*"),
            Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("http://127.0.0.1:1/stream"), "video/mp4"),
            Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("http://127.0.0.1:1/stream"), "application/octet-stream"),
            Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_BROWSABLE).setData(Uri.parse("http://127.0.0.1:1/stream"))
        )

        for (probe in probes) {
            val resolved = try {
                pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            } catch (e: Exception) {
                emptyList()
            }
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (found.containsKey(pkg)) continue
                found[pkg] = RawPlayer(pkg, appLabel(pm, pkg), true)
            }
        }

        for (pkg in classifier.knownPackages()) {
            if (pkg == context.packageName || found.containsKey(pkg)) continue
            val installed = try {
                pm.getApplicationInfo(pkg, 0)
                true
            } catch (e: Exception) {
                false
            }
            if (!installed) continue
            val launchable = try {
                pm.getLaunchIntentForPackage(pkg) != null
            } catch (e: Exception) {
                false
            }
            if (!launchable) continue
            found[pkg] = RawPlayer(pkg, appLabel(pm, pkg), false)
        }

        return classifier.classifyAll(found.values.toList())
    }

    private fun appLabel(pm: PackageManager, pkg: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }
}
