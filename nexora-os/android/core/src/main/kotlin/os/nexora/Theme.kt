package os.nexora

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import os.nexora.core.R

/** Langage visuel NEXORA : noir profond, bleu nuit, bleu électrique, verre et lumière. */
object Nx {
    val Black = Color(0xFF02040D); val Night = Color(0xFF0A1440); val Card = Color(0xFF0D1430)
    val Electric = Color(0xFF1F5BFF); val Sky = Color(0xFF8FC2FF); val Soft = Color(0xFFB4C4EA); val Red = Color(0xFFFF8A9A)
    @OptIn(ExperimentalTextApi::class)
    val Font = FontFamily(listOf(200, 300, 400, 500, 600, 700).map { Font(R.font.geist, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
    val Accent = Brush.linearGradient(listOf(Color(0xFF5B95FF), Color(0xFF1543E0)))
    fun <T> spring() = spring<T>(dampingRatio = .82f, stiffness = 320f)
}

/** Verre : reflet en haut, fond translucide, liseré lumineux. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(32.dp), on: Boolean = false) = this
    .clip(shape)
    .background(if (on) Nx.Accent else Brush.linearGradient(listOf(Color(0x47AACDFF), Color(0x243C64DC), Color(0x7303081E))))
    .border(1.dp, Brush.verticalGradient(listOf(Color(0x70FFFFFF), Color(0x1F96BEFF))), shape)

/** Appui : l'élément s'enfonce puis rebondit. */
@OptIn(ExperimentalFoundationApi::class)
@Composable fun Modifier.press(label: String? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) .93f else 1f, spring(.45f, 500f), label = "appui")
    return graphicsLayer { scaleX = s; scaleY = s }.combinedClickable(src, null, onClickLabel = label, role = Role.Button, onLongClick = onLong, onClick = onClick)
}

@Composable fun T(text: String, size: Int = 16, weight: Int = 500, color: Color = Color.White, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, lines: Int = Int.MAX_VALUE, spacing: Double = -.01) =
    BasicText(text, modifier, TextStyle(color, size.sp, FontWeight(weight), fontFamily = Nx.Font, letterSpacing = spacing.em, textAlign = align, lineHeight = (size * 1.28).sp), overflow = TextOverflow.Ellipsis, maxLines = lines)

@Composable fun Glyph(d: String, size: Dp = 24.dp, color: Color = Color.White, modifier: Modifier = Modifier) {
    val path = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(modifier.size(size)) { scale(this.size.width / 24f, Offset.Zero) { drawPath(path, color, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
}
object Ic {
    const val SEARCH = "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14M16.5 16.500 21 21"; const val SUN = "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.400 1.400M17.600 17.600 19 19M5 19l1.400-1.400M17.600 6.400 19 5"
    const val VOL = "M4 9.500v5h3.500L12 18V6L7.500 9.500zM15.500 9a4.500 4.500 0 0 1 0 6M18 6.500a8 8 0 0 1 0 11"; const val TORCH = "M8 3h8v4l-2 3v11h-4V10L8 7zM8 7h8M12 13v2"
    const val WIFI = "M3 9.500a13 13 0 0 1 18 0M6 13a8.500 8.500 0 0 1 12 0M9 16.300a4.300 4.300 0 0 1 6 0M12 19.500v.01"; const val BT = "M7 7.500 17 16.500 12 21V3l5 4.500L7 16.500"
    const val MOON = "M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"; const val GEAR = "M4 7h9M18 7h2M15.500 4.500a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5M4 17h2M11 17h9M8.500 14.500a2.500 2.500 0 1 0 0 5a2.500 2.500 0 1 0 0-5"
    const val MIC = "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21"; const val CLOSE = "M6 6l12 12M18 6 6 18"; const val PLUS = "M12 5v14M5 12h14"
    const val BACK = "M15 5l-7 7 7 7"; const val NEXT = "M9 5l7 7-7 7"; const val PHONE = "M9 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM11 18h2"; const val DOWN = "M12 4v11M7 11l5 5 5-5M5 20h14"
    const val TRASH = "M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13"; const val FILE = "M7 3h7l4 4v14H7zM14 3v4h4"; const val DATA = "M8 20V5M5 8l3-3 3 3M16 4v15M13 16l3 3 3-3"
}

/** Bouton texte. */
@Composable fun Pill(text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) =
    Box(modifier.heightIn(min = 50.dp).alpha(if (enabled) 1f else .5f).press { if (enabled) onClick() }.glass(CircleShape, primary).padding(horizontal = 22.dp, vertical = 13.dp), Alignment.Center) { T(text, 16, 600, align = TextAlign.Center) }

@Composable fun Field(value: String, hint: String, modifier: Modifier = Modifier, secret: Boolean = false, type: KeyboardType = KeyboardType.Text, action: ImeAction = ImeAction.Next, onDone: () -> Unit = {}, onChange: (String) -> Unit) =
    BasicTextField(value, onChange, modifier.semantics { contentDescription = hint }, singleLine = true, cursorBrush = SolidColor(Nx.Sky), textStyle = TextStyle(Color.White, 17.sp, FontWeight(500), fontFamily = Nx.Font),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None, keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else type, imeAction = action),
        keyboardActions = KeyboardActions(onDone = { onDone() }, onSearch = { onDone() }, onSend = { onDone() })) { inner ->
        Box(Modifier.fillMaxWidth().height(56.dp).glass(CircleShape).padding(horizontal = 22.dp), Alignment.CenterStart) { if (value.isEmpty()) T(hint, 17, 450, Nx.Soft); inner() }
    }

@Composable fun Switch(on: Boolean, label: String, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (on) 1f else 0f, spring(.6f, 500f), label = "inter")
    Box(modifier.size(54.dp, 32.dp).clip(CircleShape).background(lerp(Color(0xFF3C496F), Nx.Electric, x.coerceIn(0f, 1f))).toggle(on, label, onChange)) { Box(Modifier.offset((3 + 22 * x).dp, 3.dp).size(26.dp).background(Color.White, CircleShape)) }
}
private fun Modifier.toggle(on: Boolean, label: String, f: (Boolean) -> Unit) = semantics { contentDescription = label; toggleableState = androidx.compose.ui.state.ToggleableState(on) }.clickable(role = Role.Switch) { f(!on) }

/** Écran d'app : grand titre et liste défilante. */
@Composable fun Screen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().background(Nx.Black).background(Brush.radialGradient(listOf(Color(0x7312309A), Color.Transparent), Offset(900f, 0f), 1100f)).verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 18.dp)) {
        Box(Modifier.padding(top = 6.dp).size(48.dp).press("Retour", onClick = onBack).semantics { contentDescription = "Retour" }, Alignment.CenterStart) { Glyph(Ic.BACK, 26.dp) }
        T(title, 42, 600, modifier = Modifier.padding(top = 14.dp, bottom = 18.dp).semantics { heading() }, spacing = -.05); content(); Spacer(Modifier.height(30.dp))
    }
