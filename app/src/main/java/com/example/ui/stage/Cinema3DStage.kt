package com.example.ui.stage

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.CameraMotion
import com.example.model.CharacterEmotion
import com.example.model.DialogueScene
import com.example.model.VideoCharacter
import com.example.ui.theme.ObsidianNight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun Cinema3DStage(
    scene: DialogueScene,
    characters: List<VideoCharacter>,
    isPlaying: Boolean,
    isSpeaking: Boolean,
    wordPulseTick: Int,
    modifier: Modifier = Modifier,
    showSubtitles: Boolean = true
) {
    val density = LocalDensity.current.density
    var userTiltX by remember { mutableFloatStateOf(0f) }
    var userTiltY by remember { mutableFloatStateOf(0f) }

    val smoothUserX by animateFloatAsState(
        targetValue = userTiltX,
        animationSpec = spring(stiffness = 120f),
        label = "userTiltX"
    )
    val smoothUserY by animateFloatAsState(
        targetValue = userTiltY,
        animationSpec = spring(stiffness = 120f),
        label = "userTiltY"
    )

    val infinite = rememberInfiniteTransition(label = "stageAnim")
    val timePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "timePhase"
    )
    val mouthPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 220, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouthPhase"
    )
    val blinkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blinkPhase"
    )
    val cameraCycle by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cameraCycle"
    )

    val emotionAccent by animateColorAsState(
        targetValue = scene.emotion.accentColor,
        animationSpec = tween(420),
        label = "emotionAccent"
    )

    val activeCamYaw = when (scene.cameraMotion) {
        CameraMotion.ORBIT_LEFT -> -6.5f + cameraCycle * 3.5f
        CameraMotion.ORBIT_RIGHT -> 6.5f - cameraCycle * 3.5f
        CameraMotion.WIDE_PAN -> cameraCycle * 7.5f
        CameraMotion.SLOW_ZOOM_IN, CameraMotion.DRAMATIC_PUSH, CameraMotion.CRANE_RISE -> cameraCycle * 2.5f
    }
    val activeCamPitch = when (scene.cameraMotion) {
        CameraMotion.CRANE_RISE -> -4f + cameraCycle * 3.5f
        CameraMotion.DRAMATIC_PUSH -> 2.5f
        else -> 0f
    }
    val activeCamScale = when (scene.cameraMotion) {
        CameraMotion.SLOW_ZOOM_IN -> 1.07f + (cameraCycle + 1f) * 0.04f
        CameraMotion.DRAMATIC_PUSH -> 1.13f + (cameraCycle + 1f) * 0.06f
        CameraMotion.WIDE_PAN -> 1.12f
        else -> 1.08f
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(scene.stage.backdropRes)
    } else {
        null
    }

    // Cast up to 3 characters on stage, always including the active speaker.
    val visibleCast = remember(characters, scene.speakerId) {
        val speaker = characters.firstOrNull { it.id == scene.speakerId }
        val others = characters.filter { it.id != scene.speakerId }
        buildList {
            if (speaker != null) add(speaker)
            addAll(others.take(2))
        }.ifEmpty {
            listOf(
                VideoCharacter(
                    id = "fallback",
                    name = scene.speakerName,
                    role = "Lead",
                    voiceProfile = com.example.model.VoiceProfile.NARRATOR_WARM,
                    primaryColorHex = 0xFFFFAE33,
                    secondaryColorHex = 0xFF2DE2E6,
                    skinToneHex = 0xFFE8B994
                )
            )
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(ObsidianNight)
            .border(1.dp, emotionAccent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        userTiltX = 0f
                        userTiltY = 0f
                    },
                    onDragCancel = {
                        userTiltX = 0f
                        userTiltY = 0f
                    },
                    onDrag = { _, dragAmount ->
                        userTiltY = (userTiltY + dragAmount.x * 0.08f).coerceIn(-14f, 14f)
                        userTiltX = (userTiltX - dragAmount.y * 0.06f).coerceIn(-10f, 10f)
                    }
                )
            }
    ) {
        // Layer 1: 3D-perspective background stage
        AsyncImage(
            model = scene.stage.backdropRes,
            contentDescription = scene.stage.displayName,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    cameraDistance = 16f * density
                    rotationY = (if (isPlaying) activeCamYaw * 0.55f else 0f) + smoothUserY * 0.5f
                    rotationX = (if (isPlaying) activeCamPitch * 0.55f else 0f) + smoothUserX * 0.5f
                    scaleX = if (isPlaying) activeCamScale else 1.06f
                    scaleY = if (isPlaying) activeCamScale else 1.06f
                    translationX = if (isPlaying) cameraCycle * -18f else 0f
                }
        )

        // Layer 2: Cinematic mood vignette & volumetric lighting wash
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianNight.copy(alpha = 0.32f),
                        0.45f to emotionAccent.copy(alpha = 0.10f),
                        1.0f to ObsidianNight.copy(alpha = 0.88f)
                    )
                )
        )

        // Layer 3: Foreground 3D stage with volumetric cone, particles & animated talking characters
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    cameraDistance = 14f * density
                    rotationY = (if (isPlaying) activeCamYaw else 0f) + smoothUserY
                    rotationX = (if (isPlaying) activeCamPitch else 0f) + smoothUserX
                }
        ) {
            drawVolumetricSpotlight(emotionAccent, timePhase, isSpeaking)
            drawAtmosphericParticles(scene.emotion, emotionAccent, timePhase)

            val floorY = size.height * (if (showSubtitles) 0.72f else 0.86f)
            val orderedCast = when (visibleCast.size) {
                1 -> listOf(Triple(visibleCast[0], size.width * 0.50f, true))
                2 -> {
                    val speaker = visibleCast[0]
                    val listener = visibleCast[1]
                    listOf(
                        Triple(listener, size.width * 0.74f, false),
                        Triple(speaker, size.width * 0.34f, true)
                    )
                }
                else -> {
                    val speaker = visibleCast[0]
                    listOf(
                        Triple(visibleCast[1], size.width * 0.22f, false),
                        Triple(visibleCast[2], size.width * 0.78f, false),
                        Triple(speaker, size.width * 0.50f, true)
                    )
                }
            }

            for ((character, targetX, isActiveSpeaker) in orderedCast) {
                val baseScale = when {
                    isActiveSpeaker && visibleCast.size == 1 -> (size.minDimension / 420f).coerceIn(0.85f, 1.35f)
                    isActiveSpeaker -> (size.minDimension / 450f).coerceIn(0.76f, 1.2f)
                    else -> (size.minDimension / 560f).coerceIn(0.58f, 0.92f)
                }
                val speakingPulse = if (isActiveSpeaker && isSpeaking) {
                    (0.28f + mouthPhase * 0.62f + ((wordPulseTick % 3) * 0.08f)).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val emotionBounce = when {
                    !isActiveSpeaker -> sin(timePhase + targetX * 0.01f) * 3f
                    scene.emotion == CharacterEmotion.EXCITED && isPlaying -> abs(sin(timePhase * 3.5f)) * -14f
                    scene.emotion == CharacterEmotion.HAPPY && isPlaying -> sin(timePhase * 2.4f) * -8f
                    scene.emotion == CharacterEmotion.ANGRY && isSpeaking -> sin(timePhase * 12f) * 2.5f
                    scene.emotion == CharacterEmotion.SCARED && isPlaying -> sin(timePhase * 10f) * 2f
                    else -> sin(timePhase * 1.4f) * -5f
                }

                drawStylized3DCharacter(
                    centerX = targetX,
                    feetY = floorY + emotionBounce,
                    scale = baseScale,
                    character = character,
                    emotion = if (isActiveSpeaker) scene.emotion else CharacterEmotion.CALM,
                    isActiveSpeaker = isActiveSpeaker,
                    mouthOpenness = speakingPulse,
                    isBlinking = blinkPhase > 0.93f,
                    timePhase = timePhase,
                    rimColor = emotionAccent
                )
            }
        }

        // Layer 4: Top HUD badges (Camera Motion, Emotion, 3D drag hint)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ObsidianNight.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) Color(0xFFFF595E) else emotionAccent)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "SC ${scene.index + 1} • ${scene.cameraMotion.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(emotionAccent.copy(alpha = 0.92f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = scene.emotion.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ObsidianNight
                )
            }
        }

        // Layer 5: High-contrast cinema subtitles + live voice waveform
        if (showSubtitles) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianNight.copy(alpha = 0.84f))
                    .border(1.dp, emotionAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(emotionAccent)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = scene.speakerName.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = emotionAccent
                        )
                    }
                    // Animated voice equalizer bars
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (b in 0 until 4) {
                            val h = if (isSpeaking) {
                                5.dp + (abs(sin(timePhase * 5f + b * 1.4f + mouthPhase * 2f)) * 11f).dp
                            } else {
                                4.dp
                            }
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(h)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isSpeaking) emotionAccent else Color.White.copy(alpha = 0.28f))
                            )
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = scene.dialogue,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun DrawScope.drawVolumetricSpotlight(accent: Color, phase: Float, isSpeaking: Boolean) {
    val sway = sin(phase * 0.7f) * size.width * 0.06f
    val alpha = if (isSpeaking) 0.20f else 0.11f
    val cone = Path().apply {
        moveTo(size.width * 0.36f, -10f)
        lineTo(size.width * 0.64f, -10f)
        lineTo(size.width * 0.88f + sway, size.height)
        lineTo(size.width * 0.12f + sway, size.height)
        close()
    }
    drawPath(
        path = cone,
        brush = Brush.verticalGradient(
            0f to accent.copy(alpha = alpha),
            0.7f to accent.copy(alpha = alpha * 0.35f),
            1f to Color.Transparent
        )
    )
}

