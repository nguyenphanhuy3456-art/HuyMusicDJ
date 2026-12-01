package com.huymusicdj

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import kotlin.math.*

class DjSampler(private val context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(16)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        ).build()

    private val samples = mutableMapOf<String, Int>()
    private val SR = 44100

    init {
        loadSample("kick",    { synthKick() })
        loadSample("snare",   { synthSnare() })
        loadSample("hat",     { synthHat() })
        loadSample("horn",    { synthHorn() })
        loadSample("riser",   { synthSweep(200f, 3000f, 0.8f) })
        loadSample("drop",    { synthSweep(1200f, 40f, 0.6f) })
        loadSample("echo",    { synthEchoHit() })
        loadSample("scratch", { synthScratch() })
    }

    private fun loadSample(name: String, synthFallback: () -> ShortArray) {
        val resId = context.resources.getIdentifier(
            "dj_$name", "raw", context.packageName
        )
        if (resId != 0) {
            samples[name] = soundPool.load(context, resId, 1)
        } else {
            val f = File(context.cacheDir, "dj_$name.wav")
            writeWav(f, synthFallback())
            samples[name] = soundPool.load(f.absolutePath, 1)
        }
    }

    fun play(name: String, volume: Float = 1f) {
        samples[name]?.let { soundPool.play(it, volume, volume, 1, 0, 1f) }
    }

    fun release() { soundPool.release() }

    // ---------- FALLBACK SYNTH ----------

    private fun synthKick(): ShortArray {
        val n = (SR * 0.35f).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / SR
            val env = exp(-t * 12f)
            val freq = 60f + 140f * exp(-t * 30f)
            (sin(2.0 * PI * freq * t).toFloat() * env * 30000)
                .toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun synthSnare(): ShortArray {
        val n = (SR * 0.2f).toInt(); val rnd = java.util.Random(42)
        return ShortArray(n) { i ->
            val t = i.toFloat() / SR
            val env = exp(-t * 18f)
            val noise = rnd.nextFloat() * 2f - 1f
            val tone = sin(2.0 * PI * 180.0 * t).toFloat() * 0.3f
            ((noise + tone) * env * 25000).toInt()
                .coerceIn(-32768, 32767).toShort()
        }
    }

    private fun synthHat(): ShortArray {
        val n = (SR * 0.08f).toInt(); val rnd = java.util.Random(7)
        return ShortArray(n) { i ->
            val env = exp(-i.toFloat() / SR * 45f)
            ((rnd.nextFloat() * 2f - 1f) * env * 18000)
                .toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun synthHorn(): ShortArray {
        val n = (SR * 0.6f).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / SR
            var env = if (t < 0.05f) t / 0.05f else exp(-(t - 0.05f) * 3f)
            if (t > 0.5f) env *= (0.6f - t) / 0.1f
            val s1 = 2.0 * ((220.0 * t) % 1.0) - 1.0
            val s2 = 2.0 * ((330.0 * t) % 1.0) - 1.0
            ((s1 + s2) * 0.5 * env * 22000).toInt()
                .coerceIn(-32768, 32767).toShort()
        }
    }

    private fun synthSweep(f0: Float, f1: Float, dur: Float): ShortArray {
        val n = (SR * dur).toInt()
        return ShortArray(n) { i ->
            val t = i.toFloat() / SR
            val prog = t / dur
            val freq = f0 * (f1 / f0).pow(prog)
            val phase = 2.0 * PI * freq * t
            (sin(phase).toFloat() * sin(PI * prog).toFloat() * 26000)
                .toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun synthEchoHit(): ShortArray {
        val base = synthKick()
        val n = base.size + (SR * 0.4f).toInt()
        val out = ShortArray(n)
        for (i in base.indices) out[i] = base[i]
        for (i in base.indices) {
            val idx = i + (SR * 0.18f).toInt()
            if (idx < n) out[idx] = (out[idx] + base[i] / 3).toInt()
                .coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    private fun synthScratch(): ShortArray {
        val n = (SR * 0.4f).toInt(); val rnd = java.util.Random(99)
        return ShortArray(n) { i ->
            val t = i.toFloat() / SR
            val modFreq = 25f + 15f * sin(t * 30.0).toFloat()
            val env = sin(PI * (t / 0.4f)).toFloat()
            val noise = rnd.nextFloat() * 2f - 1f
            val tone = sin(2.0 * PI * modFreq * t).toFloat()
            ((noise * 0.5f + tone * 0.5f) * env * 22000)
                .toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun writeWav(file: File, data: ShortArray) {
        val dataSize = data.size * 2
        val out = java.io.DataOutputStream(file.outputStream().buffered())
        out.writeBytes("RIFF"); writeIntLE(out, 36 + dataSize)
        out.writeBytes("WAVE"); out.writeBytes("fmt ")
        writeIntLE(out, 16); writeShortLE(out, 1); writeShortLE(out, 1)
        writeIntLE(out, SR); writeIntLE(out, SR * 2)
        writeShortLE(out, 2); writeShortLE(out, 16)
        out.writeBytes("data"); writeIntLE(out, dataSize)
        for (s in data) {
            out.write(s.toInt() and 0xFF)
            out.write((s.toInt() shr 8) and 0xFF)
        }
        out.close()
    }

    private fun writeIntLE(o: java.io.DataOutputStream, v: Int) {
        o.write(v and 0xFF); o.write((v shr 8) and 0xFF)
        o.write((v shr 16) and 0xFF); o.write((v shr 24) and 0xFF)
    }

    private fun writeShortLE(o: java.io.DataOutputStream, v: Int) {
        o.write(v and 0xFF); o.write((v shr 8) and 0xFF)
    }
}
