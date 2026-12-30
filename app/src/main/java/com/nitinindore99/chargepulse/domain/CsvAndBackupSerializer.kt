package com.nitinindore99.chargepulse.domain

import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.data.db.IdleDrainEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long,
    val profiles: List<ChargerProfileEntity>,
    val sessions: List<ChargeSessionEntity>,
    val samples: List<ChargeSampleEntity>,
    val idleDrains: List<IdleDrainEntity>
)

object CsvAndBackupSerializer {

    fun sessionsToCsv(
        sessions: List<ChargeSessionEntity>,
        profiles: List<ChargerProfileEntity>
    ): String {
        val profileNames = profiles.associate { it.id to it.name }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val sb = StringBuilder()
        sb.appendLine(
            "session_id,start_utc,end_utc,duration_min,est_min,start_pct,end_pct,avg_watts_est,peak_watts_est,mah_added_est,wh_added_est,max_temp_c,charger_type,profile_name"
        )
        sessions.forEach { s ->
            val endMs = s.endTimeMs
            val durationMin = if (endMs != null) ((endMs - s.startTimeMs) / 60_000L).coerceAtLeast(0L) else 0L
            val fields = listOf(
                s.id.toString(),
                isoFmt.format(Date(s.startTimeMs)),
                endMs?.let { isoFmt.format(Date(it)) } ?: "",
                durationMin.toString(),
                s.estimatedMinutesAtStart?.toString() ?: "",
                s.startPct.toString(),
                s.endPct.toString(),
                String.format(Locale.US, "%.2f", s.avgWatts),
                String.format(Locale.US, "%.2f", s.peakWatts),
                String.format(Locale.US, "%.1f", s.mahAdded),
                String.format(Locale.US, "%.3f", s.whAdded),
                String.format(Locale.US, "%.1f", s.maxTempCelsius),
                s.chargerType,
                s.profileId?.let { profileNames[it] } ?: ""
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    fun toBackupJson(payload: BackupPayload): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"schemaVersion\": ${payload.schemaVersion},\n")
        sb.append("  \"exportedAtMs\": ${payload.exportedAtMs},\n")

        sb.append("  \"profiles\": [\n")
        payload.profiles.forEachIndexed { i, p ->
            sb.append("    {\"id\":${p.id},\"name\":${jsonStr(p.name)},\"ratedWatts\":${p.ratedWatts},\"cableNote\":${jsonStr(p.cableNote)},\"createdAtMs\":${p.createdAtMs}}")
            if (i < payload.profiles.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ],\n")

        sb.append("  \"sessions\": [\n")
        payload.sessions.forEachIndexed { i, s ->
            sb.append(
                "    {\"id\":${s.id},\"startTimeMs\":${s.startTimeMs},\"endTimeMs\":${s.endTimeMs ?: "null"},\"startPct\":${s.startPct},\"endPct\":${s.endPct},\"estimatedMinutesAtStart\":${s.estimatedMinutesAtStart ?: "null"},\"avgWatts\":${s.avgWatts},\"peakWatts\":${s.peakWatts},\"mahAdded\":${s.mahAdded},\"whAdded\":${s.whAdded},\"maxTempCelsius\":${s.maxTempCelsius},\"chargerType\":${jsonStr(s.chargerType)},\"profileId\":${s.profileId ?: "null"},\"isActive\":${s.isActive}}"
            )
            if (i < payload.sessions.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ],\n")

        sb.append("  \"samples\": [\n")
        payload.samples.forEachIndexed { i, sm ->
            sb.append(
                "    {\"id\":${sm.id},\"sessionId\":${sm.sessionId},\"timestampMs\":${sm.timestampMs},\"levelPct\":${sm.levelPct},\"watts\":${sm.watts},\"currentMa\":${sm.currentMa},\"voltageVolts\":${sm.voltageVolts},\"tempCelsius\":${sm.tempCelsius}}"
            )
            if (i < payload.samples.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ],\n")

        sb.append("  \"idleDrains\": [\n")
        payload.idleDrains.forEachIndexed { i, d ->
            sb.append(
                "    {\"id\":${d.id},\"startTimeMs\":${d.startTimeMs},\"endTimeMs\":${d.endTimeMs},\"startPct\":${d.startPct},\"endPct\":${d.endPct},\"durationMinutes\":${d.durationMinutes},\"pctDropPerHour\":${d.pctDropPerHour},\"estimatedDrainMa\":${d.estimatedDrainMa}}"
            )
            if (i < payload.idleDrains.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]\n")
        sb.append("}\n")
        return sb.toString()
    }

    @Suppress("UNCHECKED_CAST")
    fun fromBackupJson(rawJson: String): BackupPayload {
        val root = MiniJsonParser(rawJson).parseValue() as? Map<String, Any?>
            ?: throw IllegalArgumentException("Invalid backup root object")

        val schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 1
        if (schemaVersion != 1) {
            throw IllegalArgumentException("Unsupported backup schema version: $schemaVersion")
        }
        val exportedAtMs = (root["exportedAtMs"] as? Number)?.toLong() ?: 0L

        val profiles = (root["profiles"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            ChargerProfileEntity(
                id = (m["id"] as Number).toLong(),
                name = m["name"] as String,
                ratedWatts = (m["ratedWatts"] as Number).toDouble(),
                cableNote = (m["cableNote"] as? String) ?: "",
                createdAtMs = (m["createdAtMs"] as Number).toLong()
            )
        }

        val sessions = (root["sessions"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            ChargeSessionEntity(
                id = (m["id"] as Number).toLong(),
                startTimeMs = (m["startTimeMs"] as Number).toLong(),
                endTimeMs = (m["endTimeMs"] as? Number)?.toLong(),
                startPct = (m["startPct"] as Number).toInt(),
                endPct = (m["endPct"] as Number).toInt(),
                estimatedMinutesAtStart = (m["estimatedMinutesAtStart"] as? Number)?.toInt(),
                avgWatts = (m["avgWatts"] as Number).toDouble(),
                peakWatts = (m["peakWatts"] as Number).toDouble(),
                mahAdded = (m["mahAdded"] as Number).toDouble(),
                whAdded = (m["whAdded"] as Number).toDouble(),
                maxTempCelsius = (m["maxTempCelsius"] as Number).toDouble(),
                chargerType = m["chargerType"] as String,
                profileId = (m["profileId"] as? Number)?.toLong(),
                isActive = (m["isActive"] as? Boolean) ?: false
            )
        }

        val samples = (root["samples"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            ChargeSampleEntity(
                id = (m["id"] as Number).toLong(),
                sessionId = (m["sessionId"] as Number).toLong(),
                timestampMs = (m["timestampMs"] as Number).toLong(),
                levelPct = (m["levelPct"] as Number).toInt(),
                watts = (m["watts"] as Number).toDouble(),
                currentMa = (m["currentMa"] as Number).toDouble(),
                voltageVolts = (m["voltageVolts"] as Number).toDouble(),
                tempCelsius = (m["tempCelsius"] as Number).toDouble()
            )
        }

        val idleDrains = (root["idleDrains"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            IdleDrainEntity(
                id = (m["id"] as Number).toLong(),
                startTimeMs = (m["startTimeMs"] as Number).toLong(),
                endTimeMs = (m["endTimeMs"] as Number).toLong(),
                startPct = (m["startPct"] as Number).toInt(),
                endPct = (m["endPct"] as Number).toInt(),
                durationMinutes = (m["durationMinutes"] as Number).toLong(),
                pctDropPerHour = (m["pctDropPerHour"] as Number).toDouble(),
                estimatedDrainMa = (m["estimatedDrainMa"] as Number).toDouble()
            )
        }

        return BackupPayload(
            schemaVersion = schemaVersion,
            exportedAtMs = exportedAtMs,
            profiles = profiles,
            sessions = sessions,
            samples = samples,
            idleDrains = idleDrains
        )
    }

    private fun jsonStr(s: String): String {
        val sb = StringBuilder("\"")
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        sb.append("\"")
        return sb.toString()
    }
}

private class MiniJsonParser(private val src: String) {
    private var pos = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (val c = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected character '$c' at $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        pos++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return map
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        pos++ // '['
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            list.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < src.length) {
            val c = src[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            val hex = src.substring(pos, pos + 4)
                            pos += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseBoolean(): Boolean {
        return if (src.startsWith("true", pos)) {
            pos += 4
            true
        } else if (src.startsWith("false", pos)) {
            pos += 5
            false
        } else {
            throw IllegalArgumentException("Invalid boolean at $pos")
        }
    }

    private fun parseNull(): Any? {
        if (src.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Invalid null at $pos")
    }

    private fun parseNumber(): Number {
        val start = pos
        while (pos < src.length && src[pos] in "0123456789+-.eE") {
            pos++
        }
        val token = src.substring(start, pos)
        return if (token.contains('.') || token.contains('e') || token.contains('E')) {
            token.toDouble()
        } else {
            token.toLong()
        }
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun peek(): Char {
        if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
        return src[pos]
    }

    private fun expect(ch: Char) {
        if (pos >= src.length || src[pos] != ch) {
            throw IllegalArgumentException("Expected '$ch' at $pos")
        }
        pos++
    }
}
