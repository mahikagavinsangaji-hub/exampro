package com.example

import com.example.data.ExamSecurityPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamConfigTest {

  @Test
  fun verifyExitPin_accepts12345Only() {
    assertTrue(ExamSecurityPolicy.verifyExitPin("12345"))
    assertTrue(ExamSecurityPolicy.verifyExitPin(" 12345 "))
    assertFalse(ExamSecurityPolicy.verifyExitPin("130592"))
    assertFalse(ExamSecurityPolicy.verifyExitPin(""))
  }

  @Test
  fun externalYouTubeAndWhatsApp_detectedCorrectly() {
    assertTrue(ExamSecurityPolicy.isExternalYouTubeOrWhatsApp("https://www.youtube.com/watch?v=abc"))
    assertTrue(ExamSecurityPolicy.isExternalYouTubeOrWhatsApp("https://youtu.be/abc"))
    assertTrue(ExamSecurityPolicy.isExternalYouTubeOrWhatsApp("vnd.youtube:abc"))
    assertTrue(ExamSecurityPolicy.isExternalYouTubeOrWhatsApp("https://wa.me/6285692777761"))
    assertTrue(ExamSecurityPolicy.isExternalYouTubeOrWhatsApp("https://api.whatsapp.com/send?phone=6285"))
    assertTrue(ExamSecurityPolicy.isExternalYouTubeOrWhatsApp("whatsapp://send?text=hi"))

    assertFalse(
      ExamSecurityPolicy.isExternalYouTubeOrWhatsApp(
        "https://gerbang-ujian-token.ai.studio/"
      )
    )
  }

  @Test
  fun examWebViewPolicy_allowsOnlySafeExamHttpsUrls() {
    assertTrue(
      ExamSecurityPolicy.shouldAllowInExamWebView(
        "https://gerbang-ujian-token.ai.studio/"
      )
    )
    assertTrue(ExamSecurityPolicy.shouldAllowInExamWebView("about:blank"))

    // External YouTube/WA are intercepted to open outside WebView
    assertFalse(ExamSecurityPolicy.shouldAllowInExamWebView("https://wa.me/6285692777761"))
    assertFalse(ExamSecurityPolicy.shouldAllowInExamWebView("https://youtu.be/xyz"))

    // Dangerous / insecure schemes remain blocked
    assertFalse(ExamSecurityPolicy.shouldAllowInExamWebView("http://example.com"))
    assertFalse(ExamSecurityPolicy.shouldAllowInExamWebView("javascript:alert(1)"))
    assertFalse(ExamSecurityPolicy.shouldAllowInExamWebView("file:///etc/passwd"))
  }

  @Test
  fun downloadPolicy_allowsOnlyHttpsAndSanitizesNames() {
    assertTrue(ExamSecurityPolicy.shouldAllowDownloadUrl("https://portal.ujian.id/kartu.pdf"))
    assertFalse(ExamSecurityPolicy.shouldAllowDownloadUrl("http://portal.ujian.id/kartu.pdf"))
    assertFalse(ExamSecurityPolicy.shouldAllowDownloadUrl("file:///sdcard/secret.txt"))
    assertFalse(ExamSecurityPolicy.shouldAllowDownloadUrl("javascript:alert(1)"))

    assertEquals(
      "kartu_ujian.pdf",
      ExamSecurityPolicy.sanitizeDownloadFileName("../../kartu ujian.pdf"),
    )
    assertEquals(
      "exampro_file.pdf",
      ExamSecurityPolicy.sanitizeDownloadFileName("///"),
    )
  }
}
