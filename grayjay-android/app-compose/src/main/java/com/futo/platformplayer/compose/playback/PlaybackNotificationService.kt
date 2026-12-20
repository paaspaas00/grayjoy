package com.futo.platformplayer.compose.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.futo.platformplayer.compose.diagnostics.DiagnosticLog as Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerNotificationManager
import androidx.media3.ui.R as Media3UiR
import com.futo.platformplayer.compose.MainActivity
import com.futo.platformplayer.compose.R

/**
 * Hosts the notification for the exact Player used by the Compose UI. Keeping a
 * single player makes notification actions, the mini-player, and Now Playing
 * remain in lockstep.
 */
@UnstableApi
class PlaybackNotificationService : Service() {
    private lateinit var playerNotificationManager: PlayerNotificationManager
    private lateinit var descriptionAdapter: DescriptionAdapter
    private var closingFromNotification = false
    private var foregroundReady = false
    private var hostedGeneration = Long.MIN_VALUE
    private var hostedPlayer: Player? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val restoreNotification = Runnable {
        val playback = attachment
        if (playback == null || closingFromNotification || liveService !== this) return@Runnable
        // Run after PlayerNotificationManager has completely finished its transient cancellation.
        // Reposting synchronously from onNotificationCancelled can be overwritten by the tail of
        // the same Media3 update, which is most visible while a playlist grows or changes items.
        if (!startForegroundCompat(NOTIFICATION_ID, bootstrapNotification())) {
            stopSelf()
            return@Runnable
        }
        // An idle/empty player makes Media3 cancel its notification again. Keep the bootstrap
        // until its existing listener observes a playable state instead of reposting in a loop.
        if (canRebuildPlaybackNotification(playback.player.mediaItemCount, playback.player.playbackState)) {
            attachAndInvalidate(playback)
        }
    }

