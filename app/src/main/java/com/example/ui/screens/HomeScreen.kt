package com.example.ui.screens

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.CrimsonAccent
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.OnCrimsonContainer
import com.example.ui.theme.OnEmeraldContainer
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
  onStartExam: () -> Unit,
) {
  val bgTop = MaterialTheme.colorScheme.background
  val bgBottom = MaterialTheme.colorScheme.surfaceVariant
  val primaryColor = MaterialTheme.colorScheme.primary
  val tertiaryColor = MaterialTheme.colorScheme.tertiary
  val primaryGlow = primaryColor.copy(alpha = 0.10f)
  val cyanGlow = tertiaryColor.copy(alpha = 0.08f)
  val dotColor = primaryColor.copy(alpha = 0.06f)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val activity = remember(context) { context.findActivity() }

  fun checkScreenPinned(): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
  }

  var showTermsDialog by remember { mutableStateOf(false) }
  var isTermsAccepted by remember { mutableStateOf(false) }
  var isScreenPinned by remember { mutableStateOf(checkScreenPinned()) }
  var hasAttemptedPin by remember { mutableStateOf(false) }
  var isEntered by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    isEntered = true
  }

  LaunchedEffect(showTermsDialog) {
    if (showTermsDialog) {
      isScreenPinned = checkScreenPinned()
      while (true) {
        delay(300L)
        isScreenPinned = checkScreenPinned()
      }
    }
  }

  DisposableEffect(lifecycleOwner, showTermsDialog) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && showTermsDialog) {
        isScreenPinned = checkScreenPinned()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val ctaInteractionSource = remember { MutableInteractionSource() }
  val isCtaPressed by ctaInteractionSource.collectIsPressedAsState()
  val ctaScale by
    animateFloatAsState(
      targetValue = if (isCtaPressed) 0.97f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "cta_scale",
    )

  Scaffold(
    containerColor = bgTop,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(Brush.verticalGradient(listOf(bgTop, bgBottom.copy(alpha = 0.72f), bgTop)))
          .drawBehind {
            // Architectural subtle dot-grid backdrop
            val spacing = 28.dp.toPx()
            val maxY = size.height * 0.55f
            var y = spacing
            while (y < maxY) {
              var x = spacing
              while (x < size.width) {
                drawCircle(
                  color = dotColor,
                  radius = 1.25.dp.toPx(),
                  center = Offset(x, y),
                )
                x += spacing
              }
              y += spacing
            }

            // Layered ambient light halos
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(primaryGlow, Color.Transparent),
                  center = Offset(size.width * 0.25f, size.height * 0.18f),
                  radius = size.minDimension * 0.65f,
                ),
              radius = size.minDimension * 0.65f,
              center = Offset(size.width * 0.25f, size.height * 0.18f),
            )
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(cyanGlow, Color.Transparent),
                  center = Offset(size.width * 0.82f, size.height * 0.34f),
                  radius = size.minDimension * 0.55f,
                ),
              radius = size.minDimension * 0.55f,
              center = Offset(size.width * 0.82f, size.height * 0.34f),
            )
          }
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 22.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Main Center Hero Section
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        val easeOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        androidx.compose.animation.AnimatedVisibility(
          visible = isEntered,
          enter =
            fadeIn(tween(300, easing = easeOut)) +
              slideInVertically(tween(320, easing = easeOut)) { it / 10 },
        ) {
          Column(
            modifier =
              Modifier.widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            // Security badge pill
            Surface(
              shape = CircleShape,
              color = EmeraldContainer.copy(alpha = 0.92f),
              contentColor = OnEmeraldContainer,
              border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.28f)),
              shadowElevation = 2.dp,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Icon(
                  painter = painterResource(id = R.drawable.ic_verified_user),
                  contentDescription = null,
                  tint = EmeraldSuccess,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Exam Browser Terproteksi",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            // App Logo with modern ambient halo frame
            Box(contentAlignment = Alignment.Center) {
              Surface(
                shape = RoundedCornerShape(38.dp),
                color = primaryColor.copy(alpha = 0.08f),
                modifier = Modifier.size(150.dp),
              ) {}
              Card(
                shape = RoundedCornerShape(34.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border =
                  BorderStroke(
                    width = 1.5.dp,
                    brush =
                      Brush.linearGradient(
                        listOf(
                          primaryColor.copy(alpha = 0.35f),
                          tertiaryColor.copy(alpha = 0.25f),
                          MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        ),
                      ),
                  ),
              ) {
                Image(
                  painter = painterResource(id = R.drawable.test_room_logo),
                  contentDescription = stringResource(R.string.app_name),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(134.dp).clip(RoundedCornerShape(34.dp)),
                )
              }
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
              )
              Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Primary Action: Peserta Ujian (Gradient Expressive Pill CTA)
            Button(
              onClick = {
                isTermsAccepted = false
                hasAttemptedPin = false
                isScreenPinned = checkScreenPinned()
                showTermsDialog = true
              },
              interactionSource = ctaInteractionSource,
              shape = RoundedCornerShape(20.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = Color.Transparent,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              contentPadding = PaddingValues(0.dp),
              elevation =
                ButtonDefaults.buttonElevation(
                  defaultElevation = 8.dp,
                  pressedElevation = 3.dp,
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .height(62.dp)
                  .graphicsLayer {
                    scaleX = ctaScale
                    scaleY = ctaScale
                  }
                  .background(
                    brush = Brush.horizontalGradient(listOf(primaryColor, tertiaryColor)),
                    shape = RoundedCornerShape(20.dp),
                  )
                  .testTag("peserta_ujian_button"),
            ) {
              Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Surface(
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.22f),
                  modifier = Modifier.size(32.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.PlayArrow,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = stringResource(R.string.btn_exam_participant),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }

            // Frosted bento info card about active security mode
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
              tonalElevation = 2.dp,
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      painter = painterResource(id = R.drawable.ic_security),
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Text(
                  text =
                    "Saat ujian dimulai, layar penuh, blokir tangkapan layar, dan penguncian navigasi diaktifkan secara otomatis.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Bottom Info: Exit PIN above Footer Credit
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          tonalElevation = 1.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = stringResource(R.string.exit_pin_info),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("exit_pin_info_text"),
            )
          }
        }

        Text(
          text = stringResource(R.string.footer_credit),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
          fontWeight = FontWeight.Medium,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().testTag("footer_credit_text"),
        )
      }
    }
  }

  if (showTermsDialog) {
    ExamTermsDialog(
      accepted = isTermsAccepted,
      isScreenPinned = isScreenPinned,
      hasAttemptedPin = hasAttemptedPin,
      onAcceptedChange = { isTermsAccepted = it },
      onRequestPin = {
        hasAttemptedPin = true
        runCatching { activity?.startLockTask() }
        isScreenPinned = checkScreenPinned()
      },
      onOpenSecuritySettings = {
        runCatching {
          context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        }
      },
      onDismiss = {
        runCatching { activity?.stopLockTask() }
        showTermsDialog = false
        isTermsAccepted = false
        hasAttemptedPin = false
        isScreenPinned = checkScreenPinned()
      },
      onContinue = {
        val currentlyPinned = checkScreenPinned()
        isScreenPinned = currentlyPinned
        if (isTermsAccepted && currentlyPinned) {
          showTermsDialog = false
          onStartExam()
        } else if (!currentlyPinned) {
          hasAttemptedPin = true
          runCatching { activity?.startLockTask() }
        }
      },
    )
  }
}

