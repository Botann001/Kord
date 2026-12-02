package com.example.musikku.data.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager

/**
 * BroadcastReceiver untuk membatalkan unduhan lagu langsung dari tombol "Batal" pada notifikasi Android.
 */
class DownloadCancelReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CANCEL_DOWNLOAD) return
        val songId = intent.getLongExtra(EXTRA_SONG_ID, -1L)
        if (songId == -1L) return

        val notificationId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            DownloadSongWorker.notificationIdForSong(songId)
        )

        WorkManager.getInstance(context).cancelAllWorkByTag("song_$songId")
        try {
            NotificationManagerCompat.from(context).cancel(notificationId)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val ACTION_CANCEL_DOWNLOAD = "com.example.musikku.action.CANCEL_DOWNLOAD"
        const val EXTRA_SONG_ID = "extra_song_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
