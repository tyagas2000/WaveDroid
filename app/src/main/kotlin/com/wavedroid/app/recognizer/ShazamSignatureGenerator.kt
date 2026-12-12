package com.wavedroid.app.recognizer

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

enum class FrequencyBand(val id: Int) {
    BAND_250_520(0),
    BAND_520_1450(1),
    BAND_1450_3500(2),
    BAND_3500_5500(3);

    companion object {
        fun fromId(id: Int): FrequencyBand? = entries.firstOrNull { it.id == id }
    }
}

data class FrequencyPeak(
    val fftPassNumber: Int,
    val peakMagnitude: Int,
    val correctedPeakFrequencyBin: Int
)

data class ShazamSignature(
    val sampleRateHz: Int,
    val numberSamples: Int,
    val peaksByBand: Map<FrequencyBand, List<FrequencyPeak>>
) {
    val totalPeakCount: Int
        get() = peaksByBand.values.sumOf { it.size }

    fun encodeToBinary(): ByteArray {
        val contents = ByteArrayOutputStream()
        for (band in FrequencyBand.entries) {
            val peaks = peaksByBand[band].orEmpty()
            if (peaks.isEmpty()) continue
            val peaksBuf = ByteArrayOutputStream()
            var fftPass = 0
            for (peak in peaks) {
                if (peak.fftPassNumber < fftPass) continue
                if (peak.fftPassNumber - fftPass >= 255) {
                    peaksBuf.write(0xFF)
                    writeIntLE(peaksBuf, peak.fftPassNumber)
                    fftPass = peak.fftPassNumber
                }
                peaksBuf.write((peak.fftPassNumber - fftPass) and 0xFF)
                writeShortLE(peaksBuf, peak.peakMagnitude)
                writeShortLE(peaksBuf, peak.correctedPeakFrequencyBin)
                fftPass = peak.fftPassNumber
            }
            val peaksBytes = peaksBuf.toByteArray()
            writeIntLE(contents, 0x60030040 + band.id)
            writeIntLE(contents, peaksBytes.size)
            contents.write(peaksBytes)
            val pad = (4 - (peaksBytes.size % 4)) % 4
            repeat(pad) { contents.write(0) }
        }

        val contentsBytes = contents.toByteArray()
        val sizeMinusHeader = contentsBytes.size + 8

        val totalSize = 48 + sizeMinusHeader
        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(MAGIC_1)
        buf.putInt(0) // CRC-32 placeholder
        buf.putInt(sizeMinusHeader)
        buf.putInt(MAGIC_2)
        buf.putInt(0)
        buf.putInt(0)
        buf.putInt(0)
        buf.putInt(SAMPLE_RATE_16K_ID shl 27)
        buf.putInt(0)
        buf.putInt(0)
        buf.putInt((numberSamples + sampleRateHz * 0.24).toInt())
        buf.putInt(FIXED_VALUE)
        buf.putInt(0x40000000)
        buf.putInt(sizeMinusHeader)
        buf.put(contentsBytes)

        val raw = buf.array()
        val crc = CRC32().apply { update(raw, 8, raw.size - 8) }.value.toInt()
        ByteBuffer.wrap(raw, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(crc)
        return raw
    }

    fun encodeToUri(): String {
        val encoded = Base64.getEncoder().encodeToString(encodeToBinary())
        return "$DATA_URI_PREFIX$encoded"
    }

    companion object {
        const val DATA_URI_PREFIX = "data:audio/vnd.shazam.sig;base64,"
        const val MAGIC_1 = 0xCAFE2580.toInt()
        const val MAGIC_2 = 0x94119C00.toInt()
        const val SAMPLE_RATE_16K_ID = 3
        const val FIXED_VALUE = (15 shl 19) + 0x40000

        fun decodeFromBinary(data: ByteArray): ShazamSignature {
            require(data.size >= 56) { "Signature binary too short: ${data.size}" }
            val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            val magic1 = buf.getInt()
            require(magic1 == MAGIC_1) { "Invalid magic1 header" }
            val expectedCrc = buf.getInt()
            val sizeMinusHeader = buf.getInt()
            require(sizeMinusHeader == data.size - 48) { "Invalid signature size" }

            val actualCrc = CRC32().apply { update(data, 8, data.size - 8) }.value.toInt()
            require(actualCrc == expectedCrc) { "CRC-32 mismatch" }

            val magic2 = buf.getInt()
            require(magic2 == MAGIC_2) { "Invalid magic2 header" }
            buf.getInt(); buf.getInt(); buf.getInt() // void1
            val shiftedSampleRate = buf.getInt()
            val sampleRateHz = when (shiftedSampleRate ushr 27) {
                1 -> 8000
                2 -> 11025
                3 -> 16000
                4 -> 32000
                5 -> 44100
                6 -> 48000
                else -> 16000
            }
            buf.getInt(); buf.getInt() // void2
            val nSamplesPlusDiv = buf.getInt()
            val numberSamples = (nSamplesPlusDiv - sampleRateHz * 0.24).toInt().coerceAtLeast(0)
            buf.getInt() // fixed_value

            val marker = buf.getInt()
            require(marker == 0x40000000) { "Missing TLV container marker" }
            buf.getInt() // repeated sizeMinusHeader

            val bandMap = linkedMapOf<FrequencyBand, List<FrequencyPeak>>()
            while (buf.remaining() >= 8) {
                val bandTag = buf.getInt()
                val peaksSize = buf.getInt()
                if (peaksSize < 0 || peaksSize > buf.remaining()) break
                val bandBytes = ByteArray(peaksSize)
                buf.get(bandBytes)
                val pad = (4 - (peaksSize % 4)) % 4
                repeat(minOf(pad, buf.remaining())) { buf.get() }

                val band = FrequencyBand.fromId(bandTag - 0x60030040) ?: continue
                val pBuf = ByteBuffer.wrap(bandBytes).order(ByteOrder.LITTLE_ENDIAN)
                val peaks = mutableListOf<FrequencyPeak>()
                var fftPass = 0
                while (pBuf.hasRemaining()) {
                    val offset = pBuf.get().toInt() and 0xFF
                    if (offset == 0xFF) {
                        if (pBuf.remaining() < 4) break
                        fftPass = pBuf.getInt()
                        continue
                    }
                    fftPass += offset
                    if (pBuf.remaining() < 4) break
                    val magnitude = pBuf.getShort().toInt() and 0xFFFF
                    val bin = pBuf.getShort().toInt() and 0xFFFF
                    peaks.add(FrequencyPeak(fftPass, magnitude, bin))
                }
                bandMap[band] = peaks
            }

            return ShazamSignature(sampleRateHz, numberSamples, bandMap)
        }

        private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
            out.write(value and 0xFF)
            out.write((value ushr 8) and 0xFF)
            out.write((value ushr 16) and 0xFF)
            out.write((value ushr 24) and 0xFF)
        }

        private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
            out.write(value and 0xFF)
            out.write((value ushr 8) and 0xFF)
        }
    }
}

