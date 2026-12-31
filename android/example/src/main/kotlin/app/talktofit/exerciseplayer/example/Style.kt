package app.talktofit.exerciseplayer.example

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Premium palette. Dark by default, light on toggle; every colour is state so
// the whole app recolours smoothly when the theme flips.
var Page by mutableStateOf(Color(0xff0b0f14))
var Panel by mutableStateOf(Color(0xff151c24))
var PanelSoft by mutableStateOf(Color(0xff1c2530))
var Ink by mutableStateOf(Color(0xfff2f5f7))
var Quiet by mutableStateOf(Color(0xff93a1b0))
var Line by mutableStateOf(Color(0xff26313d))
var Accent by mutableStateOf(Color(0xffef4444))
var Good by mutableStateOf(Color(0xff22c55e))
var RestBlue by mutableStateOf(Color(0xff38bdf8))
var Brand by mutableStateOf(Color(0xffa3e635))

fun setDarkTheme(dark: Boolean) {
    if (dark) {
        Page = Color(0xff0b0f14); Panel = Color(0xff151c24); PanelSoft = Color(0xff1c2530)
        Ink = Color(0xfff2f5f7); Quiet = Color(0xff93a1b0); Line = Color(0xff26313d)
        Accent = Color(0xffef4444); Good = Color(0xff22c55e); RestBlue = Color(0xff38bdf8)
        Brand = Color(0xffa3e635)
    } else {
        Page = Color(0xfff4f6f8); Panel = Color.White; PanelSoft = Color(0xffe9eef3)
        Ink = Color(0xff17202b); Quiet = Color(0xff5c6876); Line = Color(0xffdde3ea)
        Accent = Color(0xffd8382c); Good = Color(0xff0a7d47); RestBlue = Color(0xff0284c7)
        Brand = Color(0xff65a30d)
    }
}

/** Accent colour choices: name to (dark theme, light theme). */
val Accents: Map<String, Pair<Color, Color>> = linkedMapOf(
    "Lime" to (Color(0xffa3e635) to Color(0xff65a30d)),
    "Red" to (Color(0xfff87171) to Color(0xffdc2626)),
    "Blue" to (Color(0xff38bdf8) to Color(0xff0284c7)),
    "Gold" to (Color(0xfffbbf24) to Color(0xffd97706)),
    "Purple" to (Color(0xffc084fc) to Color(0xff9333ea)),
    "Pink" to (Color(0xfff472b6) to Color(0xffdb2777)),
)

fun setAccent(name: String, dark: Boolean) {
    val pair = Accents[name] ?: Accents.getValue("Lime")
    Brand = if (dark) pair.first else pair.second
}

val Body: TextStyle get() = TextStyle(Ink, 16.sp)
val Rounded = RoundedCornerShape(16.dp)
val CardShape = RoundedCornerShape(22.dp)

/** Lime-to-teal brand gradient for headers and highlights. */
val BrandBrush: Brush get() = Brush.linearGradient(listOf(Brand, Color(0xff14b8a6)))

/** A pill-shaped surface with a thin line around it. */
fun Modifier.panel(fill: Color = Panel, line: Color = Line) =
    clip(CircleShape).background(fill).border(1.dp, line, CircleShape)

/** Soft premium card surface. */
fun Modifier.card(fill: Color = Panel) =
    shadow(10.dp, CardShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
        .clip(CardShape).background(fill).border(1.dp, Line.copy(alpha = 0.6f), CardShape)

/** Clickable with a gentle press-shrink, no ripple. */
@Composable
fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    return this.scale(if (pressed) 0.97f else 1f)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
}

@Composable
fun Pill(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Ink,
    label: String = text,
    onClick: () -> Unit,
) {
    val fill by animateColorAsState(if (active) color else Panel)
    val textColor by animateColorAsState(
        when {
            !active -> Ink
            color == Ink -> Page
            else -> Color.White
        }
    )
    Box(
        modifier.panel(fill, if (active) fill else Line).selectable(active, onClick = onClick)
            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp).padding(horizontal = 15.dp)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Text(text, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Big screen title with a small brand-gradient underline. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column {
        Text(title, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth(0.14f)
                .clip(CircleShape).background(BrandBrush).padding(vertical = 2.dp)
        )
        if (subtitle != null) {
            Text(subtitle, Modifier.padding(top = 8.dp), color = Quiet, fontSize = 13.sp)
        }
    }
}
