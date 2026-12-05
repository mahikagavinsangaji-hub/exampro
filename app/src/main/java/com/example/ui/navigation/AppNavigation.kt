package com.example.ui.navigation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.ExamScreen
import com.example.ui.screens.HomeScreen

object AppRoutes {
  const val HOME = "home"
  const val EXAM = "exam"
}

private val ExpressiveEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun TestRoomNavGraph() {
  val navController = rememberNavController()

  NavHost(
    navController = navController,
    startDestination = AppRoutes.HOME,
    enterTransition = {
      fadeIn(animationSpec = tween(durationMillis = 320, easing = ExpressiveEaseOut)) +
        slideInHorizontally(
          animationSpec = tween(durationMillis = 360, easing = ExpressiveEaseOut),
          initialOffsetX = { fullWidth -> fullWidth / 7 },
        ) +
        scaleIn(
          animationSpec = tween(durationMillis = 360, easing = ExpressiveEaseOut),
          initialScale = 0.96f,
        )
    },
    exitTransition = {
      fadeOut(animationSpec = tween(durationMillis = 240, easing = ExpressiveEaseOut)) +
        slideOutHorizontally(
          animationSpec = tween(durationMillis = 320, easing = ExpressiveEaseOut),
          targetOffsetX = { fullWidth -> -fullWidth / 10 },
        ) +
        scaleOut(
          animationSpec = tween(durationMillis = 320, easing = ExpressiveEaseOut),
          targetScale = 0.97f,
        )
    },
    popEnterTransition = {
      fadeIn(animationSpec = tween(durationMillis = 320, easing = ExpressiveEaseOut)) +
        slideInHorizontally(
          animationSpec = tween(durationMillis = 360, easing = ExpressiveEaseOut),
          initialOffsetX = { fullWidth -> -fullWidth / 7 },
        ) +
        scaleIn(
          animationSpec = tween(durationMillis = 360, easing = ExpressiveEaseOut),
          initialScale = 0.97f,
        )
    },
    popExitTransition = {
      fadeOut(animationSpec = tween(durationMillis = 240, easing = ExpressiveEaseOut)) +
        slideOutHorizontally(
          animationSpec = tween(durationMillis = 320, easing = ExpressiveEaseOut),
          targetOffsetX = { fullWidth -> fullWidth / 6 },
        ) +
        scaleOut(
          animationSpec = tween(durationMillis = 320, easing = ExpressiveEaseOut),
          targetScale = 0.95f,
        )
    },
  ) {
    composable(AppRoutes.HOME) {
      HomeScreen(
        onStartExam = {
          navController.navigate(AppRoutes.EXAM) {
            launchSingleTop = true
          }
        },
      )
    }

    composable(AppRoutes.EXAM) {
      ExamScreen(
        onExitExam = {
          navController.popBackStack(AppRoutes.HOME, inclusive = false)
        },
      )
    }
  }
}
