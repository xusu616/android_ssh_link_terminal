package com.xusu.sshlinkterminal.ssh

import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import com.xusu.sshlinkterminal.data.InteractivePromptRequest

/** Credentials belong to one connection attempt, including values entered in authentication dialogs. */
internal class SshUserInfo(
    private val host: String,
    savedPassword: String,
    savedPassphrase: String,
    private val requestAnswers: (InteractivePromptRequest) -> List<String>?,
    private val onMessage: (String) -> Unit
) : UserInfo, UIKeyboardInteractive {
    private var password = savedPassword
    private var passphrase = savedPassphrase
    private var usedSavedPassword = false
    private var usedSavedPassphrase = false

    override fun getPassword(): String = password

    override fun getPassphrase(): String = passphrase

    override fun promptPassword(message: String?): Boolean {
        if (password.isNotEmpty() && !usedSavedPassword) {
            usedSavedPassword = true
            return true
        }
        val answers = requestAnswers(
            InteractivePromptRequest(
                title = "需要密码 ($host)",
                instruction = message ?: "请输入 SSH 登录密码",
                prompts = listOf("Password:"),
                echo = listOf(false)
            )
        ) ?: return false
        // JSch reads getPassword() after this callback; setting Session.password here is ineffective.
        password = answers.single()
        usedSavedPassword = true
        return true
    }

    override fun promptPassphrase(message: String?): Boolean {
        if (passphrase.isNotEmpty() && !usedSavedPassphrase) {
            usedSavedPassphrase = true
            return true
        }
        val answers = requestAnswers(
            InteractivePromptRequest(
                title = "私钥口令 ($host)",
                instruction = message ?: "请输入私钥 Passphrase",
                prompts = listOf("Passphrase:"),
                echo = listOf(false)
            )
        ) ?: return false
        passphrase = answers.single()
        usedSavedPassphrase = true
        return true
    }

    override fun promptYesNo(message: String?): Boolean = requestAnswers(
        InteractivePromptRequest(
            title = "SSH 连接确认 ($host)",
            instruction = message.orEmpty(),
            prompts = emptyList(),
            echo = emptyList(),
            confirmButtonText = "确认"
        )
    ) != null

    override fun showMessage(message: String?) {
        if (!message.isNullOrBlank()) onMessage(message)
    }

    override fun promptKeyboardInteractive(
        destination: String?,
        name: String?,
        instruction: String?,
        prompt: Array<out String>?,
        echo: BooleanArray?
    ): Array<String>? {
        val prompts = prompt?.toList().orEmpty()
        val echoes = echo?.toList() ?: List(prompts.size) { true }
        val message = buildString {
            if (!name.isNullOrBlank()) appendLine(name)
            if (!instruction.isNullOrBlank()) appendLine(instruction)
            prompts.forEach { appendLine(it) }
        }
        if (message.isNotBlank()) onMessage(message)

        // Tailscale may send an authorization URL with no input fields while waiting for the browser.
        if (prompts.isEmpty()) return emptyArray()
        if (prompts.size == 1 && echoes == listOf(false) && LOGIN_PASSWORD_PROMPT.matches(prompts.single().trim()) &&
            password.isNotEmpty() && !usedSavedPassword
        ) {
            usedSavedPassword = true
            return arrayOf(password)
        }
        return requestAnswers(
            InteractivePromptRequest(
                title = name?.ifBlank { null } ?: "交互式认证 ($host)",
                instruction = instruction.orEmpty(),
                prompts = prompts,
                echo = echoes
            )
        )?.toTypedArray()
    }

    private companion object {
        // Never fill saved credentials into a new-password, OTP, or visible text challenge.
        val LOGIN_PASSWORD_PROMPT = Regex("(?:password|.+['’]s password|password for .+)\\s*:?", RegexOption.IGNORE_CASE)
    }
}