    override fun onCreate() {
        super.onCreate()
        liveService = this
        createNotificationChannel()
        descriptionAdapter = DescriptionAdapter(this)
        val notificationListener = object : PlayerNotificationManager.NotificationListener {
                    override fun onNotificationPosted(
                        notificationId: Int,
                        notification: Notification,
                        ongoing: Boolean,
                    ) {
                        if (closingFromNotification || liveService !== this@PlaybackNotificationService) return
                        // A paused player is still an active playback session. Detaching the
                        // foreground service here lets Android kill it after the screen locks,
                        // which also loses the player and queue. Keep the service foreground
                        // until the user explicitly dismisses/closes playback.
                        if (!startForegroundCompat(notificationId, notification)) {
                            failAttachment()
                            stopSelf()
                        }
                    }

            override fun onNotificationCancelled(
                notificationId: Int,
                dismissedByUser: Boolean,
            ) {
                if (dismissedByUser) {
                    closeFromNotification()
                } else if (shouldRestorePlaybackNotification(
                        hasAttachment = attachment != null,
                        closingFromNotification = closingFromNotification,
                        dismissedByUser = false,
                    )
                ) {
                    // Media3 can briefly cancel/recreate its notification during state or
                    // metadata/queue changes. Restore it outside the cancellation callback.
                    mainHandler.removeCallbacks(restoreNotification)
                    mainHandler.post(restoreNotification)
                }
            }
        }
        val closeActionReceiver = CloseActionReceiver(this)
        playerNotificationManager = CompactClosePlayerNotificationManager(
            context = this,
            descriptionAdapter = descriptionAdapter,
            notificationListener = notificationListener,
            closeActionReceiver = closeActionReceiver,
        )
            .apply {
                setUsePlayPauseActions(true)
                setUsePreviousAction(true)
                setUsePreviousActionInCompactView(true)
                setUseNextAction(true)
                setUseNextActionInCompactView(true)
                setUseRewindAction(false)
                setUseFastForwardAction(false)
                setUseStopAction(false)
                setUseChronometer(true)
                setColorized(true)
                setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                setPriority(NotificationCompat.PRIORITY_LOW)
            }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A foreground-service start must be acknowledged even if the user closes playback in
        // the small window between startForegroundService() and this callback. Posting the
        // bootstrap first makes that race legal on Android 12+; we can remove it immediately when
        // there is no longer an attachment.
        if (!startForegroundCompat(NOTIFICATION_ID, bootstrapNotification())) {
            failAttachment()
            foregroundStartPending = false
            stopSelf(startId)
            return START_NOT_STICKY
        }
        foregroundStartPending = false
        val playback = attachment
        if (playback == null) {
            prepareForStop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        closingFromNotification = false
        mainHandler.removeCallbacks(restoreNotification)
        attachAndInvalidate(playback)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        val current = attachment
        if (!closingFromNotification &&
            (current?.generation == hostedGeneration || current?.player !== hostedPlayer)) {
            hostedPlayer?.pause()
        }
        // Detaching Media3 can synchronously report cancellation. Do not enqueue a
        // notification restore against this service after its destruction has begun.
        closingFromNotification = true
        foregroundReady = false
        if (liveService === this) liveService = null
        mainHandler.removeCallbacks(restoreNotification)
        descriptionAdapter.release()
        playerNotificationManager.setPlayer(null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun prepareForStop() {
        closingFromNotification = true
        foregroundReady = false
        mainHandler.removeCallbacks(restoreNotification)
        if (::playerNotificationManager.isInitialized) playerNotificationManager.setPlayer(null)
    }

    private fun attachAndInvalidate(playback: Attachment) {
        if (attachment !== playback) return
        hostedGeneration = playback.generation
        hostedPlayer = playback.player
        playerNotificationManager.setMediaSessionToken(playback.mediaSession.platformToken)
        playerNotificationManager.setPlayer(playback.player)
        playerNotificationManager.invalidate()
        if (foregroundReady && attachment === playback) {
            val ready = playback.onReady
            if (ready != null) {
                attachment = playback.copy(onReady = null, onUnavailable = null)
                ready()
            }
        }
    }

    private fun closeFromNotification() {
        if (closingFromNotification) return
        closingFromNotification = true
        val closePlayback = attachment?.closePlayback
        attachment = null
        playerNotificationManager.setPlayer(null)
        closePlayback?.invoke()
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.playback_notification_channel_description)
                setShowBadge(false)
            },
        )
    }