private fun DrawScope.drawAtmosphericParticles(
    emotion: CharacterEmotion,
    accent: Color,
    timePhase: Float
) {
    val norm = timePhase / (2f * PI.toFloat())
    when (emotion.particleKind) {
        "RAIN" -> {
            for (i in 0 until 22) {
                val x = ((i * 63f + norm * 90f) % size.width)
                val y = ((i * 47f + norm * size.height * 2.2f) % size.height)
                drawLine(
                    color = accent.copy(alpha = 0.42f),
                    start = Offset(x, y),
                    end = Offset(x - 6f, y + 26f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }
        "EMBERS" -> {
            for (i in 0 until 18) {
                val x = ((i * 77f + sin(timePhase + i) * 24f + size.width) % size.width)
                val y = (size.height - ((i * 53f + norm * size.height * 1.4f) % size.height))
                drawCircle(
                    color = accent.copy(alpha = 0.65f),
                    radius = 2.5f + (i % 4) * 1.2f,
                    center = Offset(x, y)
                )
            }
        }
        "HEARTS" -> {
            for (i in 0 until 10) {
                val x = ((i * 113f + sin(timePhase + i) * 18f + size.width) % size.width)
                val y = (size.height - ((i * 73f + norm * size.height) % size.height))
                val r = 5f + (i % 3) * 2f
                drawCircle(color = accent.copy(alpha = 0.42f), radius = r, center = Offset(x - r * 0.5f, y))
                drawCircle(color = accent.copy(alpha = 0.42f), radius = r, center = Offset(x + r * 0.5f, y))
            }
        }
        "MIST" -> {
            for (i in 0 until 7) {
                val x = ((i * 140f + norm * 160f) % (size.width + 120f)) - 60f
                val y = size.height * (0.28f + (i % 4) * 0.16f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(x, y),
                        radius = 75f
                    ),
                    radius = 75f,
                    center = Offset(x, y)
                )
            }
        }
        else -> {
            for (i in 0 until 16) {
                val x = ((i * 89f + sin(timePhase + i * 0.7f) * 28f + size.width) % size.width)
                val y = ((i * 61f + cosLike(timePhase + i) * 22f + size.height) % (size.height * 0.85f))
                val pulse = 0.35f + 0.45f * abs(sin(timePhase * 1.5f + i))
                drawCircle(
                    color = accent.copy(alpha = pulse),
                    radius = 2f + (i % 3) * 1.6f,
                    center = Offset(x, y)
                )
            }
        }
    }
}

private fun cosLike(v: Float): Float = sin(v + (PI / 2.0).toFloat())

private fun DrawScope.drawStylized3DCharacter(
    centerX: Float,
    feetY: Float,
    scale: Float,
    character: VideoCharacter,
    emotion: CharacterEmotion,
    isActiveSpeaker: Boolean,
    mouthOpenness: Float,
    isBlinking: Boolean,
    timePhase: Float,
    rimColor: Color
) {
    val primary = Color(character.primaryColorHex)
    val secondary = Color(character.secondaryColorHex)
    val skin = Color(character.skinToneHex)
    val dimAlpha = if (isActiveSpeaker) 1f else 0.72f

    // Ground contact shadow
    drawOval(
        color = Color.Black.copy(alpha = if (isActiveSpeaker) 0.45f else 0.28f),
        topLeft = Offset(centerX - 66f * scale, feetY - 12f * scale),
        size = Size(132f * scale, 26f * scale)
    )

    // Spotlight floor ring for speaking character
    if (isActiveSpeaker) {
        drawOval(
            color = rimColor.copy(alpha = 0.38f),
            topLeft = Offset(centerX - 80f * scale, feetY - 16f * scale),
            size = Size(160f * scale, 32f * scale),
            style = Stroke(width = 3f * scale)
        )
    }

    // Gesture arm animation
    val armAngle = if (isActiveSpeaker) {
        when (emotion) {
            CharacterEmotion.EXCITED -> -34f + sin(timePhase * 5f) * 14f
            CharacterEmotion.ANGRY -> -18f + sin(timePhase * 8f) * 8f
            CharacterEmotion.SCARED -> -28f + sin(timePhase * 6f) * 6f
            else -> sin(timePhase * 2.2f) * 10f
        }
    } else {
        4f
    }

    // Left arm (3D capsule)
    rotate(degrees = -armAngle, pivot = Offset(centerX - 54f * scale, feetY - 94f * scale)) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(primary.copy(alpha = dimAlpha), darkenColor(primary, 0.52f).copy(alpha = dimAlpha))
            ),
            topLeft = Offset(centerX - 72f * scale, feetY - 98f * scale),
            size = Size(24f * scale, 68f * scale),
            cornerRadius = CornerRadius(14f * scale, 14f * scale)
        )
        drawCircle(
            color = skin.copy(alpha = dimAlpha),
            radius = 12f * scale,
            center = Offset(centerX - 60f * scale, feetY - 28f * scale)
        )
    }

    // Right arm
    rotate(degrees = armAngle, pivot = Offset(centerX + 54f * scale, feetY - 94f * scale)) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(primary.copy(alpha = dimAlpha), darkenColor(primary, 0.52f).copy(alpha = dimAlpha))
            ),
            topLeft = Offset(centerX + 48f * scale, feetY - 98f * scale),
            size = Size(24f * scale, 68f * scale),
            cornerRadius = CornerRadius(14f * scale, 14f * scale)
        )
        drawCircle(
            color = skin.copy(alpha = dimAlpha),
            radius = 12f * scale,
            center = Offset(centerX + 60f * scale, feetY - 28f * scale)
        )
    }

    // Torso (3D radial-shaded jacket)
    val torsoTop = feetY - 118f * scale
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                lightenColor(primary, 1.25f).copy(alpha = dimAlpha),
                primary.copy(alpha = dimAlpha),
                darkenColor(primary, 0.45f).copy(alpha = dimAlpha)
            ),
            center = Offset(centerX - 18f * scale, torsoTop + 26f * scale),
            radius = 115f * scale
        ),
        topLeft = Offset(centerX - 58f * scale, torsoTop),
        size = Size(116f * scale, 118f * scale),
        cornerRadius = CornerRadius(42f * scale, 42f * scale)
    )

    // Collar / scarf accent
    drawRoundRect(
        color = secondary.copy(alpha = dimAlpha),
        topLeft = Offset(centerX - 30f * scale, torsoTop - 4f * scale),
        size = Size(60f * scale, 18f * scale),
        cornerRadius = CornerRadius(10f * scale, 10f * scale)
    )

    // Neck
    drawRoundRect(
        color = darkenColor(skin, 0.85f).copy(alpha = dimAlpha),
        topLeft = Offset(centerX - 15f * scale, feetY - 134f * scale),
        size = Size(30f * scale, 22f * scale),
        cornerRadius = CornerRadius(8f * scale, 8f * scale)
    )

    // Head center with subtle nod when speaking
    val headNod = if (isActiveSpeaker) sin(timePhase * 4.5f) * 3.5f * scale else 0f
    val headCenter = Offset(centerX, feetY - 184f * scale + headNod)
    val headRadius = 56f * scale

    // Optional back ponytail
    if (character.hairStyle.equals("PONYTAIL", ignoreCase = true)) {
        drawOval(
            color = Color(0xFF1F2430).copy(alpha = dimAlpha),
            topLeft = Offset(headCenter.x + 28f * scale, headCenter.y - 24f * scale),
            size = Size(36f * scale, 68f * scale)
        )
    }

    // Ears
    drawCircle(color = darkenColor(skin, 0.88f).copy(alpha = dimAlpha), radius = 12f * scale, center = Offset(headCenter.x - headRadius + 2f * scale, headCenter.y + 4f * scale))
    drawCircle(color = darkenColor(skin, 0.88f).copy(alpha = dimAlpha), radius = 12f * scale, center = Offset(headCenter.x + headRadius - 2f * scale, headCenter.y + 4f * scale))

    // 3D Shaded Head
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lightenColor(skin, 1.15f).copy(alpha = dimAlpha),
                skin.copy(alpha = dimAlpha),
                darkenColor(skin, 0.62f).copy(alpha = dimAlpha)
            ),
            center = Offset(headCenter.x - 18f * scale, headCenter.y - 22f * scale),
            radius = headRadius * 1.65f
        ),
        radius = headRadius,
        center = headCenter
    )

    // Hair / Cap
    val hairColor = Color(0xFF1D2230).copy(alpha = dimAlpha)
    drawArc(
        color = hairColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(headCenter.x - headRadius * 1.03f, headCenter.y - headRadius * 1.07f),
        size = Size(headRadius * 2.06f, headRadius * 1.45f)
    )
    if (character.hairStyle.equals("SPIKY", ignoreCase = true)) {
        val spike = Path().apply {
            moveTo(headCenter.x - 24f * scale, headCenter.y - headRadius * 0.85f)
            lineTo(headCenter.x - 8f * scale, headCenter.y - headRadius * 1.28f)
            lineTo(headCenter.x + 12f * scale, headCenter.y - headRadius * 0.90f)
            lineTo(headCenter.x + 28f * scale, headCenter.y - headRadius * 1.22f)
            lineTo(headCenter.x + 40f * scale, headCenter.y - headRadius * 0.72f)
            close()
        }
        drawPath(spike, hairColor)
    } else if (character.hairStyle.equals("CAP", ignoreCase = true)) {
        drawArc(
            color = secondary.copy(alpha = dimAlpha),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(headCenter.x - headRadius * 1.05f, headCenter.y - headRadius * 1.12f),
            size = Size(headRadius * 2.1f, headRadius * 1.35f)
        )
        drawRoundRect(
            color = darkenColor(secondary, 0.75f).copy(alpha = dimAlpha),
            topLeft = Offset(headCenter.x - headRadius * 0.95f, headCenter.y - headRadius * 0.56f),
            size = Size(headRadius * 1.9f, 10f * scale),
            cornerRadius = CornerRadius(6f * scale, 6f * scale)
        )
    }

    // Cheek blush for warm emotions
    if (emotion == CharacterEmotion.HAPPY || emotion == CharacterEmotion.LOVING || emotion == CharacterEmotion.EXCITED) {
        drawOval(
            color = Color(0xFFFF7AA2).copy(alpha = 0.28f * dimAlpha),
            topLeft = Offset(headCenter.x - 39f * scale, headCenter.y + 8f * scale),
            size = Size(18f * scale, 10f * scale)
        )
        drawOval(
            color = Color(0xFFFF7AA2).copy(alpha = 0.28f * dimAlpha),
            topLeft = Offset(headCenter.x + 21f * scale, headCenter.y + 8f * scale),
            size = Size(18f * scale, 10f * scale)
        )
    }

    // Eyes
    val eyeY = headCenter.y - 2f * scale
    val leftEyeX = headCenter.x - 20f * scale
    val rightEyeX = headCenter.x + 20f * scale
    val eyeHeight = when {
        isBlinking -> 3f * scale
        emotion == CharacterEmotion.SCARED || emotion == CharacterEmotion.EXCITED -> 18f * scale
        emotion == CharacterEmotion.SARCASTIC -> 10f * scale
        else -> 14f * scale
    }
    val eyeColor = Color(0xFF0E131D).copy(alpha = dimAlpha)
    drawOval(
        color = Color.White.copy(alpha = 0.94f * dimAlpha),
        topLeft = Offset(leftEyeX - 11f * scale, eyeY - eyeHeight * 0.65f),
        size = Size(22f * scale, eyeHeight * 1.3f)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.94f * dimAlpha),
        topLeft = Offset(rightEyeX - 11f * scale, eyeY - eyeHeight * 0.65f),
        size = Size(22f * scale, eyeHeight * 1.3f)
    )
    if (!isBlinking) {
        drawCircle(color = eyeColor, radius = 6.5f * scale, center = Offset(leftEyeX, eyeY))
        drawCircle(color = eyeColor, radius = 6.5f * scale, center = Offset(rightEyeX, eyeY))
        drawCircle(color = Color.White.copy(alpha = dimAlpha), radius = 2.4f * scale, center = Offset(leftEyeX - 2f * scale, eyeY - 2f * scale))
        drawCircle(color = Color.White.copy(alpha = dimAlpha), radius = 2.4f * scale, center = Offset(rightEyeX - 2f * scale, eyeY - 2f * scale))
    }

    // Optional glasses
    if (character.hairStyle.equals("GLASSES", ignoreCase = true)) {
        drawCircle(color = rimColor.copy(alpha = dimAlpha), radius = 14f * scale, center = Offset(leftEyeX, eyeY), style = Stroke(2.6f * scale))
        drawCircle(color = rimColor.copy(alpha = dimAlpha), radius = 14f * scale, center = Offset(rightEyeX, eyeY), style = Stroke(2.6f * scale))
        drawLine(color = rimColor.copy(alpha = dimAlpha), start = Offset(leftEyeX + 14f * scale, eyeY), end = Offset(rightEyeX - 14f * scale, eyeY), strokeWidth = 2.4f * scale)
    }

    // Expressive eyebrows
    val (leftInnerDy, rightInnerDy, browLift) = when (emotion) {
        CharacterEmotion.ANGRY -> Triple(7f, 7f, 2f)
        CharacterEmotion.SAD -> Triple(-6f, -6f, -2f)
        CharacterEmotion.SCARED -> Triple(-4f, -4f, -10f)
        CharacterEmotion.EXCITED -> Triple(-2f, -2f, -8f)
        CharacterEmotion.SARCASTIC -> Triple(-5f, 3f, -2f)
        CharacterEmotion.MYSTERIOUS -> Triple(4f, -2f, -2f)
        else -> Triple(0f, 0f, -2f)
    }
    drawLine(
        color = Color(0xFF1A1F2B).copy(alpha = dimAlpha),
        start = Offset(leftEyeX - 12f * scale, eyeY - (18f - browLift) * scale),
        end = Offset(leftEyeX + 11f * scale, eyeY - (18f - browLift - leftInnerDy) * scale),
        strokeWidth = 4.2f * scale,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF1A1F2B).copy(alpha = dimAlpha),
        start = Offset(rightEyeX - 11f * scale, eyeY - (18f - browLift - rightInnerDy) * scale),
        end = Offset(rightEyeX + 12f * scale, eyeY - (18f - browLift) * scale),
        strokeWidth = 4.2f * scale,
        cap = StrokeCap.Round
    )

    // Real-time lip-sync mouth
    val mouthY = headCenter.y + 24f * scale
    val openH = (4f + mouthOpenness * 17f) * scale
    val mouthW = when (emotion) {
        CharacterEmotion.HAPPY, CharacterEmotion.EXCITED -> 28f * scale
        CharacterEmotion.SCARED -> 20f * scale
        else -> 24f * scale
    }

    if (mouthOpenness > 0.14f) {
        drawOval(
            color = Color(0xFF331118).copy(alpha = dimAlpha),
            topLeft = Offset(headCenter.x - mouthW / 2f, mouthY - openH / 2f),
            size = Size(mouthW, openH)
        )
        // Teeth flash inside mouth
        drawRoundRect(
            color = Color.White.copy(alpha = 0.85f * dimAlpha),
            topLeft = Offset(headCenter.x - mouthW * 0.30f, mouthY - openH * 0.36f),
            size = Size(mouthW * 0.60f, (openH * 0.28f).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(3f * scale, 3f * scale)
        )
    } else {
        val mouthPath = Path().apply {
            val curve = when (emotion) {
                CharacterEmotion.HAPPY, CharacterEmotion.LOVING, CharacterEmotion.EXCITED -> 12f * scale
                CharacterEmotion.SAD, CharacterEmotion.ANGRY -> -9f * scale
                CharacterEmotion.SCARED -> -4f * scale
                else -> 4f * scale
            }
            moveTo(headCenter.x - mouthW * 0.55f, mouthY)
            quadraticTo(headCenter.x, mouthY + curve, headCenter.x + mouthW * 0.55f, mouthY)
        }
        drawPath(
            path = mouthPath,
            color = Color(0xFF38161E).copy(alpha = dimAlpha),
            style = Stroke(width = 3.8f * scale, cap = StrokeCap.Round)
        )
    }

    // Active speaker glowing rim ring around head
    if (isActiveSpeaker) {
        drawCircle(
            color = rimColor.copy(alpha = 0.65f),
            radius = headRadius + 3f * scale,
            center = headCenter,
            style = Stroke(width = 2.5f * scale)
        )
    }
}

private fun lightenColor(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)

private fun darkenColor(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)
