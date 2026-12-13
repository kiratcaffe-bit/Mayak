package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
  primary = LuminousRoseDark,
  onPrimary = OnLuminousRoseDark,
  primaryContainer = WineVelvetContainerDark,
  onPrimaryContainer = OnWineVelvetContainerDark,
  secondary = SoftGoldDark,
  onSecondary = OnSoftGoldDark,
  secondaryContainer = DeepAmberContainerDark,
  onSecondaryContainer = OnDeepAmberContainerDark,
  tertiary = WarmCoralDark,
  onTertiary = OnWarmCoralDark,
  tertiaryContainer = DeepCoralContainerDark,
  onTertiaryContainer = OnDeepCoralContainerDark,
  background = VelvetNightBackgroundDark,
  onBackground = WarmCreamDark,
  surface = WineCardSurfaceDark,
  onSurface = WarmCreamDark,
  surfaceVariant = ElevatedWineVariantDark,
  onSurfaceVariant = MutedRoseTextDark,
  outline = OutlineWineDark,
)

private val LightColorScheme = lightColorScheme(
  primary = VelvetRoseLight,
  onPrimary = OnVelvetRoseLight,
  primaryContainer = RoseBlushContainerLight,
  onPrimaryContainer = OnRoseBlushContainerLight,
  secondary = ChampagneGoldLight,
  onSecondary = OnChampagneGoldLight,
  secondaryContainer = WarmAmberContainerLight,
  onSecondaryContainer = OnWarmAmberContainerLight,
  tertiary = DustyCoralLight,
  onTertiary = OnDustyCoralLight,
  tertiaryContainer = DustyCoralContainerLight,
  onTertiaryContainer = OnDustyCoralContainerLight,
  background = IvoryBackgroundLight,
  onBackground = EspressoInkLight,
  surface = RoseQuartzSurfaceLight,
  onSurface = EspressoInkLight,
  surfaceVariant = SoftPetalVariantLight,
  onSurfaceVariant = WarmPlumMutedLight,
  outline = OutlineRoseLight,
)

val KiratShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun KiratTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = KiratTypography,
    shapes = KiratShapes,
    content = content,
  )
}
