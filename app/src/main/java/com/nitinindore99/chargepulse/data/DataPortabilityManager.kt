package com.nitinindore99.chargepulse.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.nitinindore99.chargepulse.BuildConfig
import com.nitinindore99.chargepulse.data.db.ChargePulseDatabase
import com.nitinindore99.chargepulse.domain.BackupPayload
import com.nitinindore99.chargepulse.domain.CsvAndBackupSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DataPortabilityManager(
    private val context: Context,
    private val database: ChargePulseDatabase
) {
    private val dao = database.dao()

    suspend fun exportSessionsCsvToUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val sessions = dao.getAllSessionsOnce()
        val profiles = dao.getAllProfilesOnce()
        val csv = CsvAndBackupSerializer.sessionsToCsv(sessions, profiles)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Unable to open output stream for CSV export")
        sessions.size
    }

    suspend fun exportBackupJsonToUri(uri: Uri): BackupPayload = withContext(Dispatchers.IO) {
        val payload = BackupPayload(
            schemaVersion = 1,
            exportedAtMs = System.currentTimeMillis(),
            profiles = dao.getAllProfilesOnce(),
            sessions = dao.getAllSessionsOnce(),
            samples = dao.getAllSamplesOnce(),
            idleDrains = dao.getAllIdleDrainsOnce()
        )
        val json = CsvAndBackupSerializer.toBackupJson(payload)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Unable to open output stream for backup")
        payload
    }

    suspend fun restoreBackupJsonFromUri(uri: Uri): BackupPayload = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: throw IllegalStateException("Unable to read backup file")

        val payload = CsvAndBackupSerializer.fromBackupJson(raw)
        database.withTransaction {
            dao.deleteAllIdleDrains()
            dao.deleteAllSessions()
            dao.deleteAllProfiles()

            payload.profiles.forEach { dao.insertProfile(it) }
            payload.sessions.forEach { dao.insertSession(it.copy(isActive = false)) }
            dao.insertSamples(payload.samples)
            payload.idleDrains.forEach { dao.insertIdleDrain(it) }
        }
        payload
    }

    suspend fun prepareShareApkIntent(): Intent = withContext(Dispatchers.IO) {
        val sourceApk = File(context.applicationInfo.sourceDir)
        val shareDir = File(context.cacheDir, "apk").apply { mkdirs() }
        val targetApk = File(shareDir, "chargepulse-${BuildConfig.VERSION_NAME}.apk")
        sourceApk.copyTo(targetApk, overwrite = true)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetApk
        )
        Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "chargepulse ${BuildConfig.VERSION_NAME}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
