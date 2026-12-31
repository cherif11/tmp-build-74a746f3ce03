package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class FlightAudioMode {
    NONE,
    NORMAL_DIVE,
    SUPER_DIVE
}

/**
 * Arcade audio engine backed by SoundPool: play() is non-blocking and low
 * latency, so effects never stall the game/UI thread. All PCM is synthesized
 * once on a background dispatcher, written as WAV files to the cache dir,
 * and loaded into the pool.
 */
class ArcadeSoundEngine(context: Context) {

    private enum class Sfx(val maxVolume: Float) {
        SMASH(0.64f), SMASH_ALT(0.64f), SUPER_SMASH(0.78f), WHOOSH(0.36f),
        COMBO(0.66f), CRASH(0.78f), VICTORY(0.72f), LASER(0.62f),
        VILLAIN(0.72f), CIVILIAN(0.68f), COIN(0.22f), HERO(0.54f),
        CLICK(0.32f), FINAL_BLOW(0.9f), RESCUE(0.7f), FLIGHT_NORMAL(1f), FLIGHT_SUPER(1f)
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    private val flightLock = Any()

    @Volatile private var released = false
    @Volatile private var isPrewarmed = false
    @Volatile private var isPrewarming = false

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) setFlightMode(FlightAudioMode.NONE)
        }

    @Volatile
    var volume: Float = 0.85f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            field = clamped
            val targetBase = when (desiredFlightMode) {
                FlightAudioMode.SUPER_DIVE -> 0.27f
                FlightAudioMode.NORMAL_DIVE -> 0.16f
                FlightAudioMode.NONE -> 0f
            }
            val scaled = targetBase * clamped
            synchronized(flightLock) {
                if (activeFlightStreamId != 0) {
                    runCatching { soundPool?.setVolume(activeFlightStreamId, scaled, scaled) }
                    activeFlightVolume = scaled
                }
            }
        }

    @Volatile private var desiredFlightMode = FlightAudioMode.NONE
    private var activeFlightStreamId = 0
    private var activeFlightSfx: Sfx? = null
    private var activeFlightVolume = 0f
    private var flightFadeJob: Job? = null

    @Volatile private var smashAltToggle = false
    @Volatile private var lastSmashSoundNs = 0L
    @Volatile private var lastLaserSoundNs = 0L
    @Volatile private var lastWhooshSoundNs = 0L
    @Volatile private var lastCoinSoundNs = 0L

    private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<Sfx, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

    init { prewarm() }

    fun ensureReady() {
        if (!released && !isPrewarmed) prewarm()
    }

    private fun prewarm() {
        if (isPrewarming) return
        isPrewarming = true
        scope.launch {
            try {
                if (released || isPrewarmed) return@launch
                val samples = mapOf(
                    Sfx.SMASH to synthesizeSmash(superHit = false, pitchMul = 1.0f),
                    Sfx.SMASH_ALT to synthesizeSmash(superHit = false, pitchMul = 1.12f),
                    Sfx.SUPER_SMASH to synthesizeSmash(superHit = true, pitchMul = 1.0f),
                    Sfx.WHOOSH to synthesizeWhoosh(),
                    Sfx.COMBO to synthesizeChime(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)),
                    Sfx.CRASH to synthesizeCrash(),
                    Sfx.VICTORY to synthesizeVictoryFanfare(),
                    Sfx.LASER to synthesizeLaserBlast(),
                    Sfx.VILLAIN to synthesizeVillainLaugh(),
                    Sfx.CIVILIAN to synthesizeCivilianCry(),
                    Sfx.COIN to synthesizeCoinPickup(),
                    Sfx.HERO to synthesizeChime(floatArrayOf(440f, 554.37f, 659.25f)),
                    Sfx.CLICK to synthesizeUiClick(),
                    Sfx.FINAL_BLOW to synthesizeFinalBlow(),
                    Sfx.RESCUE to synthesizeRescueChime(),
                    Sfx.FLIGHT_NORMAL to synthesizeFlightLoop(isSuper = false),
                    Sfx.FLIGHT_SUPER to synthesizeFlightLoop(isSuper = true)
                )
                if (released) return@launch
                val dir = File(appContext.cacheDir, "sfx").apply { mkdirs() }
                val pool = SoundPool.Builder()
                    .setMaxStreams(12)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) loadedIds.add(sampleId)
                }
                soundPool = pool
                for ((sfx, pcm) in samples) {
                    val id = if (sfx == Sfx.SMASH || sfx == Sfx.SMASH_ALT || sfx == Sfx.SUPER_SMASH) {
                        pool.load(appContext, R.raw.rock_smash, 1)
                    } else {
                        val file = File(dir, sfx.name.lowercase() + ".wav")
                        writeWav(file, pcm)
                        pool.load(file.absolutePath, 1)
                    }
                    if (id != 0) soundIds[sfx] = id
                }
                isPrewarmed = soundIds.isNotEmpty()
            } finally {
                isPrewarming = false
            }
        }
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataBytes = samples.size * 2
        FileOutputStream(file).use { out ->
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
            }
            out.write("RIFF".toByteArray()); writeIntLE(36 + dataBytes)
            out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray()); writeIntLE(16)
            writeShortLE(1); writeShortLE(1)
            writeIntLE(sampleRate); writeIntLE(sampleRate * 2)
            writeShortLE(2); writeShortLE(16)
            out.write("data".toByteArray()); writeIntLE(dataBytes)
            val buffer = ByteArray(8192)
            var offset = 0
            for (sample in samples) {
                val v = sample.toInt()
                buffer[offset++] = (v and 0xFF).toByte()
                buffer[offset++] = ((v shr 8) and 0xFF).toByte()
                if (offset == buffer.size) { out.write(buffer); offset = 0 }
            }
            if (offset > 0) out.write(buffer, 0, offset)
        }
    }

    private fun playSfx(sfx: Sfx) {
        if (released || !enabled || volume <= 0.005f) return
        val pool = soundPool
        val id = soundIds[sfx]
        if (pool == null || id == null || id !in loadedIds) {
            ensureReady()
            scope.launch {
                delay(700L)
                if (!released && enabled) {
                    val retryId = soundIds[sfx]
                    if (retryId != null && retryId in loadedIds) {
                        val gain = (sfx.maxVolume * volume).coerceIn(0f, 1f)
                        soundPool?.play(retryId, gain, gain, 1, 0, 1f)
                    }
                }
            }
            return
        }
        val gain = (sfx.maxVolume * volume).coerceIn(0f, 1f)
        val rate = when (sfx) {
            Sfx.SMASH_ALT -> 1.12f
            Sfx.SUPER_SMASH -> 0.82f
            else -> 1f
        }
        pool.play(id, gain, gain, 1, 0, rate)
    }

    fun setFlightMode(mode: FlightAudioMode) {
        val target = if (enabled) mode else FlightAudioMode.NONE
        if (target == desiredFlightMode) return
        desiredFlightMode = target
        flightFadeJob?.cancel()
        flightFadeJob = scope.launch {
            if (target == FlightAudioMode.NONE || !enabled) {
                val streamId: Int
                val startVol: Float
                synchronized(flightLock) {
                    streamId = activeFlightStreamId
                    startVol = activeFlightVolume
                }
                if (streamId != 0 && startVol > 0.005f) {
                    val steps = 12
                    for (i in 1..steps) {
                        if (desiredFlightMode != FlightAudioMode.NONE) return@launch
                        val remaining = 1f - (i.toFloat() / steps)
                        val vol = startVol * remaining * remaining
                        runCatching { soundPool?.setVolume(streamId, vol, vol) }
                        synchronized(flightLock) {
                            if (activeFlightStreamId == streamId) activeFlightVolume = vol
                        }
                        delay(18L)
                    }
                }
                synchronized(flightLock) {
                    if (desiredFlightMode == FlightAudioMode.NONE) stopFlightLocked()
                }
                return@launch
            }
            val baseTargetVol = if (target == FlightAudioMode.SUPER_DIVE) 0.27f else 0.16f
            val targetVol = baseTargetVol * volume
            val sfx = if (target == FlightAudioMode.SUPER_DIVE) Sfx.FLIGHT_SUPER else Sfx.FLIGHT_NORMAL
            val streamId = synchronized(flightLock) {
                if (desiredFlightMode != target) return@synchronized 0
                if (activeFlightSfx == sfx && activeFlightStreamId != 0) {
                    return@synchronized activeFlightStreamId
                }
                stopFlightLocked()
                val pool = soundPool ?: return@synchronized 0
                val id = soundIds[sfx] ?: return@synchronized 0
                if (id !in loadedIds) return@synchronized 0
                val sid = pool.play(id, 0.02f, 0.02f, 1, -1, 1f)
                if (sid != 0) {
                    activeFlightStreamId = sid
                    activeFlightSfx = sfx
                    activeFlightVolume = 0.02f
                }
                sid
            }
            if (streamId == 0) return@launch
            val inSteps = 6
            for (i in 1..inSteps) {
                if (desiredFlightMode != target) return@launch
                val vol = targetVol * (i.toFloat() / inSteps)
                runCatching { soundPool?.setVolume(streamId, vol, vol) }
                synchronized(flightLock) {
                    if (activeFlightStreamId == streamId) activeFlightVolume = vol
                }
                delay(18L)
            }
        }
    }

    private fun stopFlightLocked() {
        if (activeFlightStreamId != 0) {
            runCatching { soundPool?.stop(activeFlightStreamId) }
        }
        activeFlightStreamId = 0
        activeFlightSfx = null
        activeFlightVolume = 0f
    }

    fun playSmash(isSuper: Boolean) {
        if (!enabled || volume <= 0.005f) return
        val nowNs = System.nanoTime()
        if (nowNs - lastSmashSoundNs < 38_000_000L) return
        lastSmashSoundNs = nowNs
        val useAlt = if (isSuper) false else { smashAltToggle = !smashAltToggle; smashAltToggle }
        playSfx(if (isSuper) Sfx.SUPER_SMASH else if (useAlt) Sfx.SMASH_ALT else Sfx.SMASH)
    }

    fun playWhoosh() {
        if (!enabled || volume <= 0.005f) return
        val nowNs = System.nanoTime()
        if (nowNs - lastWhooshSoundNs < 55_000_000L) return
        lastWhooshSoundNs = nowNs
        playSfx(Sfx.WHOOSH)
    }

    fun playLaserBlast() {
        if (!enabled || volume <= 0.005f) return
        val nowNs = System.nanoTime()
        if (nowNs - lastLaserSoundNs < 45_000_000L) return
        lastLaserSoundNs = nowNs
        playSfx(Sfx.LASER)
    }

    fun playComboPowerUp() = playSfx(Sfx.COMBO)
    fun playCrash() = playSfx(Sfx.CRASH)
    fun playVictory() = playSfx(Sfx.VICTORY)
    fun playVillainLaugh() = playSfx(Sfx.VILLAIN)
    fun playCivilianCry() = playSfx(Sfx.CIVILIAN)

    fun playCoinPickup() {
        if (!enabled || volume <= 0.005f) return
        val nowNs = System.nanoTime()
        if (nowNs - lastCoinSoundNs < 65_000_000L) return
        lastCoinSoundNs = nowNs
        playSfx(Sfx.COIN)
    }

    fun playHeroCallout() = playSfx(Sfx.HERO)
    fun playFinalBlow() = playSfx(Sfx.FINAL_BLOW)
    fun playRescue() = playSfx(Sfx.RESCUE)
    fun playUiClick() = playSfx(Sfx.CLICK)

    private fun synthesizeFinalBlow(): ShortArray {
        val count = (sampleRate * 0.9f).toInt()
        val out = ShortArray(count)
        val rng = Random(1234)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 4.5f)
            val freq = 160f * exp(-t * 6f) + 36f
            phase += 2.0 * PI * freq / sampleRate
            val boom = sin(phase).toFloat() * 0.95f
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.6f + noise * 0.4f
            val crunch = lp * exp(-t * 10f) * 0.7f
            val sample = ((boom + crunch) * env * 30000f).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeRescueChime(): ShortArray {
        val notes = floatArrayOf(659.25f, 783.99f, 987.77f, 1318.5f)
        val noteDur = 0.11f
        val totalDur = notes.size * noteDur + 0.35f
        val count = (sampleRate * totalDur).toInt()
        val out = ShortArray(count)
        for (nIdx in notes.indices) {
            val start = (nIdx * noteDur * sampleRate).toInt()
            for (i in start until count) {
                val t = (i - start).toFloat() / sampleRate
                val env = exp(-t * 6f)
                val tone = sin(2.0 * PI * notes[nIdx] * t).toFloat() * 0.6f +
                    sin(2.0 * PI * notes[nIdx] * 2 * t).toFloat() * 0.2f
                val mixed = out[i].toInt() + (tone * env * 16000f).toInt()
                out[i] = mixed.coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    private fun synthesizeFlightLoop(isSuper: Boolean): ShortArray {
        val count = sampleRate // 1.0 second exact for integer-Hz phase lock
        val overlap = 2048
        val rawNoise = FloatArray(count + overlap)
        val rng = Random(if (isSuper) 701 else 307)
        var lp1 = 0f
        var lp2 = 0f
        val smooth = if (isSuper) 0.16f else 0.10f
        for (i in rawNoise.indices) {
            val white = rng.nextFloat() * 2f - 1f
            lp1 = lp1 * (1f - smooth) + white * smooth
            lp2 = lp2 * 0.85f + lp1 * 0.15f
            rawNoise[i] = lp2
        }

        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val windSample = if (i < overlap) {
                val w = i.toFloat() / overlap
                rawNoise[i] * w + rawNoise[count + i] * (1f - w)
            } else {
                rawNoise[i]
            }

            val wave = if (isSuper) {
                val swell = 0.84f + 0.16f * sin(2.0 * PI * 3.0 * t).toFloat()
                val jetCore = 0.42f * sin(2.0 * PI * 96.0 * t).toFloat() +
                    0.28f * sin(2.0 * PI * 192.0 * t).toFloat() +
                    0.16f * sin(2.0 * PI * 384.0 * t).toFloat()
                val turbineShimmer = 0.10f * sin(2.0 * PI * 576.0 * t).toFloat()
                (windSample * 2.15f + jetCore + turbineShimmer) * swell * 15500f
            } else {
                val swell = 0.88f + 0.12f * sin(2.0 * PI * 2.0 * t).toFloat()
                val airHum = 0.24f * sin(2.0 * PI * 72.0 * t).toFloat() +
                    0.12f * sin(2.0 * PI * 144.0 * t).toFloat()
                (windSample * 1.75f + airHum) * swell * 11000f
            }
            out[i] = wave.toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeLaserBlast(): ShortArray {
        val dur = 0.16f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 15f)
            val freq = 240.0 + 980.0 * exp(-t * 18.0)
            phase += 2.0 * PI * freq / sampleRate
            val beam = sin(phase).toFloat() * 0.7f + sin(phase * 2.0).toFloat() * 0.28f
            val sub = sin(2.0 * PI * 130.0 * t).toFloat() * 0.35f * exp(-t * 22f)
            val sample = ((beam + sub) * env * 22000f).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeSmash(superHit: Boolean, pitchMul: Float = 1f): ShortArray {
        val durationSec = if (superHit) 0.24f else 0.17f
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(if (superHit) 99 else (42 + (pitchMul * 100).toInt()))
        val baseFreq = (if (superHit) 195f else 155f) * pitchMul
        var lpCrack = 0f
        var bodyPhase = 0.0
        var subPhase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * if (superHit) 13.5f else 18.5f)
            val freq = baseFreq * exp(-t * 10f) + 52f
            bodyPhase += 2.0 * PI * freq / sampleRate
            val subFreq = (if (superHit) 92f else 78f) * exp(-t * 8f) + 38f
            subPhase += 2.0 * PI * subFreq / sampleRate
            val punch = sin(bodyPhase).toFloat() * 0.62f + sin(subPhase).toFloat() * 0.45f * exp(-t * 11f)
            val rawNoise = rng.nextFloat() * 2f - 1f
            lpCrack = lpCrack * 0.48f + rawNoise * 0.52f
            val crack = (rawNoise - lpCrack * 0.45f) * exp(-t * 32f) * (if (superHit) 0.68f else 0.58f)
            val shimmer = if (superHit) {
                (sin(2.0 * PI * 660.0 * t).toFloat() * 0.24f +
                    sin(2.0 * PI * 990.0 * t).toFloat() * 0.18f) * exp(-t * 12f)
            } else {
                sin(2.0 * PI * (480.0 * pitchMul) * t).toFloat() * 0.16f * exp(-t * 28f)
            }
            val sample = ((punch + crack + shimmer) * env * 25000f).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeWhoosh(): ShortArray {
        val count = (sampleRate * 0.13f).toInt()
        val out = ShortArray(count)
        val rng = Random(7)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / 0.13f) * PI).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.74f + noise * 0.26f
            val tone = sin(2.0 * PI * (360.0 + t * 1650.0) * t).toFloat() * 0.28f
            val sample = ((lp * 0.72f + tone) * env * 15500f).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeCrash(): ShortArray {
        val count = (sampleRate * 0.38f).toInt()
        val out = ShortArray(count)
        val rng = Random(13)
        var phase = 0.0
        var subPhase = 0.0
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 8.5f)
            val freq = (145f - t * 220f).coerceAtLeast(38f)
            phase += 2.0 * PI * freq / sampleRate
            subPhase += 2.0 * PI * (72f * exp(-t * 6f) + 28f) / sampleRate
            val buzz = sin(phase).toFloat() * 0.50f + sin(phase * 2.0).toFloat() * 0.24f + sin(subPhase).toFloat() * 0.42f
            val rawNoise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.55f + rawNoise * 0.45f
            val crunch = (rawNoise * 0.42f + lp * 0.48f) * exp(-t * 14f)
            val sample = ((buzz + crunch) * env * 26000f).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeUiClick(): ShortArray {
        val dur = 0.055f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 58f)
            val freq = 520.0 + 480.0 * exp(-t * 36.0)
            phase += 2.0 * PI * freq / sampleRate
            val sample = (sin(phase).toFloat() * env * 19000f).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeChime(notes: FloatArray): ShortArray {
        val noteDur = 0.075f
        val totalDur = notes.size * noteDur + 0.14f
        val count = (sampleRate * totalDur).toInt()
        val out = ShortArray(count)
        for (nIdx in notes.indices) {
            val startSample = (nIdx * noteDur * sampleRate).toInt()
            val noteFreq = notes[nIdx]
            for (i in startSample until count) {
                val localT = (i - startSample).toFloat() / sampleRate
                val env = exp(-localT * 10f)
                val wave = sin(2.0 * PI * noteFreq * localT).toFloat() +
                    0.35f * sin(2.0 * PI * noteFreq * 2f * localT).toFloat()
                val added = (wave * env * 11000f).toInt()
                out[i] = (out[i] + added).coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    private fun synthesizeVictoryFanfare(): ShortArray {
        val totalDur = 1.05f
        val count = (sampleRate * totalDur).toInt()
        val out = ShortArray(count)
        val arp = listOf(
            0.00f to 523.25f,
            0.09f to 659.25f,
            0.18f to 783.99f,
            0.28f to 1046.50f
        )
        for ((startSec, freq) in arp) {
            val startIdx = (startSec * sampleRate).toInt()
            for (i in startIdx until count) {
                val lt = (i - startIdx).toFloat() / sampleRate
                val env = exp(-lt * 4.8f) * (1f - exp(-lt * 110f))
                val tone = sin(2.0 * PI * freq * lt).toFloat() * 0.72f +
                    sin(2.0 * PI * freq * 2.0 * lt).toFloat() * 0.22f +
                    sin(2.0 * PI * freq * 3.0 * lt).toFloat() * 0.08f
                val added = (tone * env * 6800f).toInt()
                out[i] = (out[i] + added).coerceIn(-32767, 32767).toShort()
            }
        }
        val chordStart = (0.30f * sampleRate).toInt()
        val chordFreqs = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f, 1318.51f)
        for (i in chordStart until count) {
            val lt = (i - chordStart).toFloat() / sampleRate
            val env = exp(-lt * 3.0f) * (1f - exp(-lt * 40f))
            var sum = 0f
            for (f in chordFreqs) {
                sum += sin(2.0 * PI * f * lt).toFloat()
            }
            val added = ((sum / chordFreqs.size) * env * 12500f).toInt()
            out[i] = (out[i] + added).coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeVillainLaugh(): ShortArray {
        val totalDur = 0.90f
        val count = (sampleRate * totalDur).toInt()
        val out = ShortArray(count)
        val burstStarts = floatArrayOf(0.02f, 0.21f, 0.40f, 0.59f)
        val burstDurs = floatArrayOf(0.15f, 0.15f, 0.15f, 0.29f)
        val burstBaseFreqs = floatArrayOf(148f, 134f, 122f, 108f)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            var sampleVal = 0f
            for (b in burstStarts.indices) {
                val local = t - burstStarts[b]
                val dur = burstDurs[b]
                if (local in 0f..dur) {
                    val norm = local / dur
                    val env = sin(norm * PI).toFloat() * exp(-norm * 1.4f)
                    val vib = 1f + 0.045f * sin(2.0 * PI * 14.0 * local).toFloat()
                    val freq = (burstBaseFreqs[b] * (1f - 0.18f * norm)) * vib
                    phase += 2.0 * PI * freq / sampleRate
                    val gravelly = sin(phase).toFloat() * 0.58f +
                        sin(phase * 2.0).toFloat() * 0.32f +
                        sin(phase * 3.0).toFloat() * 0.22f +
                        sin(phase * 4.5).toFloat() * 0.10f
                    sampleVal += gravelly * env
                }
            }
            out[i] = (sampleVal * 19500f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeCivilianCry(): ShortArray {
        val totalDur = 0.78f
        val count = (sampleRate * totalDur).toInt()
        val out = ShortArray(count)
        val cries = listOf(
            Triple(0.02f, 0.36f, 590f to 740f),
            Triple(0.43f, 0.31f, 650f to 510f)
        )
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            var sampleVal = 0f
            for ((start, dur, freqPair) in cries) {
                val local = t - start
                if (local in 0f..dur) {
                    val norm = local / dur
                    val env = sin(norm * PI).toFloat() * (1f - 0.25f * norm)
                    val vib = 1f + 0.03f * sin(2.0 * PI * 11.0 * local).toFloat()
                    val pitch = (freqPair.first + (freqPair.second - freqPair.first) * sin(norm * PI * 0.65).toFloat()) * vib
                    phase += 2.0 * PI * pitch / sampleRate
                    val voice = sin(phase).toFloat() * 0.62f +
                        sin(phase * 2.0).toFloat() * 0.26f +
                        sin(phase * 3.0).toFloat() * 0.14f
                    sampleVal += voice * env
                }
            }
            out[i] = (sampleVal * 17000f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeCoinPickup(): ShortArray {
        val dur = 0.12f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        val attackSec = 0.007f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val glide = 1f - exp(-t * 28f)
            val freq = 523.25 + (659.25 - 523.25) * glide
            phase += 2.0 * PI * freq / sampleRate
            val attack = if (t < attackSec) {
                0.5f * (1f - kotlin.math.cos((t / attackSec) * PI).toFloat())
            } else {
                1f
            }
            val env = attack * exp(-t * 26f)
            val warmTone = sin(phase).toFloat() * 0.90f +
                sin(phase * 2.0).toFloat() * 0.08f
            out[i] = (warmTone * env * 12500f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    fun release() {
        released = true
        desiredFlightMode = FlightAudioMode.NONE
        flightFadeJob?.cancel()
        synchronized(flightLock) { stopFlightLocked() }
        soundPool?.release()
        soundPool = null
        soundIds.clear()
        loadedIds.clear()
        scope.cancel()
    }
}
