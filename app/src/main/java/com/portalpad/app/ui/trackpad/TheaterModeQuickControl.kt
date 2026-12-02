package com.portalpad.app.ui.trackpad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.portalpad.app.R
import com.portalpad.app.data.MAX_THEATER_ZOOM_PCT
import com.portalpad.app.data.MIN_THEATER_ZOOM_PCT
import com.portalpad.app.data.TheaterModeConfig
import com.portalpad.app.data.TheaterRoom
import com.portalpad.app.ui.theme.PhoneAccent
import com.portalpad.app.ui.theme.PhoneOnSurface
import com.portalpad.app.ui.theme.PhoneOnSurfaceMuted
import com.portalpad.app.ui.theme.PhonePrimary
import com.portalpad.app.ui.theme.PhonePrimaryBright
import com.portalpad.app.ui.theme.PhonePrimaryDim
import com.portalpad.app.ui.theme.PhoneSurface
import com.portalpad.app.ui.theme.PhoneSurfaceElevated
import kotlin.math.roundToInt

/**
 * Floating popup menu anchored to the Trackpad top-bar Theater icon.
 * Styled as a sibling to [SideModeQuickButton]'s quick menu, offering:
 * - Regular Fullscreen (Off) toggle card
 * - 6 dark 1080p empty cinema room thumbnails in a 2×3 grid
 * - Live screen zoom slider (40%..100%)
 */
@Composable
fun TheaterModeQuickMenuPopup(
    config: TheaterModeConfig,
    onDismiss: () -> Unit,
    onSelectOff: () -> Unit,
    onSelectRoom: (TheaterRoom) -> Unit,
    onChangeZoom: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val marginPx = with(density) { 8.dp.roundToPx() }
    val positionProvider = remember(marginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val x = (anchorBounds.right - popupContentSize.width)
                    .coerceAtMost(windowSize.width - popupContentSize.width - marginPx)
                    .coerceAtLeast(marginPx)
                val belowY = anchorBounds.bottom + marginPx
                val aboveY = anchorBounds.top - popupContentSize.height - marginPx
                val y = if (belowY + popupContentSize.height <= windowSize.height - marginPx || aboveY < marginPx) {
                    belowY.coerceAtMost((windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))
                } else {
                    aboveY
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        TheaterModeQuickMenuCard(
            isTheaterActive = config.isFramingDisplay(),
            selectedRoom = config.room,
            zoomPct = config.zoomPct,
            onSelectOff = onSelectOff,
            onSelectRoom = onSelectRoom,
            onChangeZoom = onChangeZoom,
        )
    }
}

@Composable
fun TheaterModeQuickMenuCard(
    isTheaterActive: Boolean,
    selectedRoom: TheaterRoom,
    zoomPct: Int,
    onSelectOff: () -> Unit,
    onSelectRoom: (TheaterRoom) -> Unit,
    onChangeZoom: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clampedZoom = zoomPct.coerceIn(MIN_THEATER_ZOOM_PCT, MAX_THEATER_ZOOM_PCT)
    Column(
        modifier = modifier
            .widthIn(min = 296.dp, max = 352.dp)
            .heightIn(max = 560.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(PhoneSurfaceElevated)
            .border(1.dp, PhonePrimaryDim, RoundedCornerShape(20.dp))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("theater_mode_quick_menu"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.theater_mode_menu_title),
                color = PhoneOnSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isTheaterActive) PhonePrimary.copy(alpha = 0.22f)
                        else Color.White.copy(alpha = 0.08f),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (isTheaterActive) "${selectedRoom.title} · $clampedZoom%" else "Fullscreen",
                    color = if (isTheaterActive) PhonePrimaryBright else PhoneOnSurfaceMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Regular Fullscreen (Off) option
        val offSelected = !isTheaterActive
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (offSelected) PhonePrimary.copy(alpha = 0.20f)
                    else Color.White.copy(alpha = 0.05f),
                )
                .border(
                    1.dp,
                    if (offSelected) PhonePrimaryBright else PhoneOnSurfaceMuted.copy(alpha = 0.24f),
                    RoundedCornerShape(14.dp),
                )
                .clickable(onClick = onSelectOff)
                .testTag("theater_mode_off_option")
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SideModeFullscreenGlyph(
                selected = offSelected,
                activeColor = PhonePrimaryBright,
                modifier = Modifier.size(width = 32.dp, height = 22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.theater_mode_off_option),
                    color = PhoneOnSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (offSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
                Text(
                    text = stringResource(R.string.theater_mode_off_subtitle),
                    color = PhoneOnSurfaceMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (offSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = PhonePrimaryBright,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 2×3 Grid of 6 1080p dark empty theater rooms
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.theater_mode_rooms_label),
                color = PhoneOnSurfaceMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            TheaterRoom.entries.chunked(2).forEach { rowRooms ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowRooms.forEach { room ->
                        val selected = isTheaterActive && selectedRoom == room
                        TheaterRoomThumbnailCard(
                            room = room,
                            selected = selected,
                            onClick = { onSelectRoom(room) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowRooms.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Live screen zoom slider (40%..100%)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.theater_mode_zoom_label, clampedZoom),
                color = PhoneOnSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Slider(
                value = clampedZoom.toFloat(),
                onValueChange = { v -> onChangeZoom(v.roundToInt()) },
                valueRange = MIN_THEATER_ZOOM_PCT.toFloat()..MAX_THEATER_ZOOM_PCT.toFloat(),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("theater_mode_zoom_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = PhonePrimaryBright,
                    activeTrackColor = PhonePrimary,
                    inactiveTrackColor = PhoneSurface,
                ),
            )
            Text(
                text = stringResource(R.string.theater_mode_zoom_note),
                color = PhoneOnSurfaceMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TheaterRoomThumbnailCard(
    room: TheaterRoom,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) PhoneAccent.copy(alpha = 0.22f)
                else Color.White.copy(alpha = 0.05f),
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PhoneAccent else PhoneOnSurfaceMuted.copy(alpha = 0.26f),
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .testTag("theater_room_option_${room.id}")
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black),
        ) {
            Image(
                painter = painterResource(room.drawableRes),
                contentDescription = room.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle preview glow outlining the dark cinema screen inside the 1080p room
            Canvas(modifier = Modifier.fillMaxSize()) {
                val left = room.screenLeft * size.width
                val top = room.screenTop * size.height
                val width = (room.screenRight - room.screenLeft) * size.width
                val height = (room.screenBottom - room.screenTop) * size.height
                val screenBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF9AC8FF).copy(alpha = 0.22f),
                        Color(0xFF28466E).copy(alpha = 0.10f),
                    ),
                    center = Offset(left + width / 2f, top + height / 2f),
                    radius = (width.coerceAtLeast(height) * 0.7f).coerceAtLeast(1f),
                )
                drawRoundRect(
                    brush = screenBrush,
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(1.5f, 1.5f),
                )
                drawRoundRect(
                    color = if (selected) PhoneAccent else Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(1.5f, 1.5f),
                    style = Stroke(width = if (selected) 1.6f else 1f),
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = PhoneAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(16.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                text = room.title,
                color = if (selected) PhoneOnSurface else PhoneOnSurface.copy(alpha = 0.92f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = room.subtitle,
                color = PhoneOnSurfaceMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
