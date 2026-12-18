package app.freesail.tv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import app.freesail.tv.ui.px

/** Shapes from the radius scale (FsRadius). Getters: see Tokens.kt. */
object FsShapes {
    val Small get() = RoundedCornerShape(FsRadius.SMALL.px)
    val Medium get() = RoundedCornerShape(FsRadius.MEDIUM.px)
    val Card get() = RoundedCornerShape(FsRadius.CARD.px)
    val Large get() = RoundedCornerShape(FsRadius.LARGE.px)
    val Button get() = RoundedCornerShape(FsRadius.BUTTON.px)
    /** Fully rounded ends (pills, chips, the top bar). Not a size, so not a getter. */
    val Pill = RoundedCornerShape(50)
}
