package com.example

import com.example.ai.AiModelMode
import com.example.ai.ChatMessage
import com.example.data.AppConfigLimits
import com.example.data.ConversationSummary
import com.example.data.UserAccount
import com.example.data.WebSource
import com.example.ui.components.MessageSegment
import com.example.ui.components.splitMarkdownWithCodeBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformLogicUnitTest {

    @Test
    fun splitMarkdownWithCodeBlocks_parsesMixedTextAndCodeBlocks() {
        val sample = """
            إليك الكود بلغة بايثون:
            ```python
            def greet(name):
                return f"Hello {name}"
            ```
            وهذا مثال Flutter:
            ```dart
            Widget build(BuildContext context) => Text('Hi');
            ```
            بالتوفيق!
        """.trimIndent()

        val segments = splitMarkdownWithCodeBlocks(sample)
        assertEquals(5, segments.size)
        assertTrue(segments[0] is MessageSegment.TextBlock)
        val pyBlock = segments[1] as MessageSegment.CodeBlock
        assertEquals("python", pyBlock.language)
        assertTrue(pyBlock.code.contains("def greet"))
        assertTrue(segments[2] is MessageSegment.TextBlock)
        val dartBlock = segments[3] as MessageSegment.CodeBlock
        assertEquals("dart", dartBlock.language)
        assertTrue(dartBlock.code.contains("Widget build"))
        assertTrue(segments[4] is MessageSegment.TextBlock)
    }

    @Test
    fun splitMarkdownWithCodeBlocks_handlesStreamingUnclosedFence() {
        val streaming = "شرح سريع:\n```kotlin\nfun main() {\n    println(\"ok\")"
        val segments = splitMarkdownWithCodeBlocks(streaming)
        assertEquals(2, segments.size)
        val codeBlock = segments[1] as MessageSegment.CodeBlock
        assertEquals("kotlin", codeBlock.language)
        assertTrue(codeBlock.code.contains("fun main"))
    }

    @Test
    fun userAccount_rolesAndSuspensionFlags_workCorrectly() {
        val regular = UserAccount(userId = "u1", role = "user", status = "active")
        assertFalse(regular.isAdminUser)
        assertFalse(regular.isSuspended)

        val admin = UserAccount(userId = "a1", role = "admin", status = "active")
        assertTrue(admin.isAdminUser)
        assertFalse(admin.isSuspended)

        val suspended = UserAccount(userId = "u2", role = "user", status = "suspended")
        assertFalse(suspended.isAdminUser)
        assertTrue(suspended.isSuspended)
    }

    @Test
    fun chatMessage_preservesWebSourcesAndConversationDefaults() {
        val sources = listOf(WebSource(title = "Android Docs", uri = "https://developer.android.com"))
        val msg = ChatMessage(
            id = "m1",
            text = "الإجابة موثقة",
            isUser = false,
            modelLabel = AiModelMode.SMART.badgeText,
            sources = sources
        )
        assertEquals(1, msg.sources.size)
        assertEquals("https://developer.android.com", msg.sources.first().uri)

        val conv = ConversationSummary(id = "c1", userId = "u1", title = "مشروع فلاتر")
        assertEquals("مشروع فلاتر", conv.title)

        val limits = AppConfigLimits()
        assertEquals(100L, limits.defaultDailyLimit)
        assertTrue(limits.webSearchAllowed)
        assertTrue(limits.voiceConversationAllowed)
        assertFalse(limits.maintenanceMode)
    }
}
