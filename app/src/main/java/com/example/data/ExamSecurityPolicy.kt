package com.example.data

import java.net.URI

enum class BrowserMode {
  LITE,
  STANDARD,
}

object ExamSecurityPolicy {
  const val EXIT_PIN = "12345"

  fun verifyExitPin(pin: String): Boolean = pin.trim() == EXIT_PIN

  fun isYouTubeUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val lower = trimmed.lowercase()
    if (lower.startsWith("vnd.youtube:")) return true
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
    val host = extractHost(trimmed) ?: return false
    return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
  }

  fun isWhatsAppUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val lower = trimmed.lowercase()
    if (lower.startsWith("whatsapp://")) return true
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
    val host = extractHost(trimmed) ?: return false
    return host == "wa.me" || host == "whatsapp.com" || host.endsWith(".whatsapp.com")
  }

  fun isExternalYouTubeOrWhatsApp(rawUrl: String): Boolean =
    isYouTubeUrl(rawUrl) || isWhatsAppUrl(rawUrl)

  fun shouldAllowInExamWebView(rawUrl: String): Boolean {
    val lower = rawUrl.trim().lowercase()
    if (lower == "about:blank") return true
    if (isExternalYouTubeOrWhatsApp(rawUrl)) return false
    return lower.startsWith("https://")
  }

  fun shouldAllowDownloadUrl(rawUrl: String): Boolean {
    val lower = rawUrl.trim().lowercase()
    return lower.startsWith("https://")
  }

  fun sanitizeDownloadFileName(rawFileName: String): String {
    val cleaned =
      rawFileName
        .trim()
        .replace("..", "")
        .replace("/", "_")
        .replace("\\", "_")
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trim('_')
    return if (cleaned.isEmpty()) "exampro_file.pdf" else cleaned
  }

  private fun extractHost(url: String): String? =
    try {
      URI(url).host?.lowercase()
    } catch (_: Exception) {
      null
    }
}
