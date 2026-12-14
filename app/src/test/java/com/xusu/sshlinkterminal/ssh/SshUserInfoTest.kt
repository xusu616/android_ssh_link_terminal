package com.xusu.sshlinkterminal.ssh

import com.xusu.sshlinkterminal.data.InteractivePromptRequest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SshUserInfoTest {
    private val requests = mutableListOf<InteractivePromptRequest>()
    private var nextAnswers: List<String>? = listOf("correct password")
    private val messages = mutableListOf<String>()

    private fun userInfo(password: String = "", passphrase: String = "") = SshUserInfo(
        host = "100.101.40.36",
        savedPassword = password,
        savedPassphrase = passphrase,
        requestAnswers = { request ->
            requests += request
            nextAnswers
        },
        onMessage = { messages += it }
    )

    @Test
    fun `password entered in dialog is returned to JSch instead of the original empty value`() {
        val info = userInfo()

        assertTrue(info.promptPassword("Password for xvsu@100.101.40.36"))

        assertEquals("correct password", info.getPassword())
        assertEquals(listOf(false), requests.single().echo)
    }

    @Test
    fun `rejected saved password is replaced by dialog input on the next attempt`() {
        val info = userInfo(password = "outdated password")
        assertTrue(info.promptPassword(null))
        assertEquals("outdated password", info.getPassword())
        assertTrue(requests.isEmpty())

        assertTrue(info.promptPassword(null))
        assertEquals("correct password", info.getPassword())
        assertEquals(1, requests.size)

        nextAnswers = listOf("another password")
        assertTrue(info.promptPassword(null))
        assertEquals("another password", info.getPassword())
        assertEquals(2, requests.size)
    }

    @Test
    fun `canceling a password request aborts authentication`() {
        nextAnswers = null
        assertFalse(userInfo().promptPassword(null))
    }

    @Test
    fun `password preserves unicode and leading or trailing whitespace`() {
        nextAnswers = listOf(" 密码 with spaces ")
        val info = userInfo()

        assertTrue(info.promptPassword(null))
        assertEquals(" 密码 with spaces ", info.getPassword())
    }

    @Test
    fun `keyboard interactive uses a saved login password once then uses dialog answers`() {
        val info = userInfo(password = "outdated password")

        assertArrayEquals(arrayOf("outdated password"), keyboardPassword(info))
        assertTrue(requests.isEmpty())
        assertArrayEquals(arrayOf("correct password"), keyboardPassword(info))
        assertEquals(1, requests.size)
    }

    @Test
    fun `switching authentication methods never resubmits a rejected saved password automatically`() {
        val info = userInfo(password = "outdated password")
        assertTrue(info.promptPassword(null))

        assertArrayEquals(arrayOf("correct password"), keyboardPassword(info))
        assertEquals(1, requests.size)
    }

    @Test
    fun `password authentication after keyboard interactive rejection uses the newly entered password`() {
        val info = userInfo(password = "outdated password")
        assertArrayEquals(arrayOf("outdated password"), keyboardPassword(info))

        assertTrue(info.promptPassword(null))
        assertEquals("correct password", info.getPassword())
        assertEquals(1, requests.size)
    }

    @Test
    fun `saved password is not inserted into visible new password or OTP challenges`() {
        listOf(
            "Password:" to true,
            "New Password:" to false,
            "One-time password:" to false,
            "Password and OTP:" to false
        ).forEach { (prompt, echo) ->
            requests.clear()
            val info = userInfo(password = "saved password")
            assertArrayEquals(arrayOf("correct password"), keyboardPassword(info, prompt, echo))
            assertEquals(1, requests.size)
        }
    }

    @Test
    fun `normal login password prompt variants accept the saved password`() {
        listOf("Password:", "xvsu's password: ", "Password for xvsu@host:").forEach { prompt ->
            val info = userInfo(password = "saved password")
            assertArrayEquals(arrayOf("saved password"), keyboardPassword(info, prompt))
        }
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `Tailscale zero prompt challenge still exposes authorization URL without asking for input`() {
        val info = userInfo(password = "saved password")
        val url = "https://login.tailscale.com/a/check_test99"

        assertArrayEquals(
            emptyArray<String>(),
            info.promptKeyboardInteractive(null, "Tailscale", url, emptyArray(), booleanArrayOf())
        )
        assertTrue(requests.isEmpty())
        assertTrue(messages.single().contains(url))
        assertArrayEquals(arrayOf("saved password"), keyboardPassword(info))
    }

    @Test
    fun `multiple authentication challenges preserve their labels echo and answer order`() {
        val info = userInfo(password = "saved password")
        nextAnswers = listOf("password from dialog", "123456")

        assertArrayEquals(
            arrayOf("password from dialog", "123456"),
            info.promptKeyboardInteractive(
                null, "Two factor", "Enter both fields", arrayOf("Password:", "OTP:"), booleanArrayOf(false, true)
            )
        )
        assertEquals(listOf("Password:", "OTP:"), requests.single().prompts)
        assertEquals(listOf(false, true), requests.single().echo)
    }

    @Test
    fun `canceling an interactive challenge returns null`() {
        nextAnswers = null
        assertNull(keyboardPassword(userInfo()))
    }

    @Test
    fun `private key passphrase entered in dialog is returned to JSch`() {
        val info = userInfo(passphrase = "outdated passphrase")
        assertTrue(info.promptPassphrase(null))
        assertEquals("outdated passphrase", info.getPassphrase())
        assertTrue(requests.isEmpty())

        nextAnswers = listOf("correct passphrase")
        assertTrue(info.promptPassphrase(null))
        assertEquals("correct passphrase", info.getPassphrase())
        assertEquals(1, requests.size)
    }

    private fun keyboardPassword(info: SshUserInfo, prompt: String = "Password:", echo: Boolean = false) =
        info.promptKeyboardInteractive(null, "", "", arrayOf(prompt), booleanArrayOf(echo))
}
