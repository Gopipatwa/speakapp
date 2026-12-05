package com.speakpractice.core.design.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Button sizes from Material 3 Expressive. Medium is the default for main actions. */
enum class ButtonSize { SMALL, MEDIUM, LARGE }

@Composable
private fun ButtonSize.height(): Dp = when (this) {
    ButtonSize.SMALL -> ButtonDefaults.MinHeight
    ButtonSize.MEDIUM -> ButtonDefaults.MediumContainerHeight
    ButtonSize.LARGE -> ButtonDefaults.LargeContainerHeight
}

/**
 * A primary button that gives haptic feedback on every press. Its shape morphs from round to
 * squarer while pressed (Material 3 Expressive), and it comes in the expressive sizes.
 */
@Composable
fun HapticButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.MEDIUM,
    tonal: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val h = size.height()
    val click = {
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        onClick()
    }
    if (tonal) {
        FilledTonalButton(
            onClick = click,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.heightIn(min = h),
            enabled = enabled,
            contentPadding = ButtonDefaults.contentPaddingFor(h),
        ) { Text(text, style = ButtonDefaults.textStyleFor(h)) }
    } else {
        Button(
            onClick = click,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.heightIn(min = h),
            enabled = enabled,
            contentPadding = ButtonDefaults.contentPaddingFor(h),
        ) { Text(text, style = ButtonDefaults.textStyleFor(h)) }
    }
}

/** A quiet text-style action with the same expressive height as [HapticButton]. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: ButtonSize = ButtonSize.MEDIUM) {
    val h = size.height()
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.heightIn(min = h),
        contentPadding = ButtonDefaults.contentPaddingFor(h),
    ) { Text(text, style = ButtonDefaults.textStyleFor(h)) }
}

/** A round tonal icon button with a label underneath, used for practice controls. */
@Composable
fun LabeledIconButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            },
            enabled = enabled,
            modifier = Modifier.size(56.dp),
        ) { Icon(painterResource(icon), contentDescription = label) }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * A big tappable card whose corners morph when pressed (shape morphing on press),
 * used for the two main choices on the home screen.
 */
@Composable
fun MorphingChoiceCard(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 12.dp else 36.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "corner",
    )
    val haptics = LocalHapticFeedback.current
    Card(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(corner),
        colors = CardDefaults.cardColors(containerColor = container),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
