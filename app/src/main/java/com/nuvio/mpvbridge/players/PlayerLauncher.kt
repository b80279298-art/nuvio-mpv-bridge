package com.nuvio.mpvbridge.players

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

sealed class LaunchResult {
    data class Launched(val packageName: String) : LaunchResult()
    data class Failed(val message: String, val errorType: String) : LaunchResult()
}

class PlayerLauncher(private val context: Context) {

    fun launch(
        player: PlayerInfo,
        url: String,
        title: String? = null,
        headers: Map<String, String> = emptyMap()
    ): LaunchResult {
        val uri = try {
            Uri.parse(url)
        } catch (e: Exception) {
            return LaunchResult.Failed("URL inválida", "invalid_url")
        }
        if (uri.scheme.isNullOrBlank()) {
            return LaunchResult.Failed("URL inválida", "invalid_url")
        }

        val mimeType = "video/*"
        val intent = if (player.detectionMethod == "KNOWN_PACKAGE" && !player.canReceiveIntent) {
            val launchIntent = try {
                context.packageManager.getLaunchIntentForPackage(player.packageName)
            } catch (e: Exception) {
                null
            }
            if (launchIntent == null) {
                return LaunchResult.Failed(
                    "O player ${player.label} não declara filtro de Intent e não foi possível abrir sua atividade principal.",
                    "no_handler"
                )
            }
            launchIntent.apply {
                action = Intent.ACTION_VIEW
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(player.packageName)
            }
        }

        putStreamExtras(intent, title, headers)

        return try {
            if (player.detectionMethod != "KNOWN_PACKAGE" || player.canReceiveIntent) {
                val resolved = intent.resolveActivity(context.packageManager)
                if (resolved == null) {
                    return LaunchResult.Failed(
                        "O player ${player.label} não aceita este Intent (VIEW video/*).",
                        "no_handler"
                    )
                }
            }
            context.startActivity(intent)
            LaunchResult.Launched(player.packageName)
        } catch (e: ActivityNotFoundException) {
            LaunchResult.Failed("Player não encontrado: ${e.message}", "activity_not_found")
        } catch (e: SecurityException) {
            LaunchResult.Failed("Acesso negado ao abrir o player: ${e.message}", "security")
        } catch (e: Exception) {
            LaunchResult.Failed(e.message ?: "Falha ao abrir o player", "unknown")
        }
    }

    fun launchChooser(
        url: String,
        title: String? = null,
        headers: Map<String, String> = emptyMap(),
        mimeType: String = "video/*"
    ): LaunchResult {
        val uri = try {
            Uri.parse(url)
        } catch (e: Exception) {
            return LaunchResult.Failed("URL inválida", "invalid_url")
        }
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        putStreamExtras(view, title, headers)
        val chooser = Intent.createChooser(view, title ?: "Abrir com").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            LaunchResult.Launched("")
        } catch (e: ActivityNotFoundException) {
            LaunchResult.Failed("Nenhum aplicativo aceita este link.", "no_handler")
        } catch (e: Exception) {
            LaunchResult.Failed(e.message ?: "Falha ao abrir o seletor do sistema", "unknown")
        }
    }

    private fun putStreamExtras(intent: Intent, title: String?, headers: Map<String, String>) {
        if (!title.isNullOrBlank()) {
            intent.putExtra("title", title)
            intent.putExtra(Intent.EXTRA_TITLE, title)
        }
        if (headers.isNotEmpty()) {
            val pairs = headers.entries.flatMap { listOf(it.key, it.value) }.toTypedArray()
            val lines = headers.entries.map { "${it.key}: ${it.value}" }.toTypedArray()
            intent.putExtra("headers", pairs)
            intent.putExtra("http_headers", lines)
            intent.putExtra("headers_array", lines)
        }
    }
}
