package com.xusu.sshlinkterminal.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppRepositoryPersistenceTest {

    @Test
    fun `connection batch identity survives saving and loading history`() {
        val samples = listOf(RttSample(1000L, 12L, 1, "a", 900_000L), RttSample(1030L, 25L, 1, "a", 1020_000L))
        assertEquals(samples, AppRepository.decodeRttSamplesJson(AppRepository.encodeRttSamplesJson(samples)))
    }

    @Test
    fun `reconnect samples in the same second do not overwrite the previous connection batch`() {
        val old = RttSample(1000L, 12L, 1, "a", 900_000L)
        val latest = RttSample(1000L, 25L, 1, "a", 999_000L)
        val samples = AppRepository.mergeRttSample(listOf(old), latest)
        assertEquals(listOf(old, latest), samples)
        assertEquals(listOf(old, latest.copy(rttMs = 30L)), AppRepository.mergeRttSample(samples, latest.copy(rttMs = 30L)))
    }

    @Test
    fun `same second samples from three sessions remain independent and replace only their own value`() {
        val first = RttSample(1000L, 12L, 1, "session-a")
        val second = RttSample(1000L, 25L, 1, "session-b")
        val third = RttSample(1000L, 40L, 1, "session-c")
        var samples = emptyList<RttSample>()
        listOf(first, second, third, first.copy(rttMs = 15L)).forEach {
            samples = AppRepository.mergeRttSample(samples, it)
        }
        assertEquals(3, samples.size)
        assertEquals(mapOf("session-a" to 15L, "session-b" to 25L, "session-c" to 40L), samples.associate { it.sessionId to it.rttMs })
        assertEquals(samples, AppRepository.decodeRttSamplesJson(AppRepository.encodeRttSamplesJson(samples)))
    }

    @Test
    fun `legacy RTT history without session identity is preserved`() {
        val samples = AppRepository.decodeRttSamplesJson("""[{"t":1000,"r":12,"a":1}]""")
        assertEquals(listOf(RttSample(1000L, 12L, 1)), samples)
        assertEquals(samples, AppRepository.decodeRttSamplesJson(AppRepository.encodeRttSamplesJson(samples)))
    }

    @Test
    fun `round-trips RTT samples and filters invalid entries`() {
        val encoded = AppRepository.encodeRttSamplesJson(
            listOf(
                RttSample(timestampSec = 1_700_000_001L, rttMs = 12L, activeSessions = 1),
                RttSample(timestampSec = 1_700_000_031L, rttMs = 45L, activeSessions = 2)
            )
        )
        val decoded = AppRepository.decodeRttSamplesJson(encoded)
        assertEquals(2, decoded.size)
        assertEquals(12L, decoded[0].rttMs)
        assertEquals(45L, decoded[1].rttMs)
        assertEquals(emptyList<RttSample>(), AppRepository.decodeRttSamplesJson("invalid-json"))
    }

    @Test
    fun `round-trips persisted logs cleanly`() {
        val entries = listOf(
            AppLogEntry(timestampMillis = 123456L, level = "WARN", tag = "SSH", message = "连接中断 - timeout"),
            AppLogEntry(timestampMillis = 123999L, level = "INFO", tag = "Daemon", message = "系统重启恢复")
        )
        val decoded = AppRepository.decodeLogsJson(AppRepository.encodeLogsJson(entries))
        assertEquals(2, decoded.size)
        assertEquals("SSH", decoded[0].tag)
        assertEquals("系统重启恢复", decoded[1].message)
    }
}
