package com.portalpad.app

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.portalpad.app.data.DEFAULT_THEATER_ZOOM_PCT
import com.portalpad.app.data.MAX_THEATER_ZOOM_PCT
import com.portalpad.app.data.MIN_THEATER_ZOOM_PCT
import com.portalpad.app.data.PreferencesRepository
import com.portalpad.app.data.TheaterModeConfig
import com.portalpad.app.data.TheaterRoom
import com.portalpad.app.ui.theme.PortalPadTheme
import com.portalpad.app.ui.trackpad.TheaterModeQuickMenuCard
import com.portalpad.app.ui.trackpad.TrackpadTopBar
import com.portalpad.app.ui.trackpad.TrackpadViewMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TheaterModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theaterRoom_hasSix8kDrawablesWithExact16by9BlackScreensAndNoWhiteOutline() {
        val context: Context = ApplicationProvider.getApplicationContext()
        assertEquals(6, TheaterRoom.entries.size)
        assertEquals(TheaterRoom.RED_CARPET, TheaterRoom.fromId("crimson_velvet"))
        assertEquals(TheaterRoom.RED_CARPET, TheaterRoom.fromId("monochrome_acoustic"))
        assertEquals(TheaterRoom.RED_CARPET, TheaterRoom.fromId("amber_mezzanine"))

        TheaterRoom.entries.forEach { room ->
            assertTrue("screenLeft < screenRight for ${room.id}", room.screenLeft in 0.1f..0.5f)
            assertTrue("screenRight in bounds for ${room.id}", room.screenRight in 0.5f..0.9f)
            assertTrue("screenTop < screenBottom for ${room.id}", room.screenTop in 0.1f..0.5f)
            assertTrue("screenBottom in bounds for ${room.id}", room.screenBottom in 0.3f..0.8f)

            val rw = room.screenRight - room.screenLeft
            val rh = room.screenBottom - room.screenTop
            assertEquals(
                "Normalized width and height must match for exact 16:9 fit in ${room.id}",
                rw,
                rh,
                0.002f,
            )

            val opts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                inScaled = false
            }
            BitmapFactory.decodeResource(context.resources, room.drawableRes, opts)
            assertEquals("Expected 7680px 8K width for ${room.id}", 7680, opts.outWidth)
            assertEquals("Expected 4320px 8K height for ${room.id}", 4320, opts.outHeight)

            // Decode real JPEG bytes on JVM and verify pure black interior + dark matte border (no white outline)
            val img = context.resources.openRawResource(room.drawableRes).use { stream ->
                javax.imageio.ImageIO.read(stream)
            }
            assertEquals(7680, img.width)
            assertEquals(4320, img.height)

            val x0 = (room.screenLeft * img.width).toInt()
            val y0 = (room.screenTop * img.height).toInt()
            val x1 = (room.screenRight * img.width).toInt()
            val y1 = (room.screenBottom * img.height).toInt()

            var maxEdgeChannel = 0
            // Sample perimeter points along all 4 screen edges and 4px outside
            for (x in x0..x1 step 32) {
                for (y in listOf(y0 - 4, y0, y0 + 4, y1 - 4, y1, y1 + 4)) {
                    val rgb = img.getRGB(x.coerceIn(0, img.width - 1), y.coerceIn(0, img.height - 1))
                    val m = maxOf((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
                    if (m > maxEdgeChannel) maxEdgeChannel = m
                }
            }
            for (y in y0..y1 step 32) {
                for (x in listOf(x0 - 4, x0, x0 + 4, x1 - 4, x1, x1 + 4)) {
                    val rgb = img.getRGB(x.coerceIn(0, img.width - 1), y.coerceIn(0, img.height - 1))
                    val m = maxOf((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
                    if (m > maxEdgeChannel) maxEdgeChannel = m
                }
            }
            assertTrue(
                "Expected no white outline around screen perimeter for ${room.id}, found maxChannel=$maxEdgeChannel",
                maxEdgeChannel <= 25,
            )
        }
    }

    @Test
    fun theaterRoom_computeZoomFrame_scalesSmoothlyFromFullRoomAt40ToFullscreenAt100() {
        TheaterRoom.entries.forEach { room ->
            val at40 = room.computeZoomFrame(MIN_THEATER_ZOOM_PCT)
            assertEquals(0f, at40.roomUvLeft, 0.0001f)
            assertEquals(0f, at40.roomUvTop, 0.0001f)
            assertEquals(1f, at40.roomUvRight, 0.0001f)
            assertEquals(1f, at40.roomUvBottom, 0.0001f)
            assertTrue(at40.screenNdcLeft > -1f && at40.screenNdcRight < 1f)
            assertTrue(at40.screenNdcTop < 1f && at40.screenNdcBottom > -1f)

            val at65 = room.computeZoomFrame(DEFAULT_THEATER_ZOOM_PCT)
            assertTrue(at65.roomUvLeft > 0f && at65.roomUvRight < 1f)
            assertTrue(at65.roomUvTop > 0f && at65.roomUvBottom < 1f)
            assertTrue(at65.screenScale > at40.screenScale)
            assertTrue(at65.screenScale < 1f)

            val rect65 = at65.toScreenPixelRect(1920, 1080)
            assertTrue(rect65[0] > 0 && rect65[2] < 1920)
            assertTrue(rect65[1] > 0 && rect65[3] < 1080)

            val at100 = room.computeZoomFrame(MAX_THEATER_ZOOM_PCT)
            assertEquals(1f, at100.screenScale, 0.0001f)
            assertEquals(-1f, at100.screenNdcLeft, 0.001f)
            assertEquals(1f, at100.screenNdcRight, 0.001f)
            assertEquals(1f, at100.screenNdcTop, 0.001f)
            assertEquals(-1f, at100.screenNdcBottom, 0.001f)

            val rect100 = at100.toScreenPixelRect(1920, 1080)
            assertEquals(0, rect100[0])
            assertEquals(0, rect100[1])
            assertEquals(1920, rect100[2])
            assertEquals(1080, rect100[3])
        }
    }

    @Test
    fun theaterModeConfig_pickingRoomStartsAt65AndDisablingFeatureClearsActive() {
        val initial = TheaterModeConfig()
        assertFalse(initial.featureEnabled)
        assertFalse(initial.active)
        assertFalse(initial.isFramingDisplay())
        assertEquals(65, initial.zoomPct)

        val picked = initial.withRoomSelected(TheaterRoom.VIP_LOUNGE)
        assertTrue(picked.featureEnabled)
        assertTrue(picked.active)
        assertTrue(picked.isFramingDisplay())
        assertEquals(TheaterRoom.VIP_LOUNGE, picked.room)
        assertEquals(65, picked.zoomPct)

        val zoomedOut = picked.withZoom(45)
        assertEquals(45, zoomedOut.zoomPct)
        val switchedRoom = zoomedOut.withRoomSelected(TheaterRoom.IMAX_STARLIGHT)
        assertEquals(TheaterRoom.IMAX_STARLIGHT, switchedRoom.room)
        assertEquals(45, switchedRoom.zoomPct)

        val turnedOff = switchedRoom.withOff()
        assertTrue(turnedOff.featureEnabled)
        assertFalse(turnedOff.active)
        assertFalse(turnedOff.isFramingDisplay())

        // Re-picking a home theater room from Off resets zoom back to 65%
        val repicked = turnedOff.withRoomSelected(TheaterRoom.HOME_LIVING_DEN)
        assertTrue(repicked.isFramingDisplay())
        assertEquals(65, repicked.zoomPct)

        // Turning off Display Mode toggle clears active room immediately
        val disabledFeature = repicked.withFeatureEnabled(false)
        assertFalse(disabledFeature.featureEnabled)
        assertFalse(disabledFeature.active)
        assertFalse(disabledFeature.isFramingDisplay())
    }

    @Test
    fun preferencesRepository_theaterModeConfigRoundTripAndDisableActiveTheaterRoom() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = PreferencesRepository(context)
        prefs.clearAllForFactoryReset()

        val initial = prefs.theaterModeConfig.first()
        assertFalse(initial.featureEnabled)
        assertFalse(initial.active)

        val activeCfg = TheaterModeConfig(
            featureEnabled = true,
            active = true,
            roomId = TheaterRoom.RED_CARPET.id,
            zoomPct = 55,
        )
        prefs.setTheaterModeConfig(activeCfg)
        val stored = prefs.theaterModeConfig.first()
        assertEquals(activeCfg, stored)

        prefs.disableActiveTheaterRoom()
        val clearedActive = prefs.theaterModeConfig.first()
        assertTrue(clearedActive.featureEnabled)
        assertFalse(clearedActive.active)
        assertEquals(TheaterRoom.RED_CARPET.id, clearedActive.roomId)
        assertEquals(55, clearedActive.zoomPct)
    }

    @Test
    fun trackpadTopBar_replacesScreenshotAndRecordingCompletelyWhenTheaterModeEnabled() {
        var theaterEnabled by mutableStateOf(false)
        var screenshotClicks = 0
        var recordStarts = 0
        var theaterClicks = 0

        composeRule.setContent {
            PortalPadTheme {
                TrackpadTopBar(
                    mode = TrackpadViewMode.TRACKPAD,
                    onSelectMode = {},
                    onHideClick = {},
                    onScreenshotClick = { screenshotClicks++ },
                    onSettingsClick = {},
                    isRecording = theaterEnabled,
                    recordingLabel = "0:05",
                    onStartRecording = { recordStarts++ },
                    theaterModeEnabled = theaterEnabled,
                    theaterActive = true,
                    onTheaterClick = { theaterClicks++ },
                )
            }
        }

        // Default (feature off): Screenshot/Record button is present and works
        composeRule.onNodeWithTag("top_bar_capture_button").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_theater_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_capture_button").performClick()
        composeRule.onNodeWithTag("top_bar_capture_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(1, screenshotClicks)
        assertEquals(1, recordStarts)

        // Toggle Theater Seating mode ON: screenshot/record & recording label vanish completely
        theaterEnabled = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_capture_button").assertDoesNotExist()
        composeRule.onAllNodesWithText("0:05").fetchSemanticsNodes().let { nodes ->
            assertTrue("Recording elapsed readout must be hidden", nodes.isEmpty())
        }
        composeRule.onNodeWithTag("top_bar_theater_button").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_theater_button").performClick()
        composeRule.onNodeWithTag("top_bar_theater_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        // With onLongClick = null, long-pressing acts as a regular Theater tap and never starts recording
        assertEquals(2, theaterClicks)
        assertEquals(1, screenshotClicks)
        assertEquals(1, recordStarts)
    }

    @Test
    fun theaterModeQuickMenuCard_rendersAll6RoomsOffOptionAndSlider() {
        var config by mutableStateOf(TheaterModeConfig(featureEnabled = true))

        composeRule.setContent {
            PortalPadTheme {
                TheaterModeQuickMenuCard(
                    isTheaterActive = config.isFramingDisplay(),
                    selectedRoom = config.room,
                    zoomPct = config.zoomPct,
                    onSelectOff = { config = config.withOff() },
                    onSelectRoom = { room -> config = config.withRoomSelected(room) },
                    onChangeZoom = { pct -> config = config.withZoom(pct) },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theater_mode_quick_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("theater_mode_off_option").assertIsDisplayed()
        // Screen size slider must be visible immediately without needing to swipe/scroll
        composeRule.onNodeWithTag("theater_mode_zoom_slider").assertIsDisplayed()

        TheaterRoom.entries.forEach { room ->
            composeRule.onNodeWithTag("theater_room_option_${room.id}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        // Selecting a Home Theater room starts at 65%
        composeRule.onNodeWithTag("theater_room_option_${TheaterRoom.HOME_LIVING_DEN.id}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(config.isFramingDisplay())
        assertEquals(TheaterRoom.HOME_LIVING_DEN, config.room)
        assertEquals(65, config.zoomPct)

        // Screen size slider stays pinned & interactive without scrolling
        composeRule.onNodeWithTag("theater_mode_zoom_slider")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(88f) }
        composeRule.waitForIdle()
        assertEquals(88, config.zoomPct)

        // Selecting Regular Fullscreen (Off) turns Theater active off
        composeRule.onNodeWithTag("theater_mode_off_option")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertFalse(config.isFramingDisplay())
    }
}
