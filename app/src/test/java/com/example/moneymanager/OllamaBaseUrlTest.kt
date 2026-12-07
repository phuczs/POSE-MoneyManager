package com.example.moneymanager

import com.example.moneymanager.data.repository.SettingsRepositoryImpl
import com.example.moneymanager.di.OllamaBaseUrlInterceptor
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class OllamaBaseUrlTest {

    @Test
    fun `normalizeOllamaUrl adds https scheme and trailing slash when missing`() {
        val normalized = SettingsRepositoryImpl.normalizeOllamaUrl(
            raw = "mens-telephone-possibly-measuring.trycloudflare.com",
            fallback = "http://10.0.2.2:11434/"
        )
        assertEquals("https://mens-telephone-possibly-measuring.trycloudflare.com/", normalized)
    }

    @Test
    fun `normalizeOllamaUrl preserves http scheme for local emulator`() {
        val normalized = SettingsRepositoryImpl.normalizeOllamaUrl(
            raw = "http://10.0.2.2:11434",
            fallback = "https://example.trycloudflare.com/"
        )
        assertEquals("http://10.0.2.2:11434/", normalized)
    }

    @Test
    fun `normalizeOllamaUrl falls back when blank`() {
        val normalized = SettingsRepositoryImpl.normalizeOllamaUrl(
            raw = "   ",
            fallback = "https://mens-telephone-possibly-measuring.trycloudflare.com/"
        )
        assertEquals("https://mens-telephone-possibly-measuring.trycloudflare.com/", normalized)
    }

    @Test
    fun `rewriteRequestUrl updates scheme host and port while keeping endpoint path`() {
        val original = "http://10.0.2.2:11434/api/generate".toHttpUrl()
        val rewritten = OllamaBaseUrlInterceptor.rewriteRequestUrl(
            originalUrl = original,
            targetBaseUrl = "https://mens-telephone-possibly-measuring.trycloudflare.com/"
        )
        assertEquals("https://mens-telephone-possibly-measuring.trycloudflare.com/api/generate", rewritten.toString())
    }

    @Test
    fun `rewriteRequestUrl switches back from https tunnel to local emulator port`() {
        val original = "https://mens-telephone-possibly-measuring.trycloudflare.com/api/generate".toHttpUrl()
        val rewritten = OllamaBaseUrlInterceptor.rewriteRequestUrl(
            originalUrl = original,
            targetBaseUrl = "http://10.0.2.2:11434/"
        )
        assertEquals("http://10.0.2.2:11434/api/generate", rewritten.toString())
    }
}
