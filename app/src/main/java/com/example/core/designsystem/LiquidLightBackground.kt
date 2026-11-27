package com.example.core.designsystem

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.example.core.model.AtmosphereConfig
import com.example.data.local.LocalMediaStorage
import com.example.data.music.AudioReactiveMonitor
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

private class MutableTouchRipple(
    var x: Float = 0.5f,
    var y: Float = 0.5f,
    var ageSeconds: Float = 10f,
    var active: Boolean = false
)

// Ambient gradient light for Normal, Music (centered VU-reactive flashes), and High-Contrast Focus (pure #000000 black vs vivid aurora waves + configurable flash boost).
private const val AMBIENT_LIGHT_AGSL = """
uniform float2 uResolution;
uniform float uTime;
uniform float uIntensity;
uniform float uTouchIntensity;
uniform float uAmoled;
uniform float uFocus;
uniform float uFocusBrightness;
uniform float uFocusFlashBoost;
uniform float uMusic;
uniform float uMusicSharpness;
uniform float uMusicReactivity;
uniform float uMusicPlaying;
uniform float uAudioLevel;
uniform float uAudioBass;
uniform float uAudioBeat;
uniform float2 uGyro;
uniform float4 uBaseColor;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;
uniform float4 uTouch0;
uniform float4 uTouch1;
uniform float4 uTouch2;
uniform float4 uTouch3;
uniform float4 uTouch4;

float3 touchPulse(float2 uv, float4 t, float aspect, float3 c1, float3 c3) {
    if (t.w < 0.5 || t.z > 1.8) return float3(0.0);
    float2 diff = (uv - t.xy) * float2(aspect, 1.0);
    float dist = length(diff);
    float flash = exp(-dist * 7.5) * exp(-t.z * 3.8);
    float ringRadius = t.z * 0.42;
    float ring = exp(-pow((dist - ringRadius) * 26.0, 2.0)) * exp(-t.z * 1.9);
    float ring2 = exp(-pow((dist - ringRadius * 0.65) * 32.0, 2.0)) * exp(-t.z * 2.4);
    return c3 * (flash * 0.85 + ring * 0.55) + c1 * (ring2 * 0.45);
}

float3 contrastBoost(float3 c, float boost) {
    float lum = dot(c, float3(0.299, 0.587, 0.114));
    float3 sat = mix(float3(lum), c, 1.42);
    return clamp(pow(max(sat, float3(0.0)), float3(0.86)) * boost, 0.0, 1.0);
}

float3 vividLuminous(float3 c) {
    float peak = max(c.r, max(c.g, c.b));
    float3 normalized = peak > 0.001 ? (c / peak) : float3(1.0);
    return clamp(mix(contrastBoost(c, 1.48), normalized, 0.65), 0.0, 1.0);
}

half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0));
    float aspect = res.x / res.y;
    float2 uv = fragCoord / res;

    // 1. Normal & High-Contrast Focus flowing gradient
    float focusWarp = uFocus * (0.06 + 0.04 * uAudioBass);
    float2 warpedUv = uv + float2(
        sin(uv.y * 4.2 + uTime * 1.1) * focusWarp,
        cos(uv.x * 3.8 - uTime * 0.9) * focusWarp
    );

    float2 p1 = float2(
        0.26 + 0.22 * sin(uTime * 0.25),
        0.25 + 0.18 * cos(uTime * 0.21)
    ) + uGyro * 0.08;
    float2 p2 = float2(
        0.74 + 0.20 * cos(uTime * 0.20),
        0.64 + 0.20 * sin(uTime * 0.24)
    ) - uGyro * 0.06;
    float2 p3 = float2(
        0.50 + 0.22 * sin(uTime * 0.28 + 1.4),
        0.48 + 0.24 * cos(uTime * 0.25)
    );

    float2 focusStretch = float2(
        aspect * (1.0 + uFocus * 0.24 * sin(uTime * 0.45)),
        1.0 + uFocus * 0.20 * cos(uTime * 0.38)
    );
    float d1 = length((warpedUv - p1) * focusStretch);
    float d2 = length((warpedUv - p2) * focusStretch);
    float d3 = length((warpedUv - p3) * focusStretch);

    float normalOrAmoledSpread = mix(2.4, 5.0, uAmoled);
    // Sharper Gaussian falloff in Focus mode keeps dark zones pure black
    float spread = mix(normalOrAmoledSpread, 5.6, uFocus);

    float g1 = exp(-d1 * d1 * spread);
    float g2 = exp(-d2 * d2 * (spread * 0.90));
    float g3 = exp(-d3 * d3 * (spread * 1.15));

    // Sharpen lobes in Focus mode for high black-to-light contrast (no uniform washout)
    float fg1 = mix(g1, pow(smoothstep(0.06, 0.95, g1), 1.45), uFocus);
    float fg2 = mix(g2, pow(smoothstep(0.06, 0.95, g2), 1.45), uFocus);
    float fg3 = mix(g3, pow(smoothstep(0.08, 0.96, g3), 1.55), uFocus);

    float3 vc1 = mix(uColor1.rgb, contrastBoost(uColor1.rgb, 1.45), max(uAmoled, uFocus));
    float3 vc2 = mix(uColor2.rgb, contrastBoost(uColor2.rgb, 1.40), max(uAmoled, uFocus));
    float3 vc3 = mix(uColor3.rgb, contrastBoost(uColor3.rgb, 1.55), max(uAmoled, uFocus));

    // Focus VU-synced glow scaled cleanly (-50% softer flashes and gradient)
    float vuEnergy = clamp(uAudioLevel * 0.65 + uAudioBass * 0.55 + uAudioBeat * 0.45, 0.0, 1.3);
    float focusFlashFactor = 1.0 + uMusicPlaying * (0.10 + vuEnergy * (0.18 + uFocusFlashBoost * 0.70));
    float normalIntensityGain = uIntensity * mix(1.0, 0.86, uAmoled);
    float focusIntensityGain = max(0.0, uFocusBrightness) * 1.35 * focusFlashFactor;
    float effectiveGain = mix(normalIntensityGain, focusIntensityGain, uFocus);

    float3 standardOrFocus = float3(0.0);
    standardOrFocus += vc2 * fg2 * 0.56;
    standardOrFocus += vc1 * fg1 * 0.66;
    standardOrFocus += vc3 * fg3 * (0.58 + max(uAmoled, uFocus) * 0.28);
    if (uFocus > 0.01) {
        // High-contrast sculpted ribbon rather than flat full-screen tint (-50% softer)
        float ridge = 0.5 + 0.5 * sin((warpedUv.x * 1.7 + warpedUv.y * 1.3) * 3.14159 + uTime * 0.72);
        float sharpRibbon = pow(smoothstep(0.32, 0.96, ridge), 2.4);
        float maskSum = clamp(fg1 + fg2 + fg3, 0.0, 1.0);
        float3 ribbonLight = mix(vc1, vividLuminous(vc3), sharpRibbon);
        standardOrFocus += ribbonLight * sharpRibbon * maskSum * (0.16 + vuEnergy * uFocusFlashBoost * 0.30) * uFocus;
    }
    standardOrFocus *= effectiveGain;
    // Deepen black pockets in Focus mode for true AMOLED contrast
    if (uFocus > 0.01) {
        standardOrFocus = max(standardOrFocus - float3(0.026 * uFocus), float3(0.0));
    }

    // 2. Music mode: smooth chaotic organic light radiating gently from center (no beat strobe flashes)
    float2 musicCenter = float2(0.5, 0.43) + uGyro * 0.035;
    float2 centeredDelta = (uv - musicCenter) * float2(aspect, 1.0);
    float dc = length(centeredDelta);
    float angle = atan(uv.y - musicCenter.y, (uv.x - musicCenter.x) * aspect);

    float mReact = uMusicReactivity * uMusicPlaying;
    float mBass = clamp(uAudioBass, 0.0, 1.0) * mReact;
    float mLevel = clamp(uAudioLevel, 0.0, 1.0) * mReact;
    float smoothMotion = mLevel * 0.28 + mBass * 0.22;

    // Multi-frequency incommensurable chaos fields radiating outward from center
    float chaosWarpA = sin(angle * 2.0 + uTime * 0.63 + dc * 4.5) * 0.5
        + cos(angle * 3.0 - uTime * 0.89 + sin(dc * 6.0 - uTime * 0.47)) * 0.5;
    float chaosWarpB = cos(angle * 4.0 - uTime * 0.51 + dc * 3.8) * 0.5
        + sin(angle * 1.0 + uTime * 1.07 - cos(dc * 5.2 + uTime * 0.37)) * 0.5;
    float radialDrift = dc * (1.0 + 0.14 * chaosWarpA - 0.10 * chaosWarpB);

    float softSpread = mix(1.05, 2.35, uMusicSharpness);
    float auraRadius = 0.42 + smoothMotion * 0.09 + 0.04 * sin(uTime * 0.73);
    float coreGlow = exp(-pow(radialDrift / max(auraRadius, 0.12), 1.45) * softSpread);
    float outerHalo = exp(-pow(dc / (auraRadius * 1.55), 1.25) * 1.35) * (0.42 + 0.18 * (0.5 + 0.5 * chaosWarpB));

    float blendA = smoothstep(-0.75, 0.75, chaosWarpA);
    float blendB = smoothstep(-0.75, 0.75, chaosWarpB);

    float3 mvc1 = vividLuminous(uColor1.rgb);
    float3 mvc2 = vividLuminous(uColor2.rgb);
    float3 mvc3 = vividLuminous(uColor3.rgb);
    float3 chaoticColor = mix(mix(mvc1, mvc2, blendA), mvc3, 0.35 + 0.55 * blendB);
    float3 warmCore = mix(chaoticColor, mix(mvc3, float3(1.0), 0.18), 0.35 * coreGlow);

    float centerFocusMask = smoothstep(0.92, 0.04, dc);
    float musicBrightGain = mix(0.88, 0.72, uAmoled) * (0.36 + uIntensity * 0.72) * (1.0 + smoothMotion * 0.32);
    float3 musicAmbient = (warmCore * coreGlow * 0.78 + chaoticColor * outerHalo * 0.46) * centerFocusMask * musicBrightGain;

    float musicWeight = uMusic * (1.0 - uFocus);
    float3 ambient = mix(standardOrFocus, musicAmbient, musicWeight);

    float blackFloor = mix(0.0, 0.018, uAmoled) * mix(1.0, 0.15, uFocus);
    ambient = max(ambient - float3(blackFloor), float3(0.0));

    float3 col = uBaseColor.rgb + ambient;

    if (uTouchIntensity > 0.01) {
        float3 touchLight = float3(0.0);
        touchLight += touchPulse(uv, uTouch0, aspect, vc1, vc3);
        touchLight += touchPulse(uv, uTouch1, aspect, vc1, vc3);
        touchLight += touchPulse(uv, uTouch2, aspect, vc1, vc3);
        touchLight += touchPulse(uv, uTouch3, aspect, vc1, vc3);
        touchLight += touchPulse(uv, uTouch4, aspect, vc1, vc3);
        col += touchLight * uTouchIntensity * mix(1.0, 0.25, uFocus);
    }

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

@Composable
fun LiquidLightBackground(
    atmosphere: AtmosphereConfig,
    isFocusMode: Boolean,
    focusGradientBrightness: Float = 0.15f,
    focusFlashBoostPercent: Int = 50,
    isMusicMode: Boolean = false,
    isGraphScreen: Boolean = false,
    isPlayingMusic: Boolean = false,
    musicVolume: Float = 1f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val systemAnimationsDisabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val shouldAnimate = atmosphere.animationsEnabled &&
        !systemAnimationsDisabled &&
        (powerManager?.isPowerSaveMode != true)

    val activePreset = when {
        isFocusMode -> atmosphere.focusPreset
        isMusicMode -> atmosphere.musicPreset
        else -> atmosphere.preset
    }
    val activeAccent = when {
        isFocusMode -> atmosphere.effectiveFocusAccent
        isMusicMode -> atmosphere.effectiveMusicAccent
        else -> atmosphere.effectiveAccent
    }
    val effectiveAmoled = when {
        isFocusMode -> atmosphere.focusAmoledBlack || atmosphere.amoledBlackEnabled
        isMusicMode -> atmosphere.musicAmoledBlack || atmosphere.amoledBlackEnabled
        else -> atmosphere.amoledBlackEnabled
    }
    val activeBgImageUri = when {
        isFocusMode -> atmosphere.focusBgImageUri
        isMusicMode -> atmosphere.musicBgImageUri ?: atmosphere.backgroundImageUri
        else -> atmosphere.backgroundImageUri
    }
    val bgImageModel = remember(activeBgImageUri) {
        LocalMediaStorage.toCoilModel(context, activeBgImageUri)
    }

    val focusFactor = animateFloatAsState(
        targetValue = if (isFocusMode) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "focus_amoled_transition"
    )
    val amoledFactor = animateFloatAsState(
        targetValue = if (effectiveAmoled) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "amoled_factor_transition"
    )
    val musicFactor = animateFloatAsState(
        targetValue = if (isMusicMode) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "music_mode_transition"
    )
    val musicPlayingBoostFactor = animateFloatAsState(
        targetValue = if (isPlayingMusic) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "focus_music_30pct_boost"
    )
    val animatedBaseBg = animateColorAsState(
        targetValue = if (effectiveAmoled) Color(0xFF000000) else activePreset.baseBg,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "amoled_base_bg"
    )
    val animatedC1 = animateColorAsState(
        targetValue = activePreset.liquid1,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "bg_c1"
    )
    val animatedC2 = animateColorAsState(
        targetValue = activePreset.liquid2,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "bg_c2"
    )
    val animatedC3 = animateColorAsState(
        targetValue = activeAccent,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "bg_c3"
    )

    // Animation state holders read strictly inside Canvas DrawScope (0 recompositions/sec)
    val timeSecondsState = remember { mutableFloatStateOf(0.8f) }
    val ripples = remember { Array(5) { MutableTouchRipple() } }
    val rippleDrawTick = remember { mutableIntStateOf(0) }
    val nextRippleIndex = remember { mutableIntStateOf(0) }
    val gyroXState = remember { mutableFloatStateOf(0f) }
    val gyroYState = remember { mutableFloatStateOf(0f) }

    val audioLevelState = remember { mutableFloatStateOf(0f) }
    val audioBassState = remember { mutableFloatStateOf(0f) }
    val audioBeatState = remember { mutableFloatStateOf(0f) }

    if (atmosphere.gyroParallaxEnabled && shouldAnimate) {
        DisposableEffect(context) {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    gyroXState.floatValue = (gyroXState.floatValue * 0.9f + event.values[1] * 0.1f).coerceIn(-1f, 1f)
                    gyroYState.floatValue = (gyroYState.floatValue * 0.9f + event.values[0] * 0.1f).coerceIn(-1f, 1f)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (gyro != null) {
                sensorManager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    LaunchedEffect(
        lifecycleOwner,
        shouldAnimate,
        isFocusMode,
        isMusicMode,
        isPlayingMusic,
        musicVolume,
        atmosphere.fluidSpeed,
        atmosphere.musicGradientSpeed,
        atmosphere.focusGradientSpeed
    ) {
        if (!shouldAnimate) {
            audioLevelState.floatValue = 0f
            audioBassState.floatValue = 0f
            audioBeatState.floatValue = 0f
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        val modeSpeed = when {
                            isFocusMode -> atmosphere.focusGradientSpeed.coerceIn(0.1f, 2.5f)
                            isMusicMode -> atmosphere.musicGradientSpeed.coerceIn(0.1f, 2.5f)
                            else -> atmosphere.fluidSpeed.coerceIn(0.1f, 2.5f)
                        }
                        val speedFactor = activePreset.motionSpeed * modeSpeed

                        if (isPlayingMusic) {
                            // Direct speaker-aligned VU meter response (no double slow blur lag)
                            val sample = AudioReactiveMonitor.sample(true, musicVolume)
                            audioLevelState.floatValue = sample.level
                            audioBassState.floatValue = sample.bass
                            audioBeatState.floatValue = sample.beatPulse
                        } else {
                            if (audioLevelState.floatValue > 0.001f) audioLevelState.floatValue *= 0.80f else audioLevelState.floatValue = 0f
                            if (audioBassState.floatValue > 0.001f) audioBassState.floatValue *= 0.80f else audioBassState.floatValue = 0f
                            if (audioBeatState.floatValue > 0.001f) audioBeatState.floatValue *= 0.78f else audioBeatState.floatValue = 0f
                        }

                        val audioFlowBoost = if (isPlayingMusic && (isMusicMode || isFocusMode)) {
                            1.0f + audioBassState.floatValue * 0.55f
                        } else 1.0f
                        timeSecondsState.floatValue += dt * speedFactor * audioFlowBoost

                        var anyActive = false
                        for (i in 0 until 5) {
                            val r = ripples[i]
                            if (r.active) {
                                anyActive = true
                                val newAge = r.ageSeconds + dt
                                if (newAge > 1.8f) {
                                    r.active = false
                                    r.ageSeconds = 10f
                                } else {
                                    r.ageSeconds = newAge
                                }
                            }
                        }
                        if (anyActive) {
                            rippleDrawTick.intValue = rippleDrawTick.intValue + 1
                        }
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    val allowFlashes = atmosphere.touchReactionEnabled &&
        (!isGraphScreen || atmosphere.graphTouchFlashesEnabled)

    LaunchedEffect(allowFlashes) {
        if (!allowFlashes) {
            for (i in 0 until 5) {
                ripples[i].active = false
                ripples[i].ageSeconds = 10f
            }
            rippleDrawTick.intValue = rippleDrawTick.intValue + 1
        }
    }

    val touchModifier = if (allowFlashes) {
        Modifier.pointerInput(allowFlashes) {
            var lastSpawnPos: Offset? = null
            var gestureFlashesCount = 0
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val pressedChange = event.changes.firstOrNull { it.pressed }

                    when (event.type) {
                        PointerEventType.Press -> {
                            if (pressedChange != null) {
                                lastSpawnPos = pressedChange.position
                                gestureFlashesCount = 1
                                val nx = (pressedChange.position.x / w).coerceIn(0f, 1f)
                                val ny = (pressedChange.position.y / h).coerceIn(0f, 1f)
                                val slot = ripples[nextRippleIndex.intValue % 5]
                                slot.x = nx
                                slot.y = ny
                                slot.ageSeconds = 0f
                                slot.active = true
                                nextRippleIndex.intValue = (nextRippleIndex.intValue + 1) % 5
                                rippleDrawTick.intValue = rippleDrawTick.intValue + 1
                            }
                        }
                        PointerEventType.Move -> {
                            if (pressedChange != null && gestureFlashesCount == 1) {
                                val prev = lastSpawnPos
                                val dist = if (prev != null) (pressedChange.position - prev).getDistance() else 0f
                                if (dist >= 140f) {
                                    lastSpawnPos = pressedChange.position
                                    gestureFlashesCount = 2
                                    val nx = (pressedChange.position.x / w).coerceIn(0f, 1f)
                                    val ny = (pressedChange.position.y / h).coerceIn(0f, 1f)
                                    val slot = ripples[nextRippleIndex.intValue % 5]
                                    slot.x = nx
                                    slot.y = ny
                                    slot.ageSeconds = 0f
                                    slot.active = true
                                    nextRippleIndex.intValue = (nextRippleIndex.intValue + 1) % 5
                                    rippleDrawTick.intValue = rippleDrawTick.intValue + 1
                                }
                            }
                        }
                        PointerEventType.Release -> {
                            if (event.changes.none { it.pressed }) {
                                gestureFlashesCount = 0
                                lastSpawnPos = null
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val normalOrMusicIntensity = if (isMusicMode) {
        if (atmosphere.musicGradientEnabled) atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f) else 0f
    } else {
        atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f)
    }

    // Focus gradient & flash settings scaled to 50% so 15% setting renders at half the previous brightness
    val effectiveFocusGain = if (atmosphere.focusGradientEnabled) {
        (focusGradientBrightness.coerceIn(0.05f, 1.0f) * 0.44f)
    } else 0f

    val touchIntensity = if (allowFlashes) atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f) else 0f

    val focusFlashBoostFactor = (focusFlashBoostPercent.coerceIn(0, 200) / 100f) * 0.5f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(animatedBaseBg.value)
            .then(touchModifier)
    ) {
        if (bgImageModel != null) {
            val imgAlpha = when {
                isFocusMode -> 0.09f
                isMusicMode -> 0.34f
                else -> 0.24f
            }
            AsyncImage(
                model = bgImageModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = imgAlpha,
                modifier = Modifier.fillMaxSize()
            )
        }

        val shaderAlpha = if (bgImageModel == null) 1f else if (isFocusMode) 0.82f else 0.76f
        val runtimeShader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldAnimate) {
            remember { runCatching { RuntimeShader(AMBIENT_LIGHT_AGSL) }.getOrNull() }
        } else {
            null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldAnimate && runtimeShader != null) {
            AmbientShaderLayer(
                shader = runtimeShader,
                timeState = timeSecondsState,
                intensity = normalOrMusicIntensity,
                touchIntensity = touchIntensity,
                amoledFlag = amoledFactor,
                focusFlag = focusFactor,
                focusBrightness = effectiveFocusGain,
                focusFlashBoost = focusFlashBoostFactor,
                musicFlag = musicFactor,
                musicSharpness = atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f),
                musicReactivity = atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f),
                musicPlayingFlag = musicPlayingBoostFactor,
                audioLevelState = audioLevelState,
                audioBassState = audioBassState,
                audioBeatState = audioBeatState,
                gyroXState = gyroXState,
                gyroYState = gyroYState,
                baseBgState = animatedBaseBg,
                c1State = animatedC1,
                c2State = animatedC2,
                c3State = animatedC3,
                ripples = ripples,
                rippleTick = rippleDrawTick,
                alpha = shaderAlpha
            )
        } else {
            AmbientCanvasLayer(
                shouldAnimate = shouldAnimate,
                timeState = timeSecondsState,
                intensity = normalOrMusicIntensity,
                touchIntensity = touchIntensity,
                amoledFactorState = amoledFactor,
                focusFactorState = focusFactor,
                focusBrightness = effectiveFocusGain,
                focusFlashBoost = focusFlashBoostFactor,
                musicFactorState = musicFactor,
                musicSharpness = atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f),
                musicReactivity = atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f),
                musicPlayingFactorState = musicPlayingBoostFactor,
                audioLevelState = audioLevelState,
                audioBassState = audioBassState,
                audioBeatState = audioBeatState,
                gyroXState = gyroXState,
                gyroYState = gyroYState,
                baseBgState = animatedBaseBg,
                c1State = animatedC1,
                c2State = animatedC2,
                c3State = animatedC3,
                ripples = ripples,
                rippleTick = rippleDrawTick,
                alpha = shaderAlpha
            )
        }

        content()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AmbientShaderLayer(
    shader: RuntimeShader,
    timeState: State<Float>,
    intensity: Float,
    touchIntensity: Float,
    amoledFlag: State<Float>,
    focusFlag: State<Float>,
    focusBrightness: Float,
    focusFlashBoost: Float,
    musicFlag: State<Float>,
    musicSharpness: Float,
    musicReactivity: Float,
    musicPlayingFlag: State<Float>,
    audioLevelState: State<Float>,
    audioBassState: State<Float>,
    audioBeatState: State<Float>,
    gyroXState: State<Float>,
    gyroYState: State<Float>,
    baseBgState: State<Color>,
    c1State: State<Color>,
    c2State: State<Color>,
    c3State: State<Color>,
    ripples: Array<MutableTouchRipple>,
    rippleTick: State<Int>,
    alpha: Float
) {
    val brush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val baseBg = baseBgState.value
        val c1 = c1State.value
        val c2 = c2State.value
        val c3 = c3State.value
        @Suppress("UNUSED_VARIABLE")
        val tickRead = rippleTick.value

        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTime", timeState.value)
        shader.setFloatUniform("uIntensity", intensity)
        shader.setFloatUniform("uTouchIntensity", touchIntensity)
        shader.setFloatUniform("uAmoled", amoledFlag.value)
        shader.setFloatUniform("uFocus", focusFlag.value)
        shader.setFloatUniform("uFocusBrightness", focusBrightness)
        shader.setFloatUniform("uFocusFlashBoost", focusFlashBoost)
        shader.setFloatUniform("uMusic", musicFlag.value)
        shader.setFloatUniform("uMusicSharpness", musicSharpness)
        shader.setFloatUniform("uMusicReactivity", musicReactivity)
        shader.setFloatUniform("uMusicPlaying", musicPlayingFlag.value)
        shader.setFloatUniform("uAudioLevel", audioLevelState.value)
        shader.setFloatUniform("uAudioBass", audioBassState.value)
        shader.setFloatUniform("uAudioBeat", audioBeatState.value)
        shader.setFloatUniform("uGyro", gyroXState.value, gyroYState.value)
        shader.setFloatUniform("uBaseColor", baseBg.red, baseBg.green, baseBg.blue, 1f)
        shader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
        shader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
        shader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)

        for (i in 0 until 5) {
            val r = ripples[i]
            shader.setFloatUniform(
                "uTouch$i",
                r.x,
                r.y,
                r.ageSeconds,
                if (r.active) 1f else 0f
            )
        }
        drawRect(brush = brush, alpha = alpha)
    }
}

private fun vividBoostColor(c: Color): Color {
    val peak = max(c.red, max(c.green, c.blue))
    if (peak <= 0.001f) return Color.White
    val nr = (c.red / peak).coerceIn(0f, 1f)
    val ng = (c.green / peak).coerceIn(0f, 1f)
    val nb = (c.blue / peak).coerceIn(0f, 1f)
    return Color(
        red = c.red * 0.35f + nr * 0.65f,
        green = c.green * 0.35f + ng * 0.65f,
        blue = c.blue * 0.35f + nb * 0.65f,
        alpha = 1f
    )
}

@Composable
private fun AmbientCanvasLayer(
    shouldAnimate: Boolean,
    timeState: State<Float>,
    intensity: Float,
    touchIntensity: Float,
    amoledFactorState: State<Float>,
    focusFactorState: State<Float>,
    focusBrightness: Float,
    focusFlashBoost: Float,
    musicFactorState: State<Float>,
    musicSharpness: Float,
    musicReactivity: Float,
    musicPlayingFactorState: State<Float>,
    audioLevelState: State<Float>,
    audioBassState: State<Float>,
    audioBeatState: State<Float>,
    gyroXState: State<Float>,
    gyroYState: State<Float>,
    baseBgState: State<Color>,
    c1State: State<Color>,
    c2State: State<Color>,
    c3State: State<Color>,
    ripples: Array<MutableTouchRipple>,
    rippleTick: State<Int>,
    alpha: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val baseBg = baseBgState.value
        val c1 = c1State.value
        val c2 = c2State.value
        val c3 = c3State.value
        val time = if (shouldAnimate) timeState.value else 0.8f
        val amoledFactor = amoledFactorState.value
        val focusFactor = focusFactorState.value
        val musicFactor = musicFactorState.value
        val musicPlayingFactor = musicPlayingFactorState.value
        val audioLevel = audioLevelState.value
        val audioBass = audioBassState.value
        val audioBeat = audioBeatState.value
        val gyroX = gyroXState.value
        val gyroY = gyroYState.value
        @Suppress("UNUSED_VARIABLE")
        val tickRead = rippleTick.value

        drawRect(color = baseBg)
        val w = size.width
        val h = size.height
        val dim = max(w, h)

        if (musicFactor > 0.5f && focusFactor < 0.5f) {
            val vc1 = vividBoostColor(c1)
            val vc2 = vividBoostColor(c2)
            val vc3 = vividBoostColor(c3)
            val baseCenter = Offset(w * (0.50f + gyroX * 0.03f), h * (0.43f + gyroY * 0.03f))
            val react = musicReactivity * musicPlayingFactor
            val vuScale = (audioLevel * 0.26f + audioBass * 0.20f) * react

            val lobe1Center = Offset(
                baseCenter.x + w * 0.06f * sin(time * 0.53f),
                baseCenter.y + h * 0.05f * cos(time * 0.71f)
            )
            val lobe2Center = Offset(
                baseCenter.x + w * 0.07f * cos(time * 0.47f + 1.1f),
                baseCenter.y + h * 0.06f * sin(time * 0.83f - 0.7f)
            )
            val radiusScale = 0.40f + (1f - musicSharpness) * 0.16f + vuScale * 0.08f
            val mainRadius = (dim * radiusScale).coerceAtLeast(1f)
            val secondaryRadius = (mainRadius * 0.84f).coerceAtLeast(1f)
            val coreAlpha = ((0.22f + intensity * 0.40f + vuScale * 0.16f) * alpha).coerceIn(0f, 0.85f)

            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to vc1.copy(alpha = (coreAlpha * 0.72f).coerceIn(0f, 1f)),
                    0.55f to vc2.copy(alpha = (coreAlpha * 0.32f).coerceIn(0f, 1f)),
                    1.0f to Color.Transparent,
                    center = lobe1Center,
                    radius = secondaryRadius
                ),
                center = lobe1Center,
                radius = secondaryRadius
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to vc3.copy(alpha = coreAlpha),
                    0.42f to vc1.copy(alpha = (coreAlpha * 0.48f).coerceIn(0f, 1f)),
                    0.82f to vc2.copy(alpha = (coreAlpha * 0.16f).coerceIn(0f, 1f)),
                    1.0f to Color.Transparent,
                    center = lobe2Center,
                    radius = mainRadius
                ),
                center = lobe2Center,
                radius = mainRadius
            )
        } else {
            val vuEnergy = (audioLevel * 0.65f + audioBass * 0.55f + audioBeat * 0.45f).coerceIn(0f, 1.3f)
            val focusFlashFactor = 1f + musicPlayingFactor * (0.10f + vuEnergy * (0.18f + focusFlashBoost * 0.70f))
            val focusBoost = focusBrightness * 1.35f * focusFlashFactor
            val effectiveFocusGain = (1f - focusFactor) * intensity + focusFactor * focusBoost
            val orbScale = (1f - amoledFactor * 0.18f) * (1f - focusFactor * 0.12f)

            val center1 = Offset(
                w * (0.26f + 0.22f * sin(time * 0.25f) + gyroX * 0.08f),
                h * (0.25f + 0.18f * cos(time * 0.21f) + gyroY * 0.08f)
            )
            val r1 = (dim * 0.62f * orbScale).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = (0.48f * effectiveFocusGain * alpha).coerceIn(0f, 1f)), Color.Transparent),
                    center = center1,
                    radius = r1
                ),
                center = center1,
                radius = r1
            )

            val center2 = Offset(
                w * (0.74f + 0.20f * cos(time * 0.20f) - gyroX * 0.06f),
                h * (0.64f + 0.20f * sin(time * 0.24f) - gyroY * 0.06f)
            )
            val r2 = (dim * 0.68f * orbScale).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = (0.45f * effectiveFocusGain * alpha).coerceIn(0f, 1f)), Color.Transparent),
                    center = center2,
                    radius = r2
                ),
                center = center2,
                radius = r2
            )

            val center3 = Offset(
                w * (0.50f + 0.22f * sin(time * 0.28f + 1.4f)),
                h * (0.48f + 0.22f * cos(time * 0.25f))
            )
            val r3 = (dim * 0.56f * orbScale).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = (0.40f * effectiveFocusGain * alpha).coerceIn(0f, 1f)), Color.Transparent),
                    center = center3,
                    radius = r3
                ),
                center = center3,
                radius = r3
            )
        }

        if (touchIntensity > 0.01f) {
            for (i in 0 until 5) {
                val r = ripples[i]
                if (r.active && r.ageSeconds < 1.8f) {
                    val center = Offset(r.x * w, r.y * h)
                    val progress = (r.ageSeconds / 1.8f).coerceIn(0f, 1f)
                    val flashScale = touchIntensity * (1f - focusFactor * 0.75f)
                    val flashAlpha = exp(-r.ageSeconds * 3.5f) * 0.55f * flashScale
                    val flashRadius = dim * 0.24f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c3.copy(alpha = flashAlpha.coerceIn(0f, 1f)), Color.Transparent),
                            center = center,
                            radius = flashRadius
                        ),
                        center = center,
                        radius = flashRadius
                    )
                    val waveRadius = dim * (0.04f + 0.44f * progress)
                    val waveAlpha = (1f - progress) * 0.55f * flashScale
                    drawCircle(
                        color = c3.copy(alpha = waveAlpha.coerceIn(0f, 1f)),
                        radius = waveRadius,
                        center = center,
                        style = Stroke(width = (10f * (1f - progress) + 2f))
                    )
                }
            }
        }
    }
}
