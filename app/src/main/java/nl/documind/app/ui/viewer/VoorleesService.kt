package nl.documind.app.ui.viewer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.MainActivity
import nl.documind.app.R

/**
 * Laat het voorlezen doorgaan als DocuMind niet in beeld is (Android 17 dempt geluid van apps op de achtergrond zonder
 * zo'n dienst), met bediening in de meldingen, op het vergrendelscherm en met de knop van een koptelefoon.
 * Pauzeert bij een telefoontje, bij ander geluid en als de koptelefoon losgaat. De [Voorlezer] zelf doet het lezen.
 */
class VoorleesService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val voorlezer by lazy { (application as DocuMindApp).container.voorlezer }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val wakker by lazy { getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DocuMind:voorlezen").apply { setReferenceCounted(false) } }
    private lateinit var sessie: MediaSession
    private var laatsteStart = 0
    private var heeftFocus = false
    /** Gepauzeerd door een ander geluid: daarna vanzelf verder. */
    private var hervatStraks = false

    private val focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            // Zachter lezen onder een ander geluid is niet te volgen: dan liever even stil
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { wat ->
                when (wat) {
                    AudioManager.AUDIOFOCUS_GAIN -> if (hervatStraks) { hervatStraks = false; voorlezer.hervat() }
                    AudioManager.AUDIOFOCUS_LOSS -> { heeftFocus = false; hervatStraks = false; voorlezer.pauzeer() }
                    else -> if (voorlezer.status.value.speelt) { hervatStraks = true; voorlezer.pauzeer() }
                }
            }.build()
    }

    /** Koptelefoon of bluetooth losgekoppeld: niet ineens hardop verder. */
    private val losgekoppeld = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { hervatStraks = false; voorlezer.pauzeer() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(KANAAL, getString(R.string.voorlezen), NotificationManager.IMPORTANCE_LOW))
        sessie = MediaSession(this, "DocuMind").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = voorlezer.hervat()
                override fun onPause() { hervatStraks = false; voorlezer.pauzeer() }
                override fun onStop() = voorlezer.stop()
                override fun onSkipToNext() = voorlezer.spring(1)
                override fun onSkipToPrevious() = voorlezer.spring(-1)
                override fun onCustomAction(action: String, extras: Bundle?) { if (action == STOPPEN) voorlezer.stop() }
            })
            isActive = true
        }
        registerReceiver(losgekoppeld, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val eerste = laatsteStart == 0
        laatsteStart = startId
        toon(voorlezer.status.value)
        if (eerste) scope.launch {
            // Alleen wat de melding laat zien, niet elk woord
            voorlezer.status.map { it.copy(zin = "", zinNr = -1, woord = -1, timer = 0) }.distinctUntilChanged().collectLatest(::volg)
        }
        return START_NOT_STICKY
    }

    private suspend fun volg(s: VoorleesStatus) {
        if (!s.bezig) { klaar(); return }
        if (s.speelt && !heeftFocus) {
            heeftFocus = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            // Bijvoorbeeld tijdens een telefoongesprek
            if (!heeftFocus) { voorlezer.pauzeer(); return }
        }
        // Elke pagina opnieuw: loopt er iets vast, dan houdt de app de telefoon niet eindeloos wakker
        if (s.speelt) wakker.acquire(WAKKER_MS) else if (wakker.isHeld) wakker.release()
        toon(s)
        if (!s.speelt) { delay(PAUZE_MS); klaar() }
    }

    /** Alleen echt stoppen als er intussen niet opnieuw gestart is. */
    private fun klaar() { stopSelf(laatsteStart) }

    private fun toon(s: VoorleesStatus) {
        val tekst = if (s.los != null) getString(s.los.soort) else if (s.pagina >= 0) getString(R.string.voorlezen_pagina, s.pagina + 1) else getString(R.string.voorlezen_starten)
        sessie.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, s.titel).putString(MediaMetadata.METADATA_KEY_ARTIST, tekst).build())
        sessie.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .addCustomAction(PlaybackState.CustomAction.Builder(STOPPEN, getString(R.string.voorlezen_stoppen), R.drawable.ic_sluiten).build())
                .setState(if (s.speelt) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (s.speelt) s.snelheid else 0f)
                .build()
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).putExtra(MainActivity.OPEN_DOCUMENT, s.documentId).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val melding = Notification.Builder(this, KANAAL)
            .setSmallIcon(Icon.createWithResource(this, R.drawable.ic_luisteren))
            .setContentTitle(s.titel).setContentText(tekst).setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(Notification.MediaStyle().setMediaSession(sessie.sessionToken))
            .build()
        startForeground(MELDING_ID, melding, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }

    override fun onDestroy() {
        scope.cancel()
        unregisterReceiver(losgekoppeld)
        audio.abandonAudioFocusRequest(focus)
        if (wakker.isHeld) wakker.release()
        sessie.release()
        voorlezer.geefStemVrij()
        super.onDestroy()
    }

    companion object {
        private const val KANAAL = "voorlezen"
        private const val STOPPEN = "stoppen"
        private const val MELDING_ID = 900_001
        /** Langer op pauze: melding weg en geheugen vrij. In het document kun je dan nog steeds verder. */
        private const val PAUZE_MS = 10 * 60_000L
        private const val WAKKER_MS = 30 * 60_000L

        /** Alleen aanroepen terwijl de app in beeld is (eis van Android). */
        fun start(context: Context) { context.startForegroundService(Intent(context, VoorleesService::class.java)) }
    }
}
