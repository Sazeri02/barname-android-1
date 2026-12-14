package com.barname.prism

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.barname.prism.audio.PreviewSynth
import com.barname.prism.model.*
import com.barname.prism.ui.PrismApp
import com.barname.prism.ui.panel.Page
import com.barname.prism.ui.play.PlayField
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real UI with a silent engine. Run
 *   ./gradlew testDebugUnitTest -Pscreenshots
 * to (re)write the images in docs/screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var controller: SynthController
    private lateinit var field: PlayField

    private fun launch(
        panelOpen: Boolean = false,
        intro: Boolean = false,
        configure: SynthController.() -> Unit = {},
    ) {
        val engine = PreviewSynth()
        controller = SynthController(engine).apply(configure)
        field = PlayField(engine)
        compose.mainClock.autoAdvance = false
        compose.setContent { PrismApp(controller, field, initialPanelOpen = panelOpen, showIntro = intro) }
        frames(100)
    }

    private fun SynthController.preset(name: String) = loadPreset(Presets.indexOf(name))

    private fun frames(ms: Long) {
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }

    /** Positions are fractions of the surface. */
    private fun down(id: Long, fx: Float, fy: Float) = compose.runOnIdle {
        val l = field.layout!!
        field.down(id, fx * l.width, fy * l.height, System.nanoTime())
    }

    private fun slide(id: Long, fromX: Float, fromY: Float, toX: Float, toY: Float, steps: Int = 12) {
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            compose.runOnIdle {
                val l = field.layout!!
                field.move(id, (fromX + (toX - fromX) * t) * l.width, (fromY + (toY - fromY) * t) * l.height)
            }
            frames(16)
        }
    }

    private fun up(id: Long) = compose.runOnIdle { field.up(id, System.nanoTime()) }

    private fun capture(name: String) {
        val invalid = if (persian) Regex("[a-zA-Z0-9]") else Regex("[\u0600-\u06ff]")
        val nodes = compose.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = true)
        for (node in nodes.fetchSemanticsNodes()) {
            val config = node.config
            val labels = buildList {
                config.getOrNull(SemanticsProperties.Text)?.forEach { add(it.text) }
                config.getOrNull(SemanticsProperties.ContentDescription)?.let { addAll(it) }
                config.getOrNull(SemanticsProperties.StateDescription)?.let { add(it) }
            }
            for (text in labels) assertTrue("$name: $text", !invalid.containsMatchIn(text))
        }
        val folder = if (persian) "fa/" else ""
        compose.onRoot().captureRoboImage("../docs/screenshots/$folder$name.png")
    }

    @Test
    fun idle() {
        launch()
        frames(800)
        capture("idle")
    }

    @Test
    fun chord() {
        launch()
        down(1, 0.18f, 0.72f)
        down(2, 0.42f, 0.38f)
        frames(120)
        down(3, 0.63f, 0.55f)
        slide(2, 0.42f, 0.38f, 0.47f, 0.30f)
        down(4, 0.86f, 0.22f)
        slide(4, 0.80f, 0.30f, 0.86f, 0.22f, steps = 8)
        frames(60)
        capture("chord")
    }

    @Test
    fun jazzChords() {
        launch {
            preset("Suitcase keys")
            root = 2
            scaleIndex = 2 // Dorian
            chordMode = ChordMode.Ninth
            strum = Strum.Slow
        }
        down(1, 0.05f, 0.66f)
        frames(160)
        down(2, 0.25f, 0.36f)
        frames(400)
        capture("jazz-chords")
    }

    @Test
    fun chordPopover() {
        launch {
            preset("Velvet voices")
            root = 5
            scaleIndex = 0
            chordMode = ChordMode.Seventh
        }
        compose.onNodeWithContentDescription(words("Chords and strum", "هم‌صدایی و شیوهٔ نواختن")).performClick()
        frames(400)
        capture("chords")
    }

    @Test
    fun intro() {
        launch(intro = true) { preset("Horizon") }
        frames(900)
        capture("intro")
    }

    @Test
    fun soundPanel() {
        launch(panelOpen = true) { preset("Smoky vibes") }
        down(1, 0.35f, 0.18f)
        slide(1, 0.33f, 0.2f, 0.35f, 0.18f, steps = 6)
        frames(300)
        capture("sound-panel")
    }

    @Test
    fun keyAndScale() {
        launch { root = 3; scaleIndex = 0 }
        compose.onNodeWithContentDescription(words("Key and scale", "پایه و گام")).performClick()
        frames(400)
        capture("key-and-scale")
    }

    @Test
    @Config(qualifiers = "w731dp-h360dp-land-xhdpi")
    fun compactPhone() {
        launch()
        down(1, 0.3f, 0.5f)
        down(2, 0.6f, 0.35f)
        frames(300)
        capture("compact-phone")
        compose.onNodeWithContentDescription(words("Sound panel", "تنظیم صدا")).performClick()
        frames(350)
        assertTrue(field.layout!!.height > 90f)
        capture("compact-studio")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tablet() {
        launch(panelOpen = true) { preset("Club organ") }
        down(1, 0.2f, 0.25f)
        down(2, 0.45f, 0.18f)
        down(3, 0.7f, 0.22f)
        frames(400)
        capture("tablet")
    }

    @Test
    fun fretlessHold() {
        launch {
            fretless = true
            hold = true
            preset("Ether choir")
        }
        frames(50)
        down(1, 0.22f, 0.62f)
        down(2, 0.51f, 0.44f)
        down(3, 0.74f, 0.33f)
        frames(200)
        up(1)
        up(2)
        slide(3, 0.74f, 0.33f, 0.69f, 0.28f, steps = 10)
        frames(200)
        capture("free-and-hold")
    }

    @Test
    fun effects() {
        launch(panelOpen = true) { preset("Silver rain") }
        compose.onNodeWithText(Page.Space.title).performClick()
        frames(350)
        val pad = words("Drag across for echo, up for reverb", "برای پژواک به چپ و برای طنین به بالا بکشید")
        compose.onNodeWithContentDescription(pad).performTouchInput {
            click(Offset(width * 0.32f, height * 0.39f))
        }
        frames(120)
        assertEquals(if (persian) .68f else .32f, controller[Param.DelayMix], .01f)
        assertEquals(.61f, controller[Param.ReverbMix], .01f)
        capture("space")
        compose.onNodeWithText(Page.Motion.title).performClick()
        frames(200)
        capture("motion")
        compose.onNodeWithText(Page.Master.title).performClick()
        frames(200)
        capture("master")
    }

    @Test
    fun browse() {
        launch { preset("Horizon") }
        compose.onNodeWithText(controller.preset.title).performClick()
        frames(380)
        compose.onNodeWithText(Category.Nocturne.title).performClick()
        frames(180)
        val patch = Presets.indexOf("Amber felt")
        compose.onNodeWithText(Presets.all[patch].title).performClick()
        frames(350)
        assertEquals(patch, controller.presetIndex)
        capture("library")
    }
}