/**
 * Pure-Kotlin implementation of the Shazam / SongRec acoustic fingerprinting engine.
 * Expects 16 kHz signed 16-bit mono PCM samples.
 */
class ShazamSignatureGenerator {

    private val ringBufferOfSamples = ShortArray(FFT_SIZE)
    private var samplePos = 0

    private val fftOutputs = Array(BUFFER_SIZE) { DoubleArray(NUM_BINS) }
    private var fftPos = 0

    private val spreadFftOutputs = Array(BUFFER_SIZE) { DoubleArray(NUM_BINS) }
    private var spreadPos = 0
    private var spreadWritten = 0

    private val peaksByBand = linkedMapOf<FrequencyBand, MutableList<FrequencyPeak>>()
    private var numberSamples = 0

    private val fftReal = DoubleArray(FFT_SIZE)
    private val fftImag = DoubleArray(FFT_SIZE)

    fun reset() {
        ringBufferOfSamples.fill(0)
        samplePos = 0
        fftOutputs.forEach { it.fill(0.0) }
        fftPos = 0
        spreadFftOutputs.forEach { it.fill(0.0) }
        spreadPos = 0
        spreadWritten = 0
        peaksByBand.clear()
        numberSamples = 0
    }

    fun feedInput(samples: ShortArray, length: Int = samples.size) {
        var offset = 0
        while (offset + HOP_SIZE <= length) {
            processChunk(samples, offset)
            offset += HOP_SIZE
            numberSamples += HOP_SIZE
        }
    }

