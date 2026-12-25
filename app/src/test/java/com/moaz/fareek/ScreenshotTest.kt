package com.moaz.fareek

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w420dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun shot(
        name: String,
        dir: LayoutDirection,
        backgroundId: String = "midnight",
        content: @androidx.compose.runtime.Composable () -> Unit
    ) {
        compose.setContent {
            FareekTheme(themeMode = "dark", accentId = "blue", backgroundId = backgroundId) {
                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                    Surface(color = palette().background, modifier = Modifier.fillMaxSize()) {
                        // نفس حشو التطبيق (12dp) عشان الفريم المعزول يطابق الشاشة الحقيقية
                        Box(Modifier.fillMaxSize().padding(horizontal = 12.dp)) { content() }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun work_arabic() = shot("work_ar", LayoutDirection.Rtl) { WorkScreen() }

    @Test
    fun work_english() = shot("work_en", LayoutDirection.Ltr) { WorkScreen() }

    @Test
    fun settings_arabic() = shot("settings_ar", LayoutDirection.Rtl) {
        SettingsScreen(onDiagnostics = {}, onChanged = {})
    }

    @Test
    fun settings_english() = shot("settings_en", LayoutDirection.Ltr) {
        SettingsScreen(onDiagnostics = {}, onChanged = {})
    }

    @Test
    fun apps() = shot("apps", LayoutDirection.Rtl) { AppsScreen() }

    @Test
    fun brain() = shot("brain", LayoutDirection.Rtl) { BrainScreen() }

    @Test
    fun api() = shot("api", LayoutDirection.Rtl) { ApiScreen() }

    @Test
    fun splash_mid() = shot("splash_mid", LayoutDirection.Rtl) {
        SplashArt(Modifier.fillMaxSize())
    }

    @Test
    fun bottomBar() = shot("bottom_bar", LayoutDirection.Rtl) {
        GlassBottomBar(selected = 0, onSelect = {}, hazeState = dev.chrisbanes.haze.HazeState())
    }

    /** شخصية واحدة كفريم ثابت قبل ما نعمل الطقم كله. */
    @Test
    fun characterPlanner() = shot("character_planner", LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            AgentFigure(
                role = AgentRole.PLANNER,
                pose = AgentPose.THINKING,
                phase = 0.2f,
                modifier = Modifier.size(320.dp)
            )
        }
    }

    @Test
    fun characterCoder() = shot("character_coder", LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            AgentFigure(role = AgentRole.CODER, pose = AgentPose.TYPING, phase = 0.35f, modifier = Modifier.size(320.dp))
        }
    }

    @Test
    fun characterReviewer() = shot("character_reviewer", LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            AgentFigure(role = AgentRole.REVIEWER, pose = AgentPose.REVIEWING, phase = 0.6f, modifier = Modifier.size(320.dp))
        }
    }


    /** قياس فعلي: بند الحدود عشان نعرف مين اللي بيعدّي عرض الشاشة في RTL. */
    @Test
    fun rtlBounds() {
        compose.setContent {
            FareekTheme(themeMode = "dark", accentId = "blue", backgroundId = "midnight") {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(color = palette().background, modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
                                AmbientBackdrop()
                                WorkScreen()
                            }
                        }
                    }
                }
            }
        }
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val work = compose.onNodeWithTag("work_root").getUnclippedBoundsInRoot()
        val card = compose.onAllNodesWithTag("role_card")[0].getUnclippedBoundsInRoot()
        println("BOUNDS root=$root")
        println("BOUNDS work=$work")
        println("BOUNDS card=$card")
        val line = "rootW=${root.right - root.left} cardL=${card.left} cardR=${card.right} " +
            "workL=${work.left} workR=${work.right} cardW=${card.right - card.left} rootR=${root.right}"
        println("BOUNDS $line")
        val f = java.io.File("build/screenshots/bounds.txt")
        f.parentFile?.mkdirs()
        f.appendText(line + "\n")
    }

    /** الشكل الكامل: الغسيل المتدرّج تحت الكروت الزجاجية والشريط، مش شاشة معزولة. */
    /** نفس تركيب التطبيق الحقيقي: نفس الحشو ونفس ترتيب الطبقات. */
    @androidx.compose.runtime.Composable
    private fun Shell(backgroundId: String, dir: LayoutDirection) {
        val haze = androidx.compose.runtime.remember { dev.chrisbanes.haze.HazeState() }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
                AmbientBackdrop()
                WorkScreen()
            }
            GlassBottomBar(selected = 0, onSelect = {}, hazeState = haze)
        }
    }

    @Test
    fun fullShellMidnight() = shot("shell_midnight", LayoutDirection.Rtl, "midnight") {
        Shell("midnight", LayoutDirection.Rtl)
    }

    @Test
    fun fullShellBlack() = shot("shell_black", LayoutDirection.Rtl, "black") {
        Shell("black", LayoutDirection.Rtl)
    }

    @Test
    fun fullShellBrown() = shot("shell_brown", LayoutDirection.Rtl, "brown") {
        Shell("brown", LayoutDirection.Rtl)
    }

    @Test
    fun fullShellEnglish() = shot("shell_en", LayoutDirection.Ltr, "midnight") {
        Shell("midnight", LayoutDirection.Ltr)
    }
}
