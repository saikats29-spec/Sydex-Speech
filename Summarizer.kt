package com.local.meetingassistant.util

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SummaryResult(val text: String, val isAi: Boolean)

object Summarizer {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = "application/json; charset=utf-8".toMediaType()

    private const val PROMPT_PREFIX = "You are an assistant that writes clear, professional meeting " +
        "summaries. Given the transcript below, produce:\n" +
        "1. A concise summary (3-6 sentences)\n" +
        "2. Key discussion points (bullet list, lines starting with '-')\n" +
        "3. Action items / decisions, if any (bullet list, lines starting with '-')\n\nTranscript:\n"

    fun summarize(transcript: String, provider: String, apiKey: String): SummaryResult {
        if (apiKey.isNotBlank()) {
            try {
                return when (provider) {
                    "openai" -> SummaryResult(openAiSummary(transcript, apiKey), true)
                    "anthropic" -> SummaryResult(anthropicSummary(transcript, apiKey), true)
                    else -> SummaryResult(localSummary(transcript), false)
                }
            } catch (e: Exception) {
                return SummaryResult(
                    "[AI summary failed (${e.message}); showing basic summary instead]\n\n" + localSummary(transcript),
                    false
                )
            }
        }
        return SummaryResult(localSummary(transcript), false)
    }

    private fun openAiSummary(transcript: String, apiKey: String): String {
        val body = JSONObject().apply {
            put("model", "gpt-4o-mini")
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", PROMPT_PREFIX + transcript)
            ))
            put("temperature", 0.3)
        }
        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(json))
            .build()
        client.newCall(request).execute().use { resp ->
            val data = JSONObject(resp.body?.string() ?: "{}")
            return data.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content").trim()
        }
    }

    private fun anthropicSummary(transcript: String, apiKey: String): String {
        val body = JSONObject().apply {
            put("model", "claude-sonnet-4-6")
            put("max_tokens", 1000)
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", PROMPT_PREFIX + transcript)
            ))
        }
        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(json))
            .build()
        client.newCall(request).execute().use { resp ->
            val data = JSONObject(resp.body?.string() ?: "{}")
            val content = data.getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                sb.append(content.getJSONObject(i).optString("text", ""))
            }
            return sb.toString().trim()
        }
    }

    /** Fully offline extractive summary — used when no API key is configured. */
    private fun localSummary(text: String, maxSentences: Int = 6): String {
        val sentences = text.trim().split(Regex("(?<=[.!?])\\s+")).filter { it.split(" ").size > 3 }
        if (sentences.isEmpty()) return "(No summary available — transcript was too short.)"
        if (sentences.size <= maxSentences) return sentences.joinToString(" ")

        val stopwords = setOf(
            "the", "and", "that", "this", "with", "have", "from", "your", "you", "are",
            "for", "was", "were", "will", "would", "could", "should", "about", "into",
            "just", "also", "then", "than", "there", "their", "which", "what", "when", "where"
        )
        val freq = HashMap<String, Int>()
        Regex("[a-zA-Z]{3,}").findAll(text.lowercase()).forEach { m ->
            val w = m.value
            if (w !in stopwords) freq[w] = (freq[w] ?: 0) + 1
        }

        val scored = sentences.mapIndexed { i, s ->
            val words = Regex("[a-zA-Z]{3,}").findAll(s.lowercase()).map { it.value }.toList()
            val score = words.sumOf { freq[it] ?: 0 }.toDouble() / (words.size + 1)
            Triple(score, i, s)
        }
        val top = scored.sortedByDescending { it.first }.take(maxSentences).sortedBy { it.second }
        return top.joinToString(" ") { it.third }
    }
}
