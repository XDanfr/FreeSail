package app.freesail.tv

import app.freesail.tv.ui.CardShape
import app.freesail.tv.ui.FocusBorder
import app.freesail.tv.ui.FsType
import app.freesail.tv.ui.Hairline
import app.freesail.tv.ui.Sizing
import app.freesail.tv.ui.fs
import app.freesail.tv.ui.px
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The sizing scale (roadmap PR 13, docs/decisions/0007-sizing.md). */
class SizingTest {
    @After fun reset() = Sizing.update(960, 540)

    @Test fun standardTvsKeepTheOldScale() {
        assertEquals(0.75f, Sizing.scaleFor(960, 540), 0f) // exactly as before
        assertEquals(0.75f, Sizing.STANDARD, 0f)
    }

    @Test fun scaleFollowsTheScreen() {
        assertEquals(1.0f, Sizing.scaleFor(1280, 720), 0f)
        assertEquals(1.5f, Sizing.scaleFor(1920, 1080), 0f)
        // A wider or taller screen: the design fits, with extra margin.
        assertEquals(0.75f, Sizing.scaleFor(1280, 540), 0f)
        assertEquals(0.75f, Sizing.scaleFor(960, 900), 0f)
        // Limits, and an unknown size.
        assertEquals(1.6f, Sizing.scaleFor(3840, 2160), 0f)
        assertEquals(0.6f, Sizing.scaleFor(640, 360), 0f)
        assertEquals(0.75f, Sizing.scaleFor(0, 0), 0f)
    }

    @Test fun sizesUseTheCurrentScale() {
        Sizing.update(960, 540)
        assertEquals(15.dp, 20.px)
        assertEquals(15.sp, 20.fs)
        assertEquals(1.dp, Hairline)
        assertEquals(2.dp, FocusBorder)
        Sizing.update(1280, 720)
        assertEquals(20.dp, 20.px)
        assertEquals(20.sp, 20.fs)
        assertEquals(1.dp * (4f / 3), Hairline)
    }

    /**
     * The ordering problem from the roadmap: a size kept in a top-level or object
     * `val` is worked out once, when the class loads. These are read here after
     * the scale changes, so they must be getters.
     */
    @Test fun sharedSizesAreNotFixedAtClassLoad() {
        Sizing.update(960, 540)
        val density = Density(1f)
        val small = CardShape.topStart.toPx(Size(1000f, 1000f), density)
        assertEquals(34f * 0.75f, FsType.Title.fontSize.value, 0.001f)
        Sizing.update(1280, 720)
        assertEquals(24f, CardShape.topStart.toPx(Size(1000f, 1000f), density), 0.001f)
        assertEquals(18f, small, 0.001f)
        assertEquals(34f, FsType.Title.fontSize.value, 0.001f)
        assertEquals(17f * 1.5f, FsType.Body.lineHeight.value, 0.001f)
    }

    /** One unit: no raw dp sizes in the UI code, and no sizes kept in a `val` at the top of a file or object. */
    @Test fun noRawDpOrFixedSizes() {
        val src = File("src/main/java/app/freesail/tv")
        assertTrue("run from the app module", src.isDirectory)
        val rawDp = Regex("""\b\d+(\.\d+)?f?\.dp\b|import androidx\.compose\.ui\.unit\.dp\b""")
        val problems = src.walk().filter { it.extension == "kt" }.flatMap { f ->
            val lines = f.readLines()
            fixedSizeLines(lines).map { i -> "${f.name}:${i + 1}: size kept in a val: ${lines[i].trim()}" } +
                lines.withIndex().filter { (_, line) -> f.name != "Theme.kt" && rawDp.containsMatchIn(line) }
                    .map { (i, line) -> "${f.name}:${i + 1}: raw dp: ${line.trim()}" }
        }.toList()
        assertEquals("", problems.joinToString("\n"))
    }

