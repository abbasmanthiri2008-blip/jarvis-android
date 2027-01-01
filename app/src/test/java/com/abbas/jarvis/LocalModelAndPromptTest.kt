package com.abbas.jarvis

import com.abbas.jarvis.domain.JarvisPrompt
import com.abbas.jarvis.local.LocalModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelAndPromptTest {

    @Test
    fun stripsQwenThinkingTagsCleanly() {
        val raw = "<think>Abbas wants a quick plan. I should ask his free hours.</think>\nSure Abbas! Innaiku evlo neram free-a irukkeenga?"
        assertEquals(
            "Sure Abbas! Innaiku evlo neram free-a irukkeenga?",
            JarvisPrompt.stripThinkingTags(raw)
        )
    }

    @Test
    fun stripsUnclosedThinkingBlockWhileStreaming() {
        val partial = "<think>Still thinking about"
        assertEquals("", JarvisPrompt.stripThinkingTags(partial))
    }

    @Test
    fun localModelCatalogContainsValidApacheModels() {
        val models = LocalModelCatalog.defaultModels
        assertTrue(models.size >= 3)
        models.forEach { spec ->
            assertTrue(spec.downloadUrl.startsWith("https://huggingface.co/litert-community/"))
            assertTrue(spec.fileName.endsWith(".litertlm"))
            assertTrue(spec.sizeBytes > 100_000_000L)
            assertFalse(spec.displayName.isBlank())
        }
        assertEquals(1, models.count { it.isRecommended })
    }
}