@Composable fun Group(title: String?, content: @Composable ColumnScope.() -> Unit) {
    if (title != null) T(title, 15, 500, Nx.Soft, Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Nx.Card).border(1.dp, Color(0x1F82AAFF), RoundedCornerShape(28.dp)), content = content)
}
@Composable fun Item(title: String, sub: String? = null, onClick: (() -> Unit)? = null, end: @Composable () -> Unit = { if (onClick != null) Glyph(Ic.NEXT, 20.dp, Nx.Soft) }) =
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { T(title, 17, 550); if (sub != null) T(sub, 14, 450, Nx.Soft) }; end()
    }

/** L'orbe, signature de NEXORA AI. */
@Composable fun Orb(size: Dp, energy: Float = 0f, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "orbe").animateFloat(0f, 360f, infiniteRepeatable(tween(if (energy > .5f) 2200 else 7000, easing = LinearEasing)), label = "tour")
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2; val c = center
        drawCircle(Brush.radialGradient(listOf(Color(0x992F74FF), Color.Transparent), c, r * 1.5f), r * 1.5f)
        val ball = Path().apply { addOval(Rect(c, r)) }
        clipPath(ball) {
            drawCircle(Brush.radialGradient(listOf(Color(0xFF2F74FF), Color(0xFF0A2AA8), Color(0xFF030A30)), Offset(c.x, c.y + r), r * 2.1f), r)
            rotate(t) { val o = Offset(c.x - r * .35f, c.y - r * .4f); drawCircle(Brush.radialGradient(listOf(Color(0xFF9FF3FF), Color(0xCC3FB4FF), Color.Transparent), o, r * 1.1f), r * 1.1f, o) }
            rotate(-t * 1.0f) { val o = Offset(c.x + r * .45f, c.y + r * .35f); drawCircle(Brush.radialGradient(listOf(Color.White, Color(0x99A9D4FF), Color.Transparent), o, r * .8f), r * .8f, o) }
            drawOval(Brush.verticalGradient(listOf(Color(0xB0FFFFFF), Color.Transparent), c.y - r, c.y - r * .3f), Offset(c.x - r * .6f, c.y - r * .96f), Size(r * 1.2f, r * .65f))
        }
        drawCircle(Color(0x66BFE0FF), r - .5.dp.toPx(), style = Stroke(1.dp.toPx()))
    }
}