    fun currentDurationSeconds(): Double = numberSamples.toDouble() / SAMPLE_RATE_HZ

    fun totalPeaks(): Int = peaksByBand.values.sumOf { it.size }

    fun buildSignature(): ShazamSignature = ShazamSignature(
        sampleRateHz = SAMPLE_RATE_HZ,
        numberSamples = numberSamples,
        peaksByBand = peaksByBand.mapValues { (_, list) -> list.toList() }
    )

    private fun processChunk(samples: ShortArray, offset: Int) {
        for (i in 0 until HOP_SIZE) {
            ringBufferOfSamples[(samplePos + i) % FFT_SIZE] = samples[offset + i]
        }
        samplePos = (samplePos + HOP_SIZE) % FFT_SIZE

        for (i in 0 until FFT_SIZE) {
            val s = ringBufferOfSamples[(samplePos + i) % FFT_SIZE].toDouble()
            fftReal[i] = s * HANNING_WINDOW[i]
            fftImag[i] = 0.0
        }

        fftInPlace(fftReal, fftImag)

        val powerSpectrum = fftOutputs[fftPos]
        for (bin in 0 until NUM_BINS) {
            val re = fftReal[bin]
            val im = fftImag[bin]
            val power = (re * re + im * im) / 131072.0
            powerSpectrum[bin] = max(power, 1e-10)
        }
        fftPos = (fftPos + 1) % BUFFER_SIZE

        doPeakSpreading()
        if (spreadWritten >= 46) {
            doPeakRecognition()
        }
    }

    private fun doPeakSpreading() {
        val lastFftIdx = (fftPos - 1 + BUFFER_SIZE) % BUFFER_SIZE
        val originLastFft = fftOutputs[lastFftIdx]
        val spreadLastFft = spreadFftOutputs[spreadPos]

        for (pos in 0 until NUM_BINS) {
            var v = originLastFft[pos]
            if (pos < NUM_BINS - 2) {
                v = max(v, max(originLastFft[pos + 1], originLastFft[pos + 2]))
            }
            spreadLastFft[pos] = v

            var runningMax = v
            for (formerOffset in FORMER_OFFSETS) {
                val idx = (spreadPos + formerOffset + BUFFER_SIZE) % BUFFER_SIZE
                val row = spreadFftOutputs[idx]
                runningMax = max(row[pos], runningMax)
                row[pos] = runningMax
            }
        }

        spreadPos = (spreadPos + 1) % BUFFER_SIZE
        spreadWritten += 1
    }