    private fun bootstrapNotification(): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_playback)
        .setContentTitle(getString(R.string.app_name))
        .setContentText(getString(R.string.preparing_playback))
        .setContentIntent(contentIntent())
        .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .build()

    private fun startForegroundCompat(notificationId: Int, notification: Notification): Boolean =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    notificationId,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(notificationId, notification)
            }
            foregroundReady = true
            true
        } catch (error: RuntimeException) {
            // Android can restart a sticky service before the app has returned to the foreground.
            // It is illegal to promote that restart, but it must not crash the whole process.
            foregroundReady = false
            Log.w(TAG, "Playback notification restart was not allowed; waiting for foreground playback.", error)
            false
        }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private class DescriptionAdapter(
        private val service: PlaybackNotificationService,
    ) : PlayerNotificationManager.MediaDescriptionAdapter {
        private val loader = com.futo.platformplayer.compose.images.MediaArtworkLoader(service) { uri -> attachment?.artworkHeaders?.invoke(uri).orEmpty() }
        private var artworkRequest: com.google.common.util.concurrent.ListenableFuture<Bitmap>? = null
        private var artworkKey: String? = null
        private var artworkBitmap: Bitmap? = null

        override fun getCurrentContentTitle(player: Player): CharSequence =
            player.mediaMetadata.title?.takeIf(CharSequence::isNotBlank)
                ?: service.getString(R.string.app_name)

        override fun getCurrentContentText(player: Player): CharSequence =
            player.mediaMetadata.artist ?: ""

        override fun createCurrentContentIntent(player: Player): PendingIntent =
            service.contentIntent()

        override fun getCurrentLargeIcon(
            player: Player,
            callback: PlayerNotificationManager.BitmapCallback,
        ): Bitmap? {
            val artworkUri = player.mediaMetadata.artworkUri ?: return null
            val requestedMediaId = player.currentMediaItem?.mediaId
            val key = "$requestedMediaId|$artworkUri"
            if (artworkKey == key) return artworkBitmap
            artworkRequest?.cancel(true)
            artworkKey = key
            artworkBitmap = null
            val request = loader.loadBitmap(artworkUri)
            artworkRequest = request
            request.addListener({
                val bitmap = runCatching { request.get() }.getOrNull() ?: return@addListener
                service.mainHandler.post {
                    if (artworkKey == key && attachment?.player?.currentMediaItem?.mediaId == requestedMediaId) {
                        artworkBitmap = bitmap
                        callback.onBitmap(bitmap)
                    }
                }
            }, com.google.common.util.concurrent.MoreExecutors.directExecutor())
            return null
        }

        fun release() {
            artworkRequest?.cancel(true)
            artworkRequest = null
            artworkBitmap = null
            artworkKey = null
            loader.close()
        }
    }

    /** Keeps the stop/X action visible on Pixel-style compact media cards. */
    @Suppress("DEPRECATION")
    private class CompactClosePlayerNotificationManager(
        context: Context,
        descriptionAdapter: PlayerNotificationManager.MediaDescriptionAdapter,
        notificationListener: PlayerNotificationManager.NotificationListener,
        closeActionReceiver: PlayerNotificationManager.CustomActionReceiver,
    ) : PlayerNotificationManager(
        context,
        CHANNEL_ID,
        NOTIFICATION_ID,
        descriptionAdapter,
        notificationListener,
        closeActionReceiver,
        R.drawable.ic_notification_playback,
        Media3UiR.drawable.exo_notification_rewind,
        Media3UiR.drawable.exo_notification_play,
        Media3UiR.drawable.exo_notification_pause,
        R.drawable.ic_notification_close,
        Media3UiR.drawable.exo_notification_fastforward,
        Media3UiR.drawable.exo_notification_previous,
        Media3UiR.drawable.exo_notification_next,
        null,
    ) {
        override fun getActionIndicesForCompactView(
            actionNames: List<String>,
            player: Player,
        ): IntArray = buildList {
            listOf(ACTION_PREVIOUS, ACTION_NEXT, ACTION_CLOSE_NOTIFICATION).forEach { action ->
                actionNames.indexOf(action)
                    .takeIf { it >= 0 }
                    ?.let(::add)
            }
        }.take(3).toIntArray()
    }

    private class CloseActionReceiver(
        private val service: PlaybackNotificationService,
    ) : PlayerNotificationManager.CustomActionReceiver {
        override fun createCustomActions(
            context: Context,
            instanceId: Int,
        ): Map<String, NotificationCompat.Action> = mapOf(
            ACTION_CLOSE_NOTIFICATION to NotificationCompat.Action.Builder(
                R.drawable.ic_notification_close,
                context.getString(R.string.close_playback),
                PendingIntent.getBroadcast(
                    context,
                    NOTIFICATION_ID + instanceId,
                    Intent(ACTION_CLOSE_NOTIFICATION)
                        .setPackage(context.packageName)
                        .putExtra(PlayerNotificationManager.EXTRA_INSTANCE_ID, instanceId),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            ).build(),
        )

        override fun getCustomActions(player: Player): List<String> =
            listOf(ACTION_CLOSE_NOTIFICATION)

        override fun onCustomAction(player: Player, action: String, intent: Intent) {
            if (action == ACTION_CLOSE_NOTIFICATION) service.closeFromNotification()
        }
    }

    private data class Attachment(
        val generation: Long,
        val player: Player,
        val mediaSession: MediaSession,
        val closePlayback: () -> Unit,
        val artworkHeaders: (String) -> Map<String, String>,
        val onReady: (() -> Unit)? = null,
        val onUnavailable: (() -> Unit)? = null,
    )

    companion object {
        private const val TAG = "PlaybackNotification"
        private const val CHANNEL_ID = "grayjay_playback"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_CLOSE_NOTIFICATION =
            "com.futo.platformplayer.compose.action.CLOSE_PLAYBACK_NOTIFICATION"

        @Volatile
        private var attachment: Attachment? = null
        private var liveService: PlaybackNotificationService? = null
        private val attachmentGeneration = java.util.concurrent.atomic.AtomicLong(0)

        internal fun hosts(player: Player): Boolean = liveService?.foregroundReady == true && attachment?.player === player

        private fun failAttachment() {
            attachment?.let { current ->
                current.player.pause()
                current.onUnavailable?.invoke()
                if (attachment === current) attachment = current.copy(onReady = null, onUnavailable = null)
            }
        }

        fun show(
            context: Context,
            player: Player,
            mediaSession: MediaSession,
            closePlayback: () -> Unit,
            artworkHeaders: (String) -> Map<String, String> = { emptyMap() },
            onReady: (() -> Unit)? = null,
            onUnavailable: (() -> Unit)? = null,
        ) {
            attachment = Attachment(attachmentGeneration.incrementAndGet(), player, mediaSession, closePlayback, artworkHeaders, onReady, onUnavailable)
            startIfAllowed(context)
        }

        /** Reattaches the current session after queue and media-item transitions. */
        fun refresh(context: Context, owner: Player) {
            if (attachment?.player !== owner) return
            startIfAllowed(context)
        }

        fun dismiss(context: Context, owner: Player): Boolean {
            // Account imports can own another engine/player in the same process. Releasing that
            // engine must not detach the session which is playing in the UI or on Bluetooth.
            if (attachment?.player !== owner) return false
            attachment = null
            // stopService is asynchronous. A subsequent show must not reuse the dying host.
            liveService?.prepareForStop()
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            // A startForegroundService request already in the main-thread queue still needs its
            // startForeground acknowledgement. Let onStartCommand post/remove the bootstrap when
            // attachment is null; stopping it before delivery can crash the process on Android.
            if (!foregroundStartPending) {
                context.stopService(Intent(context, PlaybackNotificationService::class.java))
            }
            return true
        }

        private fun startIfAllowed(context: Context) {
            liveService?.takeIf { it.foregroundReady && !it.closingFromNotification }?.let { service ->
                attachment?.let(service::attachAndInvalidate)
                return
            }
            val alreadyPending = foregroundStartPending
            foregroundStartPending = true
            try {
                ContextCompat.startForegroundService(
                    context, Intent(context, PlaybackNotificationService::class.java),
                )
            } catch (error: RuntimeException) {
                foregroundStartPending = alreadyPending
                Log.w(TAG, "Could not start playback notification; retaining player attachment", error)
                failAttachment()
            }
        }

        private var foregroundStartPending = false

        fun toggleAttachedPlayback() {
            // Use the session wrapper so PiP follows the same STOP/Play recovery as the app.
            attachment?.mediaSession?.player?.let { player ->
                if (player.playWhenReady && player.playbackState != Player.STATE_IDLE &&
                    player.playbackState != Player.STATE_ENDED) player.pause() else player.play()
            }
        }
    }
}

internal fun shouldRestorePlaybackNotification(
    hasAttachment: Boolean,
    closingFromNotification: Boolean,
    dismissedByUser: Boolean,
): Boolean = hasAttachment && !closingFromNotification && !dismissedByUser

internal fun canRebuildPlaybackNotification(mediaItemCount: Int, state: Int): Boolean =
    mediaItemCount > 0 && state != Player.STATE_IDLE
