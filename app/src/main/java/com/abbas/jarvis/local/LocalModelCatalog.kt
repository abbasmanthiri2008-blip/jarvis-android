package com.abbas.jarvis.local

import com.abbas.jarvis.data.LocalModelSpec

/**
 * Curated Apache 2.0 open-source LiteRT-LM models that download directly from Hugging Face
 * with NO login or token required (all verified HTTP 200).
 */
object LocalModelCatalog {

    val defaultModels: List<LocalModelSpec> = listOf(
        LocalModelSpec(
            id = "qwen3-0.6b",
            displayName = "Qwen3 0.6B (Fast & Light)",
            fileName = "Qwen3-0.6B.litertlm",
            sizeBytes = 613_722_264L,
            minRamGb = 4,
            license = "Apache 2.0",
            summary = "Tiny & quick offline model for almost any Android phone. Great for English/Tanglish and short spoken avatar replies.",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
            isRecommended = false
        ),
        LocalModelSpec(
            id = "qwen3-1.7b-int4",
            displayName = "Qwen3 1.7B (Recommended)",
            fileName = "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
            sizeBytes = 977_184_032L,
            minRamGb = 6,
            license = "Apache 2.0",
            summary = "Best balance of speed and quality for offline Tamil, English, Tanglish, and daily planning.",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
            isRecommended = true
        ),
        LocalModelSpec(
            id = "qwen2.5-1.5b-q8",
            displayName = "Qwen2.5 1.5B Instruct (Q8)",
            fileName = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
            sizeBytes = 1_597_922_856L,
            minRamGb = 6,
            license = "Apache 2.0",
            summary = "Higher-precision 8-bit quantized instruct model with 4K context window and broad device compatibility.",
            downloadUrl = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
            isRecommended = false
        )
    )

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format("%.2f GB", mb / 1024.0)
        } else {
            String.format("%.0f MB", mb)
        }
    }
}
