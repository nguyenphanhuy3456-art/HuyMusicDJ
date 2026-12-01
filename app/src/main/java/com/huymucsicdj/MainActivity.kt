package com.huymusicdj

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var contentTab1: View
    private lateinit var contentTab2: View
    private lateinit var contentTab3: View

    private var mediaPlayer: MediaPlayer? = null
    private var bassBoost: BassBoost? = null
    private var equalizer: Equalizer? = null

    private lateinit var djSampler: DjSampler
    private lateinit var historyStore: HistoryStore

    private var uploadedCount = 0
    private var currentTrackName = ""

    private var bassValue = 0.5f
    private var trebleValue = 0.5f
    private var speedValue = 0.5f
    private var volumeValue = 1.0f

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) handlePickedAudio(uri) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { g ->
        if (!g) Toast.makeText(this, "Cần quyền đọc nhạc", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        djSampler = DjSampler(this)
        historyStore = HistoryStore(this)
        uploadedCount = historyStore.getUploadCount()

        contentTab1 = findViewById(R.id.contentTab1)
        contentTab2 = findViewById(R.id.contentTab2)
        contentTab3 = findViewById(R.id.contentTab3)

        findViewById<Button>(R.id.tab1Button).setOnClickListener { selectTab(1) }
        findViewById<Button>(R.id.tab2Button).setOnClickListener { selectTab(2) }
        findViewById<Button>(R.id.tab3Button).setOnClickListener { selectTab(3) }

        selectTab(1)
        updateStats()
        setupTab1()
        setupTab2()
        setupKnobs()
        refreshHistoryTab()
        findViewById<Button>(R.id.clearHistoryButton).setOnClickListener {
            historyStore.clearHistory(); refreshHistoryTab()
        }
        requestPermissionIfNeeded()
    }

    private fun requestPermissionIfNeeded() {
        val perm = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED)
            permissionLauncher.launch(perm)
    }

    private fun selectTab(i: Int) {
        contentTab1.visibility = if (i == 1) View.VISIBLE else View.GONE
        contentTab2.visibility = if (i == 2) View.VISIBLE else View.GONE
        contentTab3.visibility = if (i == 3) View.VISIBLE else View.GONE
    }

    private fun setupTab1() {
        findViewById<Button>(R.id.uploadButton).setOnClickListener {
            pickAudioLauncher.launch(arrayOf("audio/*"))
        }
    }

    private fun handlePickedAudio(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {}

        currentTrackName = getFileName(uri)
        uploadedCount++
        historyStore.setUploadCount(uploadedCount)
        updateStats()
        playTrack(uri)
        Toast.makeText(this, "Đã thêm: $currentTrackName", Toast.LENGTH_LONG).show()
        selectTab(2)
    }

    private fun getFileName(uri: Uri): String {
        var name = "Unknown"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
        }
        return name
    }

    private fun updateStats() {
        findViewById<TextView>(R.id.statsText).text = "Đã tải lên: $uploadedCount bài"
    }

    private fun playTrack(uri: Uri) {
        releasePlayer()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(this@MainActivity, uri)
                prepare()
                start()
            }
            findViewById<TextView>(R.id.currentTrackLabel).text = "Đang phát: $currentTrackName"
            findViewById<Button>(R.id.playPauseButton).text = "TẠM DỪNG"
            historyStore.addHistory(currentTrackName)
            refreshHistoryTab()
            applyAllEffects()
        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi phát nhạc: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // ================== PAD DJ ==================

    private fun setupTab2() {
        findViewById<Button>(R.id.playPauseButton).setOnClickListener { v ->
            val btn = v as Button
            mediaPlayer?.let {
                if (it.isPlaying) { it.pause(); btn.text = "PHÁT" }
                else { it.start(); btn.text = "TẠM DỪNG" }
            }
        }
        findViewById<Button>(R.id.padKick).setOnClickListener    { djSampler.play("kick") }
        findViewById<Button>(R.id.padSnare).setOnClickListener   { djSampler.play("snare") }
        findViewById<Button>(R.id.padHat).setOnClickListener     { djSampler.play("hat") }
        findViewById<Button>(R.id.padHorn).setOnClickListener    { djSampler.play("horn") }
        findViewById<Button>(R.id.padRiser).setOnClickListener   { djSampler.play("riser") }
        findViewById<Button>(R.id.padDrop).setOnClickListener    { djSampler.play("drop") }
        findViewById<Button>(R.id.padEcho).setOnClickListener    { djSampler.play("echo") }
        findViewById<Button>(R.id.padScratch).setOnClickListener { djSampler.play("scratch") }
    }

    // ================== NÚM VẶN ==================

    private fun setupKnobs() {
        val kBass = findViewById<RotaryKnob>(R.id.knobBass)
        kBass.label = "BASS"
        kBass.value = bassValue
        kBass.displayValue = "${(bassValue * 10).toInt()}"
        kBass.onValueChanged = { v ->
            bassValue = v
            kBass.displayValue = "${(v * 10).toInt()}"
            applyBass()
        }

        val kTreble = findViewById<RotaryKnob>(R.id.knobTreble)
        kTreble.label = "TREBLE"
        kTreble.value = trebleValue
        kTreble.displayValue = "${((trebleValue - 0.5f) * 20).toInt()}"
        kTreble.onValueChanged = { v ->
            trebleValue = v
            kTreble.displayValue = "${((v - 0.5f) * 20).toInt()}"
            applyTreble()
        }

        val kSpeed = findViewById<RotaryKnob>(R.id.knobSpeed)
        kSpeed.label = "SPEED"
        kSpeed.value = speedValue
        kSpeed.displayValue = String.format(Locale.US, "%.1fx", 0.5f + speedValue * 1.5f)
        kSpeed.onValueChanged = { v ->
            speedValue = v
            kSpeed.displayValue = String.format(Locale.US, "%.1fx", 0.5f + v * 1.5f)
            applySpeed()
        }

        val kVol = findViewById<RotaryKnob>(R.id.knobVolume)
        kVol.label = "VOLUME"
        kVol.value = volumeValue
        kVol.displayValue = "${(volumeValue * 10).toInt()}"
        kVol.onValueChanged = { v ->
            volumeValue = v
            kVol.displayValue = "${(v * 10).toInt()}"
            applyVolume()
        }
    }

    private fun applyAllEffects() {
        applyBass(); applyTreble(); applySpeed(); applyVolume()
    }

    private fun applyBass() {
        val mp = mediaPlayer ?: return
        try {
            if (bassBoost == null)
                bassBoost = BassBoost(0, mp.audioSessionId).apply { enabled = true }
            bassBoost?.setStrength((bassValue * 1000).toInt().toShort())
        } catch (_: Exception) {}
    }

    private fun applyTreble() {
        val mp = mediaPlayer ?: return
        try {
            if (equalizer == null)
                equalizer = Equalizer(0, mp.audioSessionId).apply { enabled = true }
            val eq = equalizer ?: return
            val band = (eq.numberOfBands - 1).toShort()
            val range = eq.bandLevelRange
            val level = (range[0] + (range[1] - range[0]) * trebleValue)
                .toInt().toShort()
            eq.setBandLevel(band, level)
        } catch (_: Exception) {}
    }

    private fun applySpeed() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val mp = mediaPlayer ?: return
        try {
            val p = mp.playbackParams
            p.speed = (0.5f + speedValue * 1.5f).coerceIn(0.5f, 2.0f)
            mp.playbackParams = p
        } catch (_: Exception) {}
    }

    private fun applyVolume() {
        mediaPlayer?.setVolume(volumeValue, volumeValue)
    }

    // ================== LỊCH SỬ ==================

    private fun refreshHistoryTab() {
        val c = findViewById<LinearLayout>(R.id.historyContainer) ?: return
        c.removeAllViews()
        val list = historyStore.getHistory()
        if (list.isEmpty()) {
            c.addView(TextView(this).apply {
                text = "Chưa có bài nào được sử dụng"
                setTextColor(0xFFAAAAAA.toInt())
                setPadding(16, 16, 16, 16)
            })
            return
        }
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        for (item in list) {
            c.addView(TextView(this).apply {
                text = "🎵 ${item.name}\n${fmt.format(Date(item.timestamp))}"
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(16, 16, 16, 16)
                textSize = 14f
                setBackgroundColor(0xFF1A1A1A.toInt())
            })
        }
    }

    // ================== VÒNG ĐỜI ==================

    private fun releasePlayer() {
        try { bassBoost?.release(); equalizer?.release() } catch (_: Exception) {}
        bassBoost = null; equalizer = null
        mediaPlayer?.release(); mediaPlayer = null
    }

    override fun onDestroy() {
        super.onDestroy()
        releasePlayer()
        djSampler.release()
    }
}