@Composable
private fun ExamTermsDialog(
  accepted: Boolean,
  isScreenPinned: Boolean,
  hasAttemptedPin: Boolean,
  onAcceptedChange: (Boolean) -> Unit,
  onRequestPin: () -> Unit,
  onOpenSecuritySettings: () -> Unit,
  onDismiss: () -> Unit,
  onContinue: () -> Unit,
) {
  val rules =
    listOf(
      stringResource(R.string.terms_rule_pin_app),
      stringResource(R.string.terms_rule_lock),
      stringResource(R.string.terms_rule_honesty),
      stringResource(R.string.terms_rule_device),
      stringResource(R.string.terms_rule_pin),
    )

  var dialogVisible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { dialogVisible = true }

  val agreeCardBg by
    animateColorAsState(
      targetValue =
        if (accepted) {
          EmeraldContainer
        } else {
          MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
      animationSpec = tween(220),
      label = "agree_bg",
    )
  val agreeCardBorder by
    animateColorAsState(
      targetValue =
        if (accepted) {
          EmeraldSuccess
        } else {
          MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        },
      animationSpec = tween(220),
      label = "agree_border",
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    AnimatedVisibility(
      visible = dialogVisible,
      enter =
        fadeIn(tween(240)) +
          scaleIn(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
            initialScale = 0.92f,
          ),
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 460.dp)
            .testTag("terms_dialog"),
      ) {
        Column(
          modifier =
            Modifier.padding(22.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(46.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  painter = painterResource(id = R.drawable.ic_security),
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.terms_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.terms_dialog_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          // Terms list container
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
              rules.forEach { rule ->
                Row(
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                  )
                  Text(
                    text = rule,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }

          // Screen Pinning status & trigger card (must be active before Lanjut is enabled)
          val pinCardBg by
            animateColorAsState(
              targetValue =
                when {
                  isScreenPinned -> EmeraldContainer
                  hasAttemptedPin -> CrimsonContainer.copy(alpha = 0.72f)
                  else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                },
              animationSpec = tween(220),
              label = "pin_card_bg",
            )
          val pinCardBorder by
            animateColorAsState(
              targetValue =
                when {
                  isScreenPinned -> EmeraldSuccess
                  hasAttemptedPin -> CrimsonAccent.copy(alpha = 0.75f)
                  else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                },
              animationSpec = tween(220),
              label = "pin_card_border",
            )

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = pinCardBg,
            border = BorderStroke(if (isScreenPinned) 1.5.dp else 1.dp, pinCardBorder),
            modifier = Modifier.fillMaxWidth().testTag("terms_pin_status_card"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector =
                    when {
                      isScreenPinned -> Icons.Default.CheckCircle
                      hasAttemptedPin -> Icons.Default.Warning
                      else -> Icons.Default.Lock
                    },
                  contentDescription = null,
                  tint =
                    when {
                      isScreenPinned -> EmeraldSuccess
                      hasAttemptedPin -> CrimsonAccent
                      else -> MaterialTheme.colorScheme.primary
                    },
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text =
                    stringResource(
                      if (isScreenPinned) R.string.terms_pin_status_active else R.string.terms_pin_status_pending,
                    ),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color =
                    when {
                      isScreenPinned -> OnEmeraldContainer
                      hasAttemptedPin -> OnCrimsonContainer
                      else -> MaterialTheme.colorScheme.onSurface
                    },
                )
              }

              if (!isScreenPinned) {
                if (hasAttemptedPin) {
                  Text(
                    text = stringResource(R.string.terms_pin_retry_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnCrimsonContainer,
                  )
                }

                Button(
                  onClick = onRequestPin,
                  shape = RoundedCornerShape(14.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = if (hasAttemptedPin) CrimsonAccent else MaterialTheme.colorScheme.primary,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("terms_pin_action_button"),
                ) {
                  Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = stringResource(R.string.terms_pin_action_btn),
                    fontWeight = FontWeight.Bold,
                  )
                }

                if (hasAttemptedPin) {
                  OutlinedButton(
                    onClick = onOpenSecuritySettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier =
                      Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("terms_open_settings_button"),
                  ) {
                    Text(
                      text = stringResource(R.string.terms_pin_open_settings),
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
            }
          }

          // Interactive OK / Agree toggle card (minimum 48dp touch target)
          Surface(
            onClick = { onAcceptedChange(!accepted) },
            shape = RoundedCornerShape(18.dp),
            color = agreeCardBg,
            border =
              BorderStroke(
                width = if (accepted) 1.5.dp else 1.dp,
                color = agreeCardBorder,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .semantics { role = Role.Checkbox }
                .testTag("terms_agree_row"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Checkbox(
                checked = accepted,
                onCheckedChange = null,
                colors =
                  CheckboxDefaults.colors(
                    checkedColor = EmeraldSuccess,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                modifier = Modifier.testTag("terms_agree_checkbox"),
              )
              Text(
                text = stringResource(R.string.terms_agree_label),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color =
                  if (accepted) {
                    OnEmeraldContainer
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            OutlinedButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("terms_cancel_button"),
            ) {
              Text(text = stringResource(R.string.btn_cancel))
            }

            Button(
              onClick = onContinue,
              enabled = accepted && isScreenPinned,
              shape = RoundedCornerShape(16.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("terms_continue_button"),
            ) {
              Text(
                text = stringResource(R.string.btn_continue),
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