    /** 10-foot readability floor: no UI text literal below 16 design px (12sp at Sizing.STANDARD = 0.75f). */
    @Test fun noTextBelow12spFloor() {
        val uiDir = File("src/main/java/app/freesail/tv/ui")
        assertTrue("run from the app module", uiDir.isDirectory)
        val problems = uiDir.walk().filter { it.extension == "kt" }.flatMap { f ->
            val lines = f.readLines()
            subFloorTextLines(lines).map { i ->
                "${f.name}:${i + 1}: text below ${FsType.MIN_SIZE_PX}px (12sp floor): ${lines[i].trim()}"
            }
        }.toList()
        assertEquals("", problems.joinToString("\n"))
    }

    @Test fun subFloorTextCheckCatchesViolations() {
        val lines = """
            Text("ok", style = inter(16, 600))
            Text("ok", style = grotesk(24))
            Text("ok", style = FsType.Small)
            fun Btn(sizePx: Int = 16) {}
            Text("bad", style = inter(15, 600))
            Text("bad", style = grotesk(14))
            Btn(sizePx = 13)
            fun Compact(sizePx: Int = if (compact) 14 else 16) {}
            val bad = 12.fs
            // inter(11) in comment is ignored
        """.trimIndent().lines()
        assertEquals(listOf(4, 5, 6, 7, 8), subFloorTextLines(lines))
    }

    @Test fun fixedSizeCheckSeesObjectsNotFunctions() {
        val lines = """
            val Shape = RoundedCornerShape(22.px)
            val Ok get() = RoundedCornerShape(22.px)
            object Tokens {
                val Pad = 20.px
                val Fine get() = 20.px
            }
            @Composable
            fun Thing() {
                val local = 20.px
            }
            class Holder {
                val kept = inter(15)
            }
        """.trimIndent().lines()
        assertEquals(listOf(0, 3, 11), fixedSizeLines(lines))
    }

    /**
     * Indexes of lines that keep a size in a `val` worked out once: at the top of a
     * file, or directly in an object or class body. Locals inside functions are fine.
     */
    private fun fixedSizeLines(lines: List<String>): List<Int> {
        val sized = Regex("""^(\s*)(private |internal )?val \w+(\s*:\s*[\w.]+)?\s*=\s*.*(\.px\b|\.fs\b|grotesk\(|inter\(|FsType\.)""")
        val typeStart = Regex("""^(private |internal )?(data |enum )?(object|class) """)
        var inType = false
        return lines.withIndex().filter { (_, line) ->
            if (!line.startsWith(" ") && line.isNotBlank()) {
                if (typeStart.containsMatchIn(line)) inType = true
                else if (line.startsWith("}")) Unit
                else if (!line.startsWith("@") && !line.startsWith("//") && !line.startsWith("/*") && !line.startsWith(" *")) inType = false
            }
            val m = sized.find(line) ?: return@filter false
            val indent = m.groupValues[1].length
            indent == 0 || (indent == 4 && inType)
        }.map { it.index }
    }

    /**
     * Indexes of lines that pass an integer literal below [FsType.MIN_SIZE_PX] (16 design px)
     * to `inter()`, `grotesk()`, `sizePx` / `textSizePx`, or `.fs`.
     */
    private fun subFloorTextLines(lines: List<String>): List<Int> {
        val fnCall = Regex("""\b(?:inter|grotesk)\s*\(\s*(\d+)\b""")
        val fsLiteral = Regex("""\b(\d+)\.fs\b""")
        val sizePxAssign = Regex("""\b(?:textSizePx|sizePx)\s*(?::\s*Int\s*)?=\s*((?:\([^)\n]*\)|[^\n,)])+)""")
        val intLiteral = Regex("""\b(\d+)\b""")
        return lines.withIndex().filter { (_, rawLine) ->
            val line = rawLine.substringBefore("//")
            val badFn = fnCall.findAll(line).any { it.groupValues[1].toInt() < FsType.MIN_SIZE_PX }
            val badFs = fsLiteral.findAll(line).any { it.groupValues[1].toInt() < FsType.MIN_SIZE_PX }
            val badSizePx = sizePxAssign.findAll(line).any { m ->
                intLiteral.findAll(m.groupValues[1]).any { it.groupValues[1].toInt() < FsType.MIN_SIZE_PX }
            }
            badFn || badFs || badSizePx
        }.map { it.index }
    }
}
