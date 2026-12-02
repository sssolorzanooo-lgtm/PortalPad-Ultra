package com.portalpad.app.data

import com.portalpad.app.R
import kotlinx.serialization.Serializable

const val MIN_THEATER_ZOOM_PCT = 40
const val MAX_THEATER_ZOOM_PCT = 100
const val DEFAULT_THEATER_ZOOM_PCT = 65

/**
 * Six pre-bundled 4K UHD (3840x2160) empty dark theater rooms. Each room declares
 * the exact 16:9 (`rw == rh`) normalized [0..1] bounding box of its pure pitch-black
 * cinema screen opening so the live external display locks cleanly edge-to-edge with
 * zero border gaps or white outline across all zoom steps.
 */
@Serializable
enum class TheaterRoom(
    val id: String,
    val title: String,
    val subtitle: String,
    val drawableRes: Int,
    val screenLeft: Float,
    val screenTop: Float,
    val screenRight: Float,
    val screenBottom: Float,
) {
    CRIMSON_VELVET(
        id = "crimson_velvet",
        title = "Crimson Velvet",
        subtitle = "Red curtains & brass",
        drawableRes = R.drawable.img_theater_crimson_velvet,
        screenLeft = 0.3750f,
        screenTop = 0.2730f,
        screenRight = 0.6250f,
        screenBottom = 0.5230f,
    ),
    RED_CARPET(
        id = "red_carpet",
        title = "Red Carpet",
        subtitle = "Classic multiplex",
        drawableRes = R.drawable.img_theater_red_carpet,
        screenLeft = 0.3870f,
        screenTop = 0.2600f,
        screenRight = 0.6130f,
        screenBottom = 0.4860f,
    ),
    MONOCHROME_ACOUSTIC(
        id = "monochrome_acoustic",
        title = "Monochrome",
        subtitle = "Acoustic steel hall",
        drawableRes = R.drawable.img_theater_monochrome_acoustic,
        screenLeft = 0.3970f,
        screenTop = 0.3070f,
        screenRight = 0.6030f,
        screenBottom = 0.5130f,
    ),
    AMBER_MEZZANINE(
        id = "amber_mezzanine",
        title = "Amber Hall",
        subtitle = "Warm sconce glow",
        drawableRes = R.drawable.img_theater_amber_mezzanine,
        screenLeft = 0.3980f,
        screenTop = 0.2980f,
        screenRight = 0.6080f,
        screenBottom = 0.5080f,
    ),
    VIP_LOUNGE(
        id = "vip_lounge",
        title = "VIP Lounge",
        subtitle = "Leather recliners",
        drawableRes = R.drawable.img_theater_vip_lounge,
        screenLeft = 0.3820f,
        screenTop = 0.2120f,
        screenRight = 0.6180f,
        screenBottom = 0.4480f,
    ),
    IMAX_STARLIGHT(
        id = "imax_starlight",
        title = "IMAX Dome",
        subtitle = "Starlight stadium",
        drawableRes = R.drawable.img_theater_imax_starlight,
        screenLeft = 0.3530f,
        screenTop = 0.2460f,
        screenRight = 0.6490f,
        screenBottom = 0.5420f,
    ),
    ;

    /**
     * Fitted 16:9 normalized target rectangle `(left, top, right, bottom)` centered
     * inside the room's cinema screen opening so 16:9 content renders unstretched.
     */
    fun fittedVideoTargetRect(): FloatArray {
        val rw = (screenRight - screenLeft).coerceAtLeast(0.05f)
        val rh = (screenBottom - screenTop).coerceAtLeast(0.05f)
        val size = minOf(rw, rh)
        val cx = (screenLeft + screenRight) / 2f
        val cy = (screenTop + screenBottom) / 2f
        return floatArrayOf(
            (cx - size / 2f).coerceIn(0f, 1f),
            (cy - size / 2f).coerceIn(0f, 1f),
            (cx + size / 2f).coerceIn(0f, 1f),
            (cy + size / 2f).coerceIn(0f, 1f),
        )
    }

    /**
     * Computes the visible crop window of this 4K theater backdrop and the
     * matching OpenGL NDC quad bounds for the live virtual display screen at [zoomPct].
     *
     * - `zoomPct == 40`: full 4K theater room (`[0,0,1,1]`) is visible around the screen.
     * - `zoomPct == 65`: mid-auditorium view (~60% screen with seats, walls & ceiling).
     * - `zoomPct == 100`: camera zoomed completely into the screen (`[-1,1]x[-1,1]`).
     */
    fun computeZoomFrame(zoomPct: Int): TheaterZoomFrame {
        val clampedZoom = zoomPct.coerceIn(MIN_THEATER_ZOOM_PCT, MAX_THEATER_ZOOM_PCT)
        val target = fittedVideoTargetRect()
        val vtL = target[0]
        val vtT = target[1]
        val vtR = target[2]
        val vtB = target[3]
        val minScale = (vtR - vtL).coerceIn(0.05f, 0.95f)

        val sliderT = (clampedZoom - MIN_THEATER_ZOOM_PCT).toFloat() /
            (MAX_THEATER_ZOOM_PCT - MIN_THEATER_ZOOM_PCT).toFloat()
        val effectiveScale = (minScale + (1f - minScale) * sliderT).coerceIn(minScale, 1f)
        val cropSize = (minScale / effectiveScale).coerceIn(minScale, 1f)
        val zoomInFraction = ((1f - cropSize) / (1f - minScale)).coerceIn(0f, 1f)

        val cropL = (vtL * zoomInFraction).coerceIn(0f, 1f)
        val cropR = (1f - (1f - vtR) * zoomInFraction).coerceIn(0f, 1f)
        val cropT = (vtT * zoomInFraction).coerceIn(0f, 1f)
        val cropB = (1f - (1f - vtB) * zoomInFraction).coerceIn(0f, 1f)

        val cropW = (cropR - cropL).coerceAtLeast(1e-4f)
        val cropH = (cropB - cropT).coerceAtLeast(1e-4f)

        val uFracL = ((vtL - cropL) / cropW).coerceIn(0f, 1f)
        val uFracR = ((vtR - cropL) / cropW).coerceIn(0f, 1f)
        val vFracT = ((vtT - cropT) / cropH).coerceIn(0f, 1f)
        val vFracB = ((vtB - cropT) / cropH).coerceIn(0f, 1f)

        return TheaterZoomFrame(
            roomUvLeft = cropL,
            roomUvTop = cropT,
            roomUvRight = cropR,
            roomUvBottom = cropB,
            screenNdcLeft = -1f + 2f * uFracL,
            screenNdcRight = -1f + 2f * uFracR,
            screenNdcTop = 1f - 2f * vFracT,
            screenNdcBottom = 1f - 2f * vFracB,
            screenScale = effectiveScale,
        )
    }

    companion object {
        fun fromId(id: String?): TheaterRoom =
            entries.firstOrNull { it.id == id } ?: CRIMSON_VELVET
    }
}

