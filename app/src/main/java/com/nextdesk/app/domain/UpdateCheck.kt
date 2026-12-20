package com.nextdesk.app.domain

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Release publicada no GitHub. Tag no formato `v<versionName>-<versionCode>`. */
data class ReleaseInfo(
    val tag: String,
    val versionName: String?,
    val versionCode: Long?,
    val publishedAt: Long,
    val notes: String,
    val apkUrl: String?,
    val apkSize: Long,
)

object UpdateCheck {
    private val tagRegex = Regex("^v?(.+)-(\\d+)$")

    /** Separa `v1.10.0-29712345` em nome e código; o número depois do último hífen é o versionCode. */
    fun parseTag(tag: String): Pair<String, Long>? {
        val m = tagRegex.find(tag.trim()) ?: return null
        val code = m.groupValues[2].toLongOrNull() ?: return null
        return m.groupValues[1] to code
    }

    /** Lê a resposta de `/releases/latest`. Devolve null se o JSON for inválido. */
    fun parseRelease(json: String): ReleaseInfo? = try {
        val o = JSONObject(json)
        val tag = o.optString("tag_name")
        val body = o.optString("body", "")
        val fromTag = parseTag(tag)
        val codeFromBody = Regex("versionCode:\\s*(\\d+)").find(body)?.groupValues?.get(1)?.toLongOrNull()
        val assets = o.optJSONArray("assets")
        var url: String? = null
        var size = 0L
        if (assets != null) for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                url = a.optString("browser_download_url").ifBlank { null }
                size = a.optLong("size", 0L)
                break
            }
        }
        ReleaseInfo(
            tag = tag,
            versionName = fromTag?.first,
            versionCode = fromTag?.second ?: codeFromBody,
            publishedAt = runCatching { Instant.parse(o.optString("published_at")).toEpochMilli() }.getOrDefault(0L),
            notes = body.lines().filterNot { it.trim().startsWith("versionCode:") }.joinToString("\n").trim(),
            apkUrl = url,
            apkSize = size,
        )
    } catch (e: Exception) {
        null
    }

    /** Há versão nova quando a release tem APK e um versionCode maior que o instalado. */
    fun isNewer(remote: ReleaseInfo, installedCode: Long): Boolean =
        remote.apkUrl != null && remote.versionCode != null && remote.versionCode > installedCode

    /** O selo aparece se há versão nova e o usuário não mandou ignorá-la. */
    fun shouldBadge(foundCode: Long, installedCode: Long, ignoredCode: Long): Boolean =
        foundCode > installedCode && foundCode != ignoredCode
}

/** Frequência da busca automática. */
enum class UpdateAuto { MANUAL, OPEN, DAILY, WEEKLY }

object UpdateSchedule {
    /** Decide se a busca automática deve rodar agora. [hour]/[minute] valem para diária e semanal. */
    fun shouldCheck(mode: UpdateAuto, hour: Int, minute: Int, lastCheck: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (mode == UpdateAuto.MANUAL) return false
        if (mode == UpdateAuto.OPEN) return true
        if (lastCheck <= 0L) return true
        val nowLocal = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
        // Última ocorrência do horário escolhido que já passou.
        var slot = nowLocal.toLocalDate().atTime(hour, minute)
        if (slot.isAfter(nowLocal)) slot = slot.minusDays(1)
        if (mode == UpdateAuto.WEEKLY) {
            // Uma vez a cada 7 dias, e só depois do horário escolhido no dia.
            return now - lastCheck >= 7L * 24 * 3600 * 1000 && nowLocal.isAfter(nowLocal.toLocalDate().atTime(hour, minute))
        }
        return slot.atZone(zone).toInstant().toEpochMilli() > lastCheck
    }
}
