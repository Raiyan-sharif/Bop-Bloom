package raiyan.student.bopandbloom.audio

import java.util.concurrent.atomic.AtomicInteger

/**
 * Lock-free, allocation-free Single-Producer Single-Consumer (SPSC) ring buffer
 * for transferring note trigger events from the UI thread to the low-latency audio thread.
 *
 * Strict SPSC contract: Only the UI thread calls offer(), and only the Audio thread calls poll().
 * When full, offer() drops the incoming event and returns false without modifying tail.
 */
class SPSCEventRingBuffer(capacity: Int = 64) {

    private val mask = (findNextPowerOfTwo(capacity) - 1)
    val bufferSize = mask + 1

    class NoteEvent {
        var freqHz: Float = 440f
        var timbre: SynthTimbre = SynthTimbre.MARIMBA
        var volume: Float = 0.35f
        var durationSeconds: Float = 0.55f

        fun set(freq: Float, t: SynthTimbre, vol: Float, dur: Float) {
            this.freqHz = freq
            this.timbre = t
            this.volume = vol
            this.durationSeconds = dur
        }
    }

    private val ring = Array(bufferSize) { NoteEvent() }
    private val head = AtomicInteger(0)
    private val tail = AtomicInteger(0)

    fun offer(freqHz: Float, timbre: SynthTimbre, volume: Float, durationSeconds: Float): Boolean {
        val currentHead = head.get()
        val currentTail = tail.get()

        if (currentHead - currentTail >= bufferSize) {
            // Buffer full: drop incoming event safely without touching tail
            return false
        }

        val index = currentHead and mask
        ring[index].set(freqHz, timbre, volume, durationSeconds)
        head.lazySet(currentHead + 1)
        return true
    }

    fun poll(outEvent: NoteEvent): Boolean {
        val currentTail = tail.get()
        val currentHead = head.get()

        if (currentTail == currentHead) {
            return false // Empty
        }

        val index = currentTail and mask
        val src = ring[index]
        outEvent.set(src.freqHz, src.timbre, src.volume, src.durationSeconds)
        tail.lazySet(currentTail + 1)
        return true
    }

    private fun findNextPowerOfTwo(value: Int): Int {
        var n = value - 1
        n = n or (n shr 1)
        n = n or (n shr 2)
        n = n or (n shr 4)
        n = n or (n shr 8)
        n = n or (n shr 16)
        return if (n < 0) 1 else n + 1
    }
}
