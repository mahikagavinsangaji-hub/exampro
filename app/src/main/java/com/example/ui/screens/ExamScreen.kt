package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Environment
import android.os.Message
import android.view.ActionMode
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.BrowserMode
import com.example.data.DeviceStatus
import com.example.data.ExamSecurityPolicy
import com.example.data.SignalType
import com.example.data.rememberDeviceStatus
import com.example.ui.components.PinOrTokenDialog
import com.example.ui.theme.CrimsonAccent
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.OnCrimsonContainer
import java.util.UUID
import kotlinx.coroutines.delay

private data class ExamTabState(
  val id: String = UUID.randomUUID().toString(),
  val initialUrl: String?,
  val transportMsg: Message? = null,
  var webView: WebView? = null,
  var progress: Int = 0,
  var errorText: String? = null,
)

@Composable
fun ExamScreen(
  onExitExam: () -> Unit,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val activity = remember(context) { context.findActivity() }
  val deviceStatus = rememberDeviceStatus()

  val targetUrl = stringResource(R.string.default_exam_url)
  val honestyText = stringResource(R.string.exam_honesty_warning)
  val externalAppErrorText = stringResource(R.string.external_app_open_error)
  val cameraDeniedText = stringResource(R.string.camera_permission_denied)
  val micDeniedText = stringResource(R.string.mic_permission_denied)
  val mediaDeniedText = stringResource(R.string.media_permission_denied)
  val downloadFailedText = stringResource(R.string.download_failed)
  val overlayWarningText = stringResource(R.string.overlay_detected_warning)

  var showExitPinDialog by remember { mutableStateOf(false) }
  var exitPinError by remember { mutableStateOf<String?>(null) }
  var showHonestyDialog by remember { mutableStateOf(false) }
  var authorizedExit by remember { mutableStateOf(false) }
  var isExternalLaunchSuspended by remember { mutableStateOf(false) }
  var isSystemPromptSuspended by remember { mutableStateOf(false) }
  var isSplitScreenActive by remember {
    mutableStateOf(
      activity?.let { it.isInMultiWindowMode || it.isInPictureInPictureMode } == true,
    )
  }
  var isScreenUnpinned by remember { mutableStateOf(false) }
  var securityGraceStartAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var lastOverlayToastAt by remember { mutableLongStateOf(0L) }

  var pendingWebPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }
  var pendingFilePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

  val tabs = remember { mutableStateListOf(ExamTabState(initialUrl = targetUrl)) }
  var activeTabIndex by remember { mutableIntStateOf(0) }
  val currentTab = tabs.getOrNull(activeTabIndex) ?: tabs.firstOrNull()

  fun checkMultiWindowMode(): Boolean =
    activity?.let { it.isInMultiWindowMode || it.isInPictureInPictureMode } == true

  fun checkScreenPinned(): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
  }

  fun applyImmersiveMode() {
    val window = activity?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    controller.hide(WindowInsetsCompat.Type.systemBars())
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
  }

  fun activateExamSecurity() {
    isSplitScreenActive = checkMultiWindowMode()
    val window = activity?.window
    if (window != null) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      val attrs = window.attributes
      if (attrs.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL) {
        attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        window.attributes = attrs
      }
      applyImmersiveMode()
    }
    securityGraceStartAt = System.currentTimeMillis()
    runCatching {
      val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
      if (am?.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
        activity?.startLockTask()
      }
    }
    if (checkScreenPinned()) {
      isScreenUnpinned = false
    }
  }

  LaunchedEffect(authorizedExit, isExternalLaunchSuspended, isSystemPromptSuspended) {
    if (!authorizedExit && !isExternalLaunchSuspended && !isSystemPromptSuspended) {
      while (true) {
        delay(600L)
        val pastGrace = (System.currentTimeMillis() - securityGraceStartAt) > 1500L
        if (pastGrace) {
          isScreenUnpinned = !checkScreenPinned()
        }
      }
    } else {
      isScreenUnpinned = false
    }
  }

  val mediaPermissionsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
      isSystemPromptSuspended = false
      activateExamSecurity()
      val req = pendingWebPermissionRequest
      pendingWebPermissionRequest = null
      if (req != null) {
        val wantsVideo = req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        val wantsAudio = req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        val cameraGranted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val micGranted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        val grantedResources = buildList {
          if (wantsVideo && cameraGranted) add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
          if (wantsAudio && micGranted) add(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        }

        if (grantedResources.isNotEmpty()) {
          runCatching { req.grant(grantedResources.toTypedArray()) }
        } else {
          runCatching { req.deny() }
        }

        val deniedCamera = wantsVideo && !cameraGranted
        val deniedMic = wantsAudio && !micGranted
        when {
          deniedCamera && deniedMic ->
            Toast.makeText(context, mediaDeniedText, Toast.LENGTH_LONG).show()
          deniedCamera ->
            Toast.makeText(context, cameraDeniedText, Toast.LENGTH_LONG).show()
          deniedMic ->
            Toast.makeText(context, micDeniedText, Toast.LENGTH_LONG).show()
        }
      } else if (results.values.any { !it }) {
        Toast.makeText(context, mediaDeniedText, Toast.LENGTH_LONG).show()
      }
    }

  val singleMediaPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      isSystemPromptSuspended = false
      activateExamSecurity()
      val callback = pendingFilePathCallback
      pendingFilePathCallback = null
      callback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

  val multiMediaPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
      isSystemPromptSuspended = false
      activateExamSecurity()
      val callback = pendingFilePathCallback
      pendingFilePathCallback = null
      callback?.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
    }

  val documentPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      isSystemPromptSuspended = false
      activateExamSecurity()
      val callback = pendingFilePathCallback
      pendingFilePathCallback = null
      callback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

  fun handleWebMediaPermissionRequest(request: PermissionRequest) {
    val wantsVideo = request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
    val wantsAudio = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
    if (!wantsVideo && !wantsAudio) {
      runCatching { request.deny() }
      return
    }

    val missingPermissions = buildList {
      if (
        wantsVideo &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
        PackageManager.PERMISSION_GRANTED
      ) {
        add(Manifest.permission.CAMERA)
      }
      if (
        wantsAudio &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
      ) {
        add(Manifest.permission.RECORD_AUDIO)
      }
    }

    if (missingPermissions.isEmpty()) {
      val toGrant = buildList {
        if (wantsVideo) add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        if (wantsAudio) add(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
      }
      runCatching { request.grant(toGrant.toTypedArray()) }
    } else {
      pendingWebPermissionRequest?.let { oldReq -> runCatching { oldReq.deny() } }
      pendingWebPermissionRequest = request
      isSystemPromptSuspended = true
      mediaPermissionsLauncher.launch(missingPermissions.toTypedArray())
    }
  }

  fun handleShowFileChooser(
    filePathCallback: ValueCallback<Array<Uri>>?,
    allowMultiple: Boolean,
    acceptTypes: Array<String>?,
  ): Boolean {
    if (filePathCallback == null) return false
    pendingFilePathCallback?.onReceiveValue(null)
    pendingFilePathCallback = filePathCallback
    isSystemPromptSuspended = true

    val normalizedAccepts =
      acceptTypes
        ?.map { it.trim().lowercase() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()
    val wantsDocuments =
      normalizedAccepts.any {
        it.contains("pdf") ||
          it.contains("document") ||
          it.contains("msword") ||
          it.contains("text/") ||
          it == "*/*"
      }
    val wantsOnlyImages = normalizedAccepts.isEmpty() || normalizedAccepts.all { it.startsWith("image/") }

    val launched =
      runCatching {
        if (wantsDocuments && !wantsOnlyImages) {
          documentPickerLauncher.launch(arrayOf("application/pdf", "image/*", "*/*"))
        } else {
          val mediaRequest = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          if (allowMultiple) {
            multiMediaPickerLauncher.launch(mediaRequest)
          } else {
            singleMediaPickerLauncher.launch(mediaRequest)
          }
        }
      }.isSuccess
    if (!launched) {
      isSystemPromptSuspended = false
      pendingFilePathCallback?.onReceiveValue(null)
      pendingFilePathCallback = null
    }
    return launched
  }

  fun handleDownloadRequest(
    url: String,
    userAgent: String,
    contentDisposition: String,
    mimetype: String,
  ) {
    if (!ExamSecurityPolicy.shouldAllowDownloadUrl(url)) {
      Toast.makeText(context, downloadFailedText, Toast.LENGTH_LONG).show()
      return
    }
    val guessedName = URLUtil.guessFileName(url, contentDisposition, mimetype)
    val safeFileName = ExamSecurityPolicy.sanitizeDownloadFileName(guessedName)
    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
    if (dm == null) {
      Toast.makeText(context, downloadFailedText, Toast.LENGTH_LONG).show()
      return
    }

    val enqueued =
      runCatching {
        val request =
          DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(safeFileName)
            setDescription("ExamPro")
            if (mimetype.isNotBlank()) {
              setMimeType(mimetype)
            }
            val cookies = CookieManager.getInstance().getCookie(url)
            if (!cookies.isNullOrBlank()) {
              addRequestHeader("Cookie", cookies)
            }
            if (userAgent.isNotBlank()) {
              addRequestHeader("User-Agent", userAgent)
            }
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFileName)
            } else {
              setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeFileName)
            }
          }
        dm.enqueue(request)
      }.isSuccess

    if (enqueued) {
      Toast.makeText(
        context,
        context.getString(R.string.download_started, safeFileName),
        Toast.LENGTH_LONG,
      ).show()
    } else {
      Toast.makeText(context, downloadFailedText, Toast.LENGTH_LONG).show()
    }
  }

  fun handleOverlayTouchBlocked() {
    val now = System.currentTimeMillis()
    if (now - lastOverlayToastAt > 3000L) {
      lastOverlayToastAt = now
      Toast.makeText(context, overlayWarningText, Toast.LENGTH_LONG).show()
    }
  }

  fun suspendSecurityForExternalApp() {
    isExternalLaunchSuspended = true
    val window = activity?.window
    window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    runCatching { activity?.stopLockTask() }
    if (window != null) {
      WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
    }
  }

  fun openExternalYouTubeOrWhatsApp(url: String) {
    suspendSecurityForExternalApp()
    val launched =
      runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
      }.isSuccess
    if (!launched) {
      isExternalLaunchSuspended = false
      activateExamSecurity()
      Toast.makeText(context, externalAppErrorText, Toast.LENGTH_SHORT).show()
    }
  }

  fun triggerHonestyAlert() {
    if (isExternalLaunchSuspended || isSystemPromptSuspended || authorizedExit) return
    showHonestyDialog = true
    Toast.makeText(context, honestyText, Toast.LENGTH_LONG).show()
  }

  // Block system back navigation and warn "Jagalah Kejujuran"
  BackHandler(enabled = true) {
    triggerHonestyAlert()
  }

  // Apply Fullscreen Immersive Mode, FLAG_SECURE, KeepScreenOn, steady full brightness, and LockTask pinning
  DisposableEffect(activity, view) {
    val window = activity?.window
    val controller =
      if (window != null) WindowCompat.getInsetsController(window, view) else null

    activateExamSecurity()

    val layoutChangeListener =
      View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        isSplitScreenActive = checkMultiWindowMode()
      }
    view.addOnLayoutChangeListener(layoutChangeListener)

    val focusListener =
      ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
        isSplitScreenActive = checkMultiWindowMode()
        if (hasFocus) {
          if (isExternalLaunchSuspended) {
            isExternalLaunchSuspended = false
            activateExamSecurity()
          } else {
            applyImmersiveMode()
            if (!authorizedExit && !isSystemPromptSuspended) {
              isScreenUnpinned = !checkScreenPinned()
            }
          }
        } else {
          val pastGracePeriod = (System.currentTimeMillis() - securityGraceStartAt) > 2500L
          if (
            pastGracePeriod &&
            !isExternalLaunchSuspended &&
            !isSystemPromptSuspended &&
            !authorizedExit &&
            !showExitPinDialog &&
            !showHonestyDialog
          ) {
            triggerHonestyAlert()
          }
        }
      }
    view.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          isSplitScreenActive = checkMultiWindowMode()
          if (isExternalLaunchSuspended) {
            isExternalLaunchSuspended = false
            activateExamSecurity()
          } else {
            applyImmersiveMode()
            if (!authorizedExit && !isSystemPromptSuspended) {
              isScreenUnpinned = !checkScreenPinned()
            }
          }
        }
        Lifecycle.Event.ON_PAUSE,
        Lifecycle.Event.ON_STOP -> {
          if (!authorizedExit && !isExternalLaunchSuspended && !isSystemPromptSuspended) {
            triggerHonestyAlert()
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    onDispose {
      if (authorizedExit) {
        clearExamWebSessionData(tabs)
      }
      pendingWebPermissionRequest?.let { req -> runCatching { req.deny() } }
      pendingWebPermissionRequest = null
      pendingFilePathCallback?.onReceiveValue(null)
      pendingFilePathCallback = null
      view.removeOnLayoutChangeListener(layoutChangeListener)
      view.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      if (window != null) {
        val attrs = window.attributes
        if (attrs.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
          attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
          window.attributes = attrs
        }
      }
      controller?.show(WindowInsetsCompat.Type.systemBars())
      runCatching { activity?.stopLockTask() }
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
  ) {
    // WebView Layer (renders all open tabs; only active tab is visible, tab icon stays hidden)
    tabs.forEachIndexed { index, tab ->
      key(tab.id) {
        val isVisible = index == activeTabIndex
        Box(
          modifier = if (isVisible) Modifier.fillMaxSize() else Modifier.size(0.dp),
        ) {
          ExamWebView(
            tab = tab,
            browserMode = BrowserMode.LITE,
            onProgressChanged = { pct ->
              val pos = tabs.indexOfFirst { it.id == tab.id }
              if (pos >= 0) {
                tabs[pos] = tabs[pos].copy(progress = pct)
              }
            },
            onError = { errMsg ->
              val pos = tabs.indexOfFirst { it.id == tab.id }
              if (pos >= 0) {
                tabs[pos] = tabs[pos].copy(errorText = errMsg)
              }
            },
            onOpenExternalYouTubeOrWhatsApp = { externalUrl ->
              // Close blank popup tab if this external link came from a new window request
              val pos = tabs.indexOfFirst { it.id == tab.id }
              if (pos > 0 && tab.initialUrl == null && tabs.size > 1) {
                tabs.removeAt(pos)
                activeTabIndex = (pos - 1).coerceIn(0, tabs.lastIndex)
              }
              openExternalYouTubeOrWhatsApp(externalUrl)
            },
            onMediaPermissionRequested = { request ->
              handleWebMediaPermissionRequest(request)
            },
            onShowFileChooser = { callback, allowMultiple, acceptTypes ->
              handleShowFileChooser(callback, allowMultiple, acceptTypes)
            },
            onDownloadRequested = { url, userAgent, contentDisposition, mimetype ->
              handleDownloadRequest(url, userAgent, contentDisposition, mimetype)
            },
            onOverlayTouchBlocked = {
              handleOverlayTouchBlocked()
            },
            onOpenNewTab = { transportMsg ->
              val newTab = ExamTabState(initialUrl = null, transportMsg = transportMsg)
              tabs.add(newTab)
              activeTabIndex = tabs.lastIndex
            },
            onCloseTab = {
              val pos = tabs.indexOfFirst { it.id == tab.id }
              if (pos >= 0 && tabs.size > 1) {
                tabs.removeAt(pos)
                activeTabIndex = (pos - 1).coerceIn(0, tabs.lastIndex)
              }
            },
          )
        }
      }
    }

    // Error fallback banner if SSL or network error occurs
    if (!currentTab?.errorText.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, CrimsonAccent.copy(alpha = 0.45f)),
        modifier =
          Modifier.align(Alignment.Center)
            .padding(24.dp),
      ) {
        Column(
          modifier = Modifier.padding(22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = CrimsonContainer,
            modifier = Modifier.size(52.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = CrimsonAccent,
                modifier = Modifier.size(28.dp),
              )
            }
          }
          Text(
            text = currentTab.errorText.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = {
              val pos = activeTabIndex.coerceIn(0, tabs.lastIndex)
              tabs[pos] = tabs[pos].copy(errorText = null)
              tabs[pos].webView?.loadUrl(targetUrl)
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Muat Ulang", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // Loading bar at very top with smooth animated progress
    val progress = currentTab?.progress ?: 0
    val animatedProgress by
      animateFloatAsState(
        targetValue = (progress / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180),
        label = "webview_progress",
      )
    AnimatedVisibility(
      visible = progress in 1..99,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
    ) {
      LinearProgressIndicator(
        progress = { animatedProgress },
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        strokeCap = StrokeCap.Round,
        modifier = Modifier.fillMaxWidth().height(4.dp),
      )
    }

    // Top-Left: Battery & Signal Status Pill
    DeviceStatusPill(
      status = deviceStatus,
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(start = 12.dp, top = 12.dp)
          .testTag("exam_status_pill"),
    )

    // Full-screen blocker when Split-Screen / Multi-Window mode is detected
    if (isSplitScreenActive && !authorizedExit) {
      Surface(
        color = MaterialTheme.colorScheme.background,
        modifier =
          Modifier.fillMaxSize()
            .testTag("split_screen_blocker"),
      ) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(28.dp),
            color = CrimsonContainer,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, CrimsonAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = CrimsonAccent.copy(alpha = 0.14f),
                modifier = Modifier.size(56.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = CrimsonAccent,
                    modifier = Modifier.size(32.dp),
                  )
                }
              }
              Text(
                text = stringResource(R.string.split_screen_warning_title),
                style = MaterialTheme.typography.titleLarge,
                color = OnCrimsonContainer,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
              )
              Text(
                text = stringResource(R.string.split_screen_warning_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = OnCrimsonContainer,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }

    // Full-screen blocker when Screen Pinning (LockTask) is cancelled mid-exam
    if (
      isScreenUnpinned &&
      !isSplitScreenActive &&
      !authorizedExit &&
      !isExternalLaunchSuspended &&
      !isSystemPromptSuspended
    ) {
      Surface(
        color = MaterialTheme.colorScheme.background,
        modifier =
          Modifier.fillMaxSize()
            .testTag("unpinned_screen_blocker"),
      ) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(28.dp),
            color = CrimsonContainer,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, CrimsonAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = CrimsonAccent.copy(alpha = 0.14f),
                modifier = Modifier.size(56.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = CrimsonAccent,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }
              Text(
                text = stringResource(R.string.exam_unpinned_title),
                style = MaterialTheme.typography.titleLarge,
                color = OnCrimsonContainer,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
              )
              Text(
                text = stringResource(R.string.exam_unpinned_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = OnCrimsonContainer,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = { activateExamSecurity() },
                shape = RoundedCornerShape(16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = CrimsonAccent,
                    contentColor = Color.White,
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("exam_repin_button"),
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.exam_repin_btn),
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }

    // Bottom-Left: Exit Button with PIN 12345
    Surface(
      onClick = {
        exitPinError = null
        showExitPinDialog = true
      },
      shape = CircleShape,
      color = CrimsonAccent.copy(alpha = 0.95f),
      contentColor = Color.White,
      shadowElevation = 8.dp,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
      modifier =
        Modifier.align(Alignment.BottomStart)
          .padding(start = 14.dp, bottom = 14.dp)
          .minimumInteractiveComponentSize()
          .testTag("exam_exit_button"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Icon(
          painter = painterResource(id = R.drawable.ic_exit_to_app),
          contentDescription = stringResource(R.string.btn_exit),
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = stringResource(R.string.btn_exit),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }

  // Exit PIN 12345 Dialog
  if (showExitPinDialog) {
    val wrongPinText = stringResource(R.string.exam_wrong_pin)
    PinOrTokenDialog(
      title = stringResource(R.string.exam_pin_exit_title),
      prompt = stringResource(R.string.exam_pin_exit_prompt),
      label = "PIN Keluar",
      confirmButtonText = stringResource(R.string.btn_exit),
      maxLength = 5,
      maskInput = true,
      errorMessage = exitPinError,
      inputTestTag = "exam_exit_pin_input",
      confirmTestTag = "exam_exit_pin_confirm",
      onDismiss = { showExitPinDialog = false },
      onConfirm = { entered ->
        if (ExamSecurityPolicy.verifyExitPin(entered)) {
          authorizedExit = true
          showExitPinDialog = false
          exitPinError = null
          clearExamWebSessionData(tabs)
          runCatching { activity?.stopLockTask() }
          onExitExam()
        } else {
          exitPinError = wrongPinText
        }
      },
    )
  }

  // "Jagalah Kejujuran" Warning Dialog when forced exit / back button attempted
  if (showHonestyDialog) {
    AlertDialog(
      onDismissRequest = { showHonestyDialog = false },
      shape = RoundedCornerShape(28.dp),
      containerColor = CrimsonContainer,
      tonalElevation = 8.dp,
      icon = {
        Surface(
          shape = CircleShape,
          color = CrimsonAccent.copy(alpha = 0.14f),
          modifier = Modifier.size(56.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Warning,
              contentDescription = null,
              tint = CrimsonAccent,
              modifier = Modifier.size(32.dp),
            )
          }
        }
      },
      title = {
        Text(
          text = honestyText,
          style = MaterialTheme.typography.headlineMedium,
          color = OnCrimsonContainer,
          fontWeight = FontWeight.ExtraBold,
          textAlign = TextAlign.Center,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.exam_honesty_detail),
          style = MaterialTheme.typography.bodyMedium,
          color = OnCrimsonContainer,
          textAlign = TextAlign.Center,
        )
      },
      confirmButton = {
        Button(
          onClick = { showHonestyDialog = false },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("honesty_dialog_dismiss"),
        ) {
          Text("Kembali ke Ujian", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
    )
  }
}

@Composable
private fun DeviceStatusPill(
  status: DeviceStatus,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    tonalElevation = 3.dp,
    shadowElevation = 6.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Signal Indicator with subtle live status dot
      val signalIconRes =
        when (status.signalType) {
          SignalType.WIFI -> R.drawable.ic_wifi
          SignalType.CELLULAR,
          SignalType.ETHERNET -> R.drawable.ic_signal_cellular_alt
          SignalType.OFFLINE -> R.drawable.ic_signal_wifi_off
        }
      val signalTint =
        if (status.signalType == SignalType.OFFLINE) CrimsonAccent else EmeraldSuccess
      Box(
        modifier =
          Modifier.size(7.dp)
            .background(color = signalTint, shape = CircleShape),
      )
      Icon(
        painter = painterResource(id = signalIconRes),
        contentDescription = "Status Sinyal",
        tint = signalTint,
        modifier = Modifier.size(16.dp),
      )

      Box(
        modifier =
          Modifier.width(1.dp)
            .height(14.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
      )

      // Battery Indicator
      val batteryIconRes =
        when {
          status.isCharging -> R.drawable.ic_battery_charging_full
          status.batteryPercent <= 15 -> R.drawable.ic_battery_alert
          status.batteryPercent >= 80 -> R.drawable.ic_battery_full
          else -> R.drawable.ic_battery_std
        }
      val batteryTint =
        when {
          status.isCharging -> EmeraldSuccess
          status.batteryPercent <= 15 -> CrimsonAccent
          else -> MaterialTheme.colorScheme.onSurface
        }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Icon(
          painter = painterResource(id = batteryIconRes),
          contentDescription = "Status Baterai",
          tint = batteryTint,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "${status.batteryPercent}%",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

private class SecureExamWebView(
  context: Context,
  private val onOverlayTouchBlocked: () -> Unit,
) : WebView(context) {
  init {
    filterTouchesWhenObscured = true
    isLongClickable = false
    isHapticFeedbackEnabled = false
    setOnLongClickListener { true }
  }

  override fun onFilterTouchEventForSecurity(event: MotionEvent): Boolean {
    val allowed = super.onFilterTouchEventForSecurity(event)
    if (!allowed && event.actionMasked == MotionEvent.ACTION_DOWN) {
      onOverlayTouchBlocked()
    }
    return allowed
  }

  override fun startActionMode(callback: ActionMode.Callback?): ActionMode? = null

  override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? = null
}

private fun clearExamWebSessionData(tabs: List<ExamTabState>) {
  runCatching {
    tabs.forEach { tab ->
      tab.webView?.apply {
        clearCache(true)
        clearHistory()
        clearFormData()
      }
    }
    WebStorage.getInstance().deleteAllData()
    val cookieManager = CookieManager.getInstance()
    cookieManager.removeSessionCookies(null)
    cookieManager.removeAllCookies(null)
    cookieManager.flush()
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ExamWebView(
  tab: ExamTabState,
  browserMode: BrowserMode,
  onProgressChanged: (Int) -> Unit,
  onError: (String?) -> Unit,
  onOpenExternalYouTubeOrWhatsApp: (String) -> Unit,
  onMediaPermissionRequested: (PermissionRequest) -> Unit,
  onShowFileChooser: (ValueCallback<Array<Uri>>?, Boolean, Array<String>?) -> Boolean,
  onDownloadRequested: (String, String, String, String) -> Unit,
  onOverlayTouchBlocked: () -> Unit,
  onOpenNewTab: (Message) -> Unit,
  onCloseTab: () -> Unit,
) {
  AndroidView(
    factory = { ctx ->
      SecureExamWebView(ctx, onOverlayTouchBlocked).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        configureWebSettings(settings, browserMode)

        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
          onDownloadRequested(url, userAgent, contentDisposition, mimetype)
        }

        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val url = request?.url?.toString().orEmpty()
              if (ExamSecurityPolicy.isExternalYouTubeOrWhatsApp(url)) {
                onOpenExternalYouTubeOrWhatsApp(url)
                return true
              }
              return !ExamSecurityPolicy.shouldAllowInExamWebView(url)
            }

            override fun onPageStarted(
              view: WebView?,
              url: String?,
              favicon: Bitmap?,
            ) {
              super.onPageStarted(view, url, favicon)
              onError(null)
            }

            override fun onReceivedError(
              view: WebView?,
              request: WebResourceRequest?,
              error: WebResourceError?,
            ) {
              super.onReceivedError(view, request, error)
              if (request?.isForMainFrame == true) {
                onError("Gagal memuat halaman ujian. Periksa koneksi internet Anda.")
              }
            }

            override fun onReceivedSslError(
              view: WebView?,
              handler: SslErrorHandler?,
              error: SslError?,
            ) {
              // Play Protect compliance: NEVER call handler.proceed()
              handler?.cancel()
              onError("Koneksi diblokir karena sertifikat SSL situs tidak valid.")
            }

            override fun onRenderProcessGone(
              view: WebView?,
              detail: RenderProcessGoneDetail?,
            ): Boolean {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                onError("Proses render halaman terputus. Tekan Muat Ulang untuk melanjutkan.")
                return true
              }
              return super.onRenderProcessGone(view, detail)
            }
          }

        webChromeClient =
          object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
              onProgressChanged(newProgress)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
              if (request == null) return
              post { onMediaPermissionRequested(request) }
            }

            override fun onShowFileChooser(
              webView: WebView?,
              filePathCallback: ValueCallback<Array<Uri>>?,
              fileChooserParams: FileChooserParams?,
            ): Boolean {
              val allowMultiple =
                fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
              return onShowFileChooser(filePathCallback, allowMultiple, fileChooserParams?.acceptTypes)
            }

            override fun onCreateWindow(
              view: WebView?,
              isDialog: Boolean,
              isUserGesture: Boolean,
              resultMsg: Message?,
            ): Boolean {
              if (resultMsg != null) {
                onOpenNewTab(resultMsg)
                return true
              }
              return false
            }

            override fun onCloseWindow(window: WebView?) {
              onCloseTab()
            }
          }

        tab.webView = this

        val transport = tab.transportMsg?.obj as? WebView.WebViewTransport
        if (transport != null) {
          transport.webView = this
          tab.transportMsg.sendToTarget()
        } else if (!tab.initialUrl.isNullOrBlank()) {
          loadUrl(tab.initialUrl)
        }
      }
    },
    onRelease = { webView ->
      runCatching {
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
      }
    },
    modifier = Modifier.fillMaxSize().testTag("exam_webview"),
  )
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureWebSettings(settings: WebSettings, mode: BrowserMode) {
  settings.javaScriptEnabled = true
  settings.domStorageEnabled = true
  settings.setSupportMultipleWindows(true)
  settings.javaScriptCanOpenWindowsAutomatically = true

  // Google Play security hardening
  settings.allowFileAccess = false
  settings.allowContentAccess = false
  settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

  when (mode) {
    BrowserMode.LITE -> {
      settings.useWideViewPort = false
      settings.loadWithOverviewMode = true
      settings.builtInZoomControls = false
      settings.displayZoomControls = false
      settings.mediaPlaybackRequiresUserGesture = false
      settings.cacheMode = WebSettings.LOAD_DEFAULT
      settings.userAgentString =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }
    BrowserMode.STANDARD -> {
      settings.useWideViewPort = true
      settings.loadWithOverviewMode = true
      settings.builtInZoomControls = true
      settings.displayZoomControls = false
      settings.mediaPlaybackRequiresUserGesture = false
      settings.cacheMode = WebSettings.LOAD_DEFAULT
      settings.userAgentString =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
