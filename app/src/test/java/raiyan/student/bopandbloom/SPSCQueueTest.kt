package raiyan.student.bopandbloom

import raiyan.student.bopandbloom.audio.SPSCEventRingBuffer
import raiyan.student.bopandbloom.audio.SynthTimbre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

class SPSCQueueTest {

    @Test
    fun testConcurrentSingleProducerSingleConsumerStress() {
        val capacity = 64
        val queue = SPSCEventRingBuffer(capacity)
        val totalEventsToProduce = 1_000_000

        val reportedAccepted = AtomicInteger(0)
        val reportedDropped = AtomicInteger(0)
        val consumerPolled = AtomicInteger(0)

        val latch = CountDownLatch(2)

        // Producer thread (UI thread equivalent)
        val producerThread = Thread {
            for (i in 0 until totalEventsToProduce) {
                val freq = 200f + (i % 500)
                val ok = queue.offer(freq, SynthTimbre.MARIMBA, 0.4f, 0.5f)
                if (ok) {
                    reportedAccepted.incrementAndGet()
                } else {
                    reportedDropped.incrementAndGet()
                }
            }
            latch.countDown()
        }

        // Consumer thread (Audio thread equivalent)
        val consumerThread = Thread {
            val reusable = SPSCEventRingBuffer.NoteEvent()
            var emptySpins = 0
            while (latch.count > 1 || consumerPolled.get() + reportedDropped.get() < totalEventsToProduce) {
                if (queue.poll(reusable)) {
                    consumerPolled.incrementAndGet()
                    emptySpins = 0
                    // Verify event data integrity (no corrupt frequency or timbre)
                    assertTrue("Frequency must be positive", reusable.freqHz >= 200f)
                } else {
                    emptySpins++
                    if (emptySpins > 1000) {
                        Thread.yield()
                    }
                }
            }
            latch.countDown()
        }

        producerThread.start()
        consumerThread.start()

        val finished = latch.await(10, java.util.concurrent.TimeUnit.SECONDS)
        assertTrue("Concurrent stress test completed within timeout", finished)

        assertEquals(
            "Total produced must equal accepted + dropped",
            totalEventsToProduce,
            reportedAccepted.get() + reportedDropped.get()
        )
        assertEquals(
            "Total accepted must equal consumer polled count",
            reportedAccepted.get(),
            consumerPolled.get()
        )
    }
}
