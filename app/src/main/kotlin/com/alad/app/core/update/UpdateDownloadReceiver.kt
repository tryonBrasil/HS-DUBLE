package com.alad.app.core.update

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.pm.PackageManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.alad.app.MainActivity
import com.alad.app.R

class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return

        val manager = context.getSystemService(DownloadManager::class.java) ?: return
        val cursor: Cursor = manager.query(DownloadManager.Query().setFilterById(downloadId)) ?: return
        val successful = cursor.use {
            it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
        }
        if (!successful) return

        val prefs = context.getSharedPreferences("hs_update", Context.MODE_PRIVATE)
        if (prefs.getLong("pending_download_id", -1L) != downloadId) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val channelId = "hs_update_ready"
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm?.createNotificationChannel(NotificationChannel(channelId, "Atualizações do aplicativo", NotificationManager.IMPORTANCE_HIGH))
        }

        val openInstaller = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_INSTALL_UPDATE
            putExtra(MainActivity.EXTRA_DOWNLOAD_ID, downloadId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = PendingIntent.getActivity(context, downloadId.toInt(), openInstaller, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_hs_logo)
            .setContentTitle("Atualização pronta para instalar")
            .setContentText("Toque para instalar o HS Voice Translator")
            .setStyle(NotificationCompat.BigTextStyle().bigText("O download terminou. Toque aqui para abrir a instalação da atualização."))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(41340, notification) }
    }
}