/**
 * Paired viewport framing output from [TheaterRoom.computeZoomFrame]:
 * - [roomUvLeft]..[roomUvBottom]: sub-rectangle `[0..1]` of the 4K theater photo visible.
 * - [screenNdcLeft]..[screenNdcBottom]: OpenGL clip-space bounds `[-1..1]` where the live
 *   screen draws (`y = +1` top, `y = -1` bottom).
 */
data class TheaterZoomFrame(
    val roomUvLeft: Float,
    val roomUvTop: Float,
    val roomUvRight: Float,
    val roomUvBottom: Float,
    val screenNdcLeft: Float,
    val screenNdcTop: Float,
    val screenNdcRight: Float,
    val screenNdcBottom: Float,
    val screenScale: Float,
) {
    /** Converts the live screen NDC bounds into pixel coordinates on a panel of size [widthPx]×[heightPx]. */
    fun toScreenPixelRect(widthPx: Int, heightPx: Int): IntArray {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        val left = (((screenNdcLeft + 1f) / 2f) * w).toInt().coerceIn(0, w - 1)
        val right = (((screenNdcRight + 1f) / 2f) * w).toInt().coerceIn(left + 1, w)
        val top = (((1f - screenNdcTop) / 2f) * h).toInt().coerceIn(0, h - 1)
        val bottom = (((1f - screenNdcBottom) / 2f) * h).toInt().coerceIn(top + 1, h)
        return intArrayOf(left, top, right, bottom)
    }
}

/**
 * Persisted Theater Seating mode state (experimental). Stored as JSON in [PreferencesRepository].
 *
 * - [featureEnabled]: toggled from Settings → Display mode (beta); swaps the Trackpad/AirMouse
 *   top-bar screenshot button for the Theater quick-menu button.
 * - [active]: true once the user selects one of the 6 theater rooms in the quick menu; false when
 *   "Regular Fullscreen (Off)" is selected.
 * - [roomId]: selected [TheaterRoom.id].
 * - [zoomPct]: zoom slider percentage in `[40..100]`, defaulting to `65` when picking a room.
 */
@Serializable
data class TheaterModeConfig(
    val featureEnabled: Boolean = false,
    val active: Boolean = false,
    val roomId: String = TheaterRoom.CRIMSON_VELVET.id,
    val zoomPct: Int = DEFAULT_THEATER_ZOOM_PCT,
) {
    val room: TheaterRoom get() = TheaterRoom.fromId(roomId)

    fun isFramingDisplay(): Boolean = featureEnabled && active && zoomPct < MAX_THEATER_ZOOM_PCT

    fun computeZoomFrame(): TheaterZoomFrame = room.computeZoomFrame(zoomPct)

    fun withFeatureEnabled(enabled: Boolean): TheaterModeConfig =
        if (enabled) copy(featureEnabled = true)
        else copy(featureEnabled = false, active = false)

    fun withRoomSelected(selectedRoom: TheaterRoom): TheaterModeConfig {
        val nextZoom = if (!active || zoomPct >= MAX_THEATER_ZOOM_PCT) {
            DEFAULT_THEATER_ZOOM_PCT
        } else {
            zoomPct.coerceIn(MIN_THEATER_ZOOM_PCT, MAX_THEATER_ZOOM_PCT)
        }
        return copy(
            featureEnabled = true,
            active = true,
            roomId = selectedRoom.id,
            zoomPct = nextZoom,
        )
    }

    fun withOff(): TheaterModeConfig = copy(active = false)

    fun withZoom(pct: Int): TheaterModeConfig = copy(
        featureEnabled = true,
        active = true,
        zoomPct = pct.coerceIn(MIN_THEATER_ZOOM_PCT, MAX_THEATER_ZOOM_PCT),
    )
}