    private fun doPeakRecognition() {
        val fftMinus46 = fftOutputs[(fftPos - 46 + BUFFER_SIZE) % BUFFER_SIZE]
        val spreadMinus49 = spreadFftOutputs[(spreadPos - 49 + BUFFER_SIZE) % BUFFER_SIZE]

        for (binPos in 10 until 1015) {
            val val46 = fftMinus46[binPos]
            if (val46 < (1.0 / 64.0) || val46 < spreadMinus49[binPos - 1]) {
                continue
            }

            var maxNeighborIn49 = 0.0
            for (nOffset in FREQ_NEIGHBOR_OFFSETS) {
                maxNeighborIn49 = max(spreadMinus49[binPos + nOffset], maxNeighborIn49)
            }
            if (val46 <= maxNeighborIn49) continue

            var maxNeighborOther = maxNeighborIn49
            for (tOffset in TIME_NEIGHBOR_OFFSETS) {
                val idx = (spreadPos + tOffset + BUFFER_SIZE) % BUFFER_SIZE
                maxNeighborOther = max(spreadFftOutputs[idx][binPos - 1], maxNeighborOther)
            }
            if (val46 <= maxNeighborOther) continue

            val fftNumber = spreadWritten - 46
            val peakMag = ln(max(1.0 / 64.0, val46)) * 1477.3 + 6144.0
            val peakMagBefore = ln(max(1.0 / 64.0, fftMinus46[binPos - 1])) * 1477.3 + 6144.0
            val peakMagAfter = ln(max(1.0 / 64.0, fftMinus46[binPos + 1])) * 1477.3 + 6144.0

            val peakVariation1 = peakMag * 2.0 - peakMagBefore - peakMagAfter
            if (peakVariation1 <= 0.0) continue

            val peakVariation2 = (peakMagAfter - peakMagBefore) * 32.0 / peakVariation1
            val correctedBin = binPos * 64.0 + peakVariation2
            val frequencyHz = correctedBin * (SAMPLE_RATE_HZ.toDouble() / 2.0 / 1024.0 / 64.0)

            val band = when {
                frequencyHz < 250.0 -> null
                frequencyHz < 520.0 -> FrequencyBand.BAND_250_520
                frequencyHz < 1450.0 -> FrequencyBand.BAND_520_1450
                frequencyHz < 3500.0 -> FrequencyBand.BAND_1450_3500
                frequencyHz <= 5500.0 -> FrequencyBand.BAND_3500_5500
                else -> null
            } ?: continue

            val list = peaksByBand.getOrPut(band) { mutableListOf() }
            list.add(
                FrequencyPeak(
                    fftPassNumber = fftNumber,
                    peakMagnitude = peakMag.roundToInt().coerceIn(0, 65535),
                    correctedPeakFrequencyBin = correctedBin.roundToInt().coerceIn(0, 65535)
                )
            )
        }
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16000
        const val FFT_SIZE = 2048
        const val HOP_SIZE = 128
        private const val NUM_BINS = 1025
        private const val BUFFER_SIZE = 256

        private val FORMER_OFFSETS = intArrayOf(-1, -3, -6)
        private val FREQ_NEIGHBOR_OFFSETS = intArrayOf(-10, -7, -4, -3, 1, 2, 5, 8)
        private val TIME_NEIGHBOR_OFFSETS = intArrayOf(
            -53, -45, 165, 172, 179, 186, 193, 200, 214, 221, 228, 235, 242, 249
        )

        private val HANNING_WINDOW = DoubleArray(FFT_SIZE) { i ->
            val k = i + 1
            0.5 - 0.5 * cos(2.0 * PI * k / 2049.0)
        }

        private val BIT_REVERSED_2048 = IntArray(FFT_SIZE) { i ->
            Integer.reverse(i) ushr 21
        }

        private fun fftInPlace(real: DoubleArray, imag: DoubleArray) {
            for (i in 0 until FFT_SIZE) {
                val j = BIT_REVERSED_2048[i]
                if (i < j) {
                    val tr = real[i]; real[i] = real[j]; real[j] = tr
                    val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
                }
            }

            var len = 2
            while (len <= FFT_SIZE) {
                val half = len ushr 1
                val angleStep = -2.0 * PI / len
                val wStepR = cos(angleStep)
                val wStepI = sin(angleStep)
                var start = 0
                while (start < FFT_SIZE) {
                    var wR = 1.0
                    var wI = 0.0
                    for (j in 0 until half) {
                        val even = start + j
                        val odd = even + half
                        val tR = wR * real[odd] - wI * imag[odd]
                        val tI = wR * imag[odd] + wI * real[odd]
                        real[odd] = real[even] - tR
                        imag[odd] = imag[even] - tI
                        real[even] = real[even] + tR
                        imag[even] = imag[even] + tI
                        val nextWR = wR * wStepR - wI * wStepI
                        wI = wR * wStepI + wI * wStepR
                        wR = nextWR
                    }
                    start += len
                }
                len = len shl 1
            }
        }
    }
}
