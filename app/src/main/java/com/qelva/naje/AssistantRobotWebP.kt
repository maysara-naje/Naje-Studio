package com.qelva.naje

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Animated WebP previews of the real «مساعدك» robot.
 *
 * The owner's format decision: the small slots (the picker's two cards and the
 * seated robot on the bot page) show the same robot the website renders, but as
 * an animated WebP loop rather than a 3D scene - no WebView per tile.
 *
 * Asset contract (produced outside the repo, dropped into assets/robots/):
 *   musaidak-idle-<theme>-<colour>.webp
 *   512x512, transparent RGBA, 2.5s seamless loop at 24fps.
 *   theme  = white | black   (white-theme robot for the app's dark mode and the
 *                             other way round, as the owner set it)
 *   colour = gold, green, purple, blue, pink, red, orange, cyan, yellow, teal
 *            (the same ids as ASSISTANT_ACCENTS and the GLB body variants)
 *
 * Until an asset is present the preview falls back to the existing static face,
 * so the UI never shows a hole while the files are still being rendered.
 */
object AssistantRobotWebP {
    val COLOURS = listOf(
        "gold", "green", "purple", "blue", "pink",
        "red", "orange", "cyan", "yellow", "teal",
    )

    /** White-theme robot in the app's dark mode, black-theme robot in light mode. */
    fun theme(darkAppTheme: Boolean): String = if (darkAppTheme) "white" else "black"

    /** Asset path for a variant id such as "black-teal"; unknown ids fall back to gold. */
    fun assetPath(variantId: String, darkAppTheme: Boolean): String =
        assetPathForTheme(variantId, theme(darkAppTheme))

    /** Asset path when the theme is already decided ("white"/"black"). */
    fun assetPathForTheme(variantId: String, theme: String): String {
        val colour = variantId.trim().lowercase().substringAfter('-', "gold")
            .let { if (it in COLOURS) it else "gold" }
        val safeTheme = if (theme == "white") "white" else "black"
        return "file:///android_asset/robots/musaidak-idle-$safeTheme-$colour.webp"
    }
}

/**
 * The robot as an animated WebP, sized by the caller. Falls back to the static
 * face when the asset is missing or cannot be decoded (older devices without
 * animated-WebP support get the first frame, which is the same picture).
 */
@Composable
fun AssistantRobotAnimated(
    variant: AssistantVariant,
    size: Dp,
    modifier: Modifier = Modifier,
    /** Force the asset theme ("white"/"black"); null follows the app theme. */
    theme: String? = null,
) {
    val dark = IsDark
    val resolvedTheme = theme ?: AssistantRobotWebP.theme(dark)
    var failed by remember(variant.id, resolvedTheme) { mutableStateOf(false) }
    if (failed) {
        AssistantRobotFace(variant = variant, size = size, modifier = modifier)
        return
    }
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(AssistantRobotWebP.assetPathForTheme(variant.id, resolvedTheme))
            .crossfade(false)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
        onError = { failed = true },
    )
}
