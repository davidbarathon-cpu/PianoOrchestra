package com.pianoorchestra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.R

/** Les trois ambiances : Bermet choisit la sienne dans les réglages. */
enum class Ambiance(
    val key: String,
    val bg: List<Color>,
    val glow1: Color, val glow2: Color, val glow3: Color,
    val accent: Color, val accentLight: Color, val accentDeep: Color,
) {
    NUIT("nuit", listOf(Color(0xFF0B0D1E), Color(0xFF141632), Color(0xFF1E1630)),
        Color(0xFF6E54FF), Color(0xFFE8B86D), Color(0xFF5ED3C3),
        Color(0xFFE8B86D), Color(0xFFF3CC86), Color(0xFFD59A45)),
    AURORE("aurore", listOf(Color(0xFF150B22), Color(0xFF22113A), Color(0xFF2A1026)),
        Color(0xFFFF6FA5), Color(0xFF8A6BFF), Color(0xFFFFBE78),
        Color(0xFFF6A9C6), Color(0xFFFFC6DB), Color(0xFFE2789F)),
    OCEAN("ocean", listOf(Color(0xFF04121A), Color(0xFF0A2230), Color(0xFF0B1A2C)),
        Color(0xFF2EC4B6), Color(0xFF3A7BFF), Color(0xFFB4F0FF),
        Color(0xFF7FE3D6), Color(0xFFB2F2E9), Color(0xFF3DB8A8));

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: NUIT
    }
}

/**
 * Les trois décors de l'application, au choix dans les réglages :
 * - LAQUE : le noir laqué d'un piano à queue, l'or et l'ivoire ; le menu est un clavier ;
 * - PLATEAU : la scène d'un orchestre, velours bordeaux, cuivre et projecteur ; le menu est l'orchestre assis en demi-cercle ;
 * - AURORE : le verre coloré et vivant, avec ses trois ambiances (nuit, aurore, océan).
 */
enum class Decor(val key: String) {
    LAQUE("laque"), PLATEAU("plateau"), AURORE("aurore");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: LAQUE
    }
}

object Po {
    /** Le décor et l'ambiance en cours ; les changer redessine toute l'application. */
    var decor by mutableStateOf(Decor.LAQUE)
    var ambiance by mutableStateOf(Ambiance.NUIT)

    private fun pick(laque: Color, plateau: Color, aurore: Color) = when (decor) {
        Decor.LAQUE -> laque; Decor.PLATEAU -> plateau; Decor.AURORE -> aurore
    }

    /** L'encre sombre (texte sur les boutons dorés, fond de base). */
    val Night: Color get() = pick(Color(0xFF0A0C15), Color(0xFF1E0A10), Color(0xFF0B0D1E))
    val NightHigh: Color get() = pick(Color(0xFF161A28), Color(0xFF3A0F1E), Color(0xFF141632))
    /** Les surfaces : laque, velours ou verre. */
    val Card: Color get() = pick(Color.White.copy(alpha = 0.05f), Color(0xFF5A1A2E).copy(alpha = 0.35f), Color.White.copy(alpha = 0.07f))
    val CardHigh: Color get() = pick(Color.White.copy(alpha = 0.10f), Color(0xFF7A2A3A).copy(alpha = 0.55f), Color.White.copy(alpha = 0.13f))
    val Stroke: Color get() = pick(Color(0xFFD9B77E).copy(alpha = 0.28f), Color(0xFFD2A35B).copy(alpha = 0.32f), Color.White.copy(alpha = 0.16f))
    /** Surface opaque (fenêtres, menus) pour rester lisible par-dessus tout. */
    val Solid: Color get() = pick(Color(0xFF161A28), Color(0xFF3A0F1E), Color(0xFF1A1A36))
    /** L'accent : or (laque), cuivre (plateau), ou celui de l'ambiance (aurore). */
    val Gold: Color get() = pick(Color(0xFFD9B77E), Color(0xFFD9AA60), ambiance.accent)
    val GoldSoft: Color get() = pick(Color(0xFFF0D7A6), Color(0xFFF0C783), ambiance.accentLight)
    val Teal: Color get() = pick(Color(0xFF5FD3BC), Color(0xFF7FE0C4), Color(0xFF5ED3C3))
    val Text: Color get() = pick(Color(0xFFF4ECDD), Color(0xFFFFE7BF), Color(0xFFF5F2EA))
    val Muted: Color get() = pick(Color(0xFFB7AE9C), Color(0xFFD2B394), Color(0xFFB4B3CC))
    val Danger = Color(0xFFEF7A85)
    /** L'ivoire des touches (décor laque). */
    val Ivory = Color(0xFFF4ECDD)

    /** Dégradé brillant des boutons principaux. */
    val accentBrush: Brush get() = when (decor) {
        Decor.LAQUE -> Brush.linearGradient(listOf(Color(0xFFEBD09B), Color(0xFFB8925A)))
        Decor.PLATEAU -> Brush.linearGradient(listOf(Color(0xFFF6CF8E), Color(0xFFA8743A)))
        Decor.AURORE -> Brush.linearGradient(listOf(ambiance.accentLight, ambiance.accentDeep))
    }
    val tealBrush: Brush = Brush.linearGradient(listOf(Color(0xFF8FF0E3), Color(0xFF3DB8A8)))

    /** La police des titres : Cormorant (laque, plateau) ou Unbounded (aurore). */
    val Display: FontFamily get() = if (decor == Decor.AURORE) Unbounded else Cormorant
    /** Les titres en Cormorant sont plus petits à l'œil : on les grandit un peu. */
    val displayScale: Float get() = if (decor == Decor.AURORE) 0.86f else 1.18f
}

/** Police Jost : géométrique et élégante, en français comme en russe. */
val Jost = FontFamily(
    Font(R.font.jost_light, FontWeight.Light),
    Font(R.font.jost_regular, FontWeight.Normal),
    Font(R.font.jost_medium, FontWeight.Medium),
    Font(R.font.jost_semibold, FontWeight.SemiBold),
    Font(R.font.jost_bold, FontWeight.Bold),
)

/** Cormorant Garamond : l'élégance des partitions gravées, en français comme en russe. */
val Cormorant = FontFamily(
    Font(R.font.cormorant_medium, FontWeight.Medium),
    Font(R.font.cormorant_medium, FontWeight.Normal),
    Font(R.font.cormorant_semibold, FontWeight.SemiBold),
    Font(R.font.cormorant_semibold, FontWeight.Bold),
    Font(R.font.cormorant_italic, FontWeight.Medium, FontStyle.Italic),
    Font(R.font.cormorant_italic, FontWeight.Normal, FontStyle.Italic),
)

/** Unbounded : ronde et joyeuse, pour le décor aurore. */
val Unbounded = FontFamily(
    Font(R.font.unbounded_medium, FontWeight.Medium),
    Font(R.font.unbounded_medium, FontWeight.Normal),
    Font(R.font.unbounded_bold, FontWeight.SemiBold),
    Font(R.font.unbounded_bold, FontWeight.Bold),
)

private fun poTypography(): Typography {
    val t = Typography()
    fun TextStyle.j() = copy(fontFamily = Jost)
    return Typography(
        displayLarge = t.displayLarge.j(), displayMedium = t.displayMedium.j(), displaySmall = t.displaySmall.j(),
        headlineLarge = t.headlineLarge.j(), headlineMedium = t.headlineMedium.j(), headlineSmall = t.headlineSmall.j(),
        titleLarge = t.titleLarge.j(), titleMedium = t.titleMedium.j(), titleSmall = t.titleSmall.j(),
        bodyLarge = t.bodyLarge.j(), bodyMedium = t.bodyMedium.j(), bodySmall = t.bodySmall.j(),
        labelLarge = t.labelLarge.j(), labelMedium = t.labelMedium.j(), labelSmall = t.labelSmall.j(),
    )
}

/**
 * Les surfaces de l'application, selon le décor :
 * laque (panneau noir verni, filet d'or en haut), velours (bordeaux, liseré de cuivre) ou verre dépoli.
 */
fun Modifier.glass(shape: Shape = RoundedCornerShape(28.dp), strong: Boolean = false): Modifier = when (Po.decor) {
    Decor.LAQUE -> this.clip(shape)
        .background(Brush.verticalGradient(
            if (strong) listOf(Color(0xFF262B3D), Color(0xFF151927)) else listOf(Color(0xFF1B2030).copy(alpha = 0.94f), Color(0xFF0F121C).copy(alpha = 0.94f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFD9B77E).copy(alpha = if (strong) 0.65f else 0.42f), Color(0xFFD9B77E).copy(alpha = 0.06f))), shape)
    Decor.PLATEAU -> this.clip(shape)
        .background(Brush.verticalGradient(
            if (strong) listOf(Color(0xFF7A2638).copy(alpha = 0.85f), Color(0xFF4A1226).copy(alpha = 0.85f))
            else listOf(Color(0xFF5E1A2E).copy(alpha = 0.70f), Color(0xFF3A0D1C).copy(alpha = 0.70f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFD2A35B).copy(alpha = if (strong) 0.7f else 0.45f), Color(0xFFD2A35B).copy(alpha = 0.10f))), shape)
    Decor.AURORE -> this.clip(shape)
        .background(Brush.verticalGradient(
            if (strong) listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.09f))
            else listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.045f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.07f))), shape)
}

/** Le fond, selon le décor. */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    when (Po.decor) {
        Decor.LAQUE -> LacquerBackground(modifier)
        Decor.PLATEAU -> StageBackground(modifier)
        Decor.AURORE -> AuroraBackground(modifier)
    }
}

/** Laque : noir bleuté profond, un reflet en biais comme sur le couvercle d'un piano à queue, deux filets d'or courbes. */
@Composable
private fun LacquerBackground(modifier: Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height; val m = maxOf(w, h)
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0B0D17), Color(0xFF0A0C15), Color(0xFF0D1020))))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF1C2440).copy(alpha = 0.9f), Color.Transparent), center = Offset(w * 0.08f, h * 0.38f), radius = m * 0.55f),
            radius = m * 0.55f, center = Offset(w * 0.08f, h * 0.38f))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), center = Offset(w * 0.78f, h * 0.02f), radius = m * 0.38f),
            radius = m * 0.38f, center = Offset(w * 0.78f, h * 0.02f))
        // le reflet du vernis
        drawRect(Brush.linearGradient(
            0.0f to Color.Transparent, 0.40f to Color.Transparent, 0.47f to Color.White.copy(alpha = 0.045f), 0.52f to Color.Transparent,
            0.64f to Color.Transparent, 0.69f to Color.White.copy(alpha = 0.025f), 0.74f to Color.Transparent,
            start = Offset(0f, 0f), end = Offset(w, h)))
        // la courbe du couvercle, en filets d'or
        for ((dy, a) in listOf(0f to 0.42f, 34f to 0.2f)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.46f, h * 0.62f + dy)
                cubicTo(w * 0.55f, h * 0.30f + dy, w * 0.74f, h * 0.36f + dy, w * 0.80f, h * 0.20f + dy)
                cubicTo(w * 0.86f, h * 0.05f + dy, w * 0.94f, h * 0.01f + dy, w * 1.02f, -h * 0.02f + dy)
            }
            drawPath(path, Brush.linearGradient(listOf(Color(0xFFD9B77E).copy(alpha = 0f), Color(0xFFD9B77E).copy(alpha = a), Color(0xFFD9B77E).copy(alpha = 0.05f)),
                start = Offset(w * 0.46f, h * 0.6f), end = Offset(w, 0f)), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f))
        }
    }
}

/** Plateau : velours bordeaux, lueur chaude du parquet, et le faisceau du projecteur sur le pupitre du chef. */
@Composable
private fun StageBackground(modifier: Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height; val m = maxOf(w, h)
        drawRect(Brush.radialGradient(listOf(Color(0xFF3B0E20), Color(0xFF16060C)), center = Offset(w / 2, -h * 0.1f), radius = m * 0.95f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF6A2E1C).copy(alpha = 0.95f), Color(0xFF3A1410).copy(alpha = 0.5f), Color.Transparent),
            center = Offset(w / 2, h * 1.08f), radius = m * 0.6f), radius = m * 0.6f, center = Offset(w / 2, h * 1.08f))
        val beam = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.46f, 0f); lineTo(w * 0.54f, 0f); lineTo(w * 0.70f, h); lineTo(w * 0.30f, h); close()
        }
        drawPath(beam, Brush.verticalGradient(listOf(Color(0xFFFFE7BF).copy(alpha = 0.11f), Color(0xFFFFE7BF).copy(alpha = 0f)), endY = h * 0.85f))
    }
}

/** Aurore : dégradé de l'ambiance et grandes lumières douces. */
@Composable
private fun AuroraBackground(modifier: Modifier) {
    val a = Po.ambiance
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(a.bg, start = Offset(0f, 0f), end = Offset(size.width * 0.6f, size.height)))
        fun glow(c: Color, cx: Float, cy: Float, r: Float, alpha: Float) =
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = alpha), c.copy(alpha = 0f)), center = Offset(cx, cy), radius = r),
                radius = r, center = Offset(cx, cy))
        val m = maxOf(size.width, size.height)
        glow(a.glow1, size.width * 0.12f, size.height * 0.05f, m * 0.42f, 0.42f)
        glow(a.glow2, size.width * 0.92f, size.height * 1.0f, m * 0.40f, 0.34f)
        glow(a.glow3, size.width * 0.55f, size.height * 0.62f, m * 0.22f, 0.16f)
    }
}

@Composable
fun PoTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Po.Gold,
        onPrimary = Po.Night,
        secondary = Po.Teal,
        onSecondary = Po.Night,
        background = Po.Night,
        onBackground = Po.Text,
        surface = Po.Solid,
        onSurface = Po.Text,
        surfaceVariant = Po.CardHigh,
        onSurfaceVariant = Po.Muted,
        surfaceContainer = Po.Solid,
        surfaceContainerHigh = Po.Solid,
        outline = Po.Stroke,
        error = Po.Danger,
    )
    MaterialTheme(colorScheme = scheme, typography = remember { poTypography() }) {
        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyLarge) {
            Box(Modifier.fillMaxSize()) {
                AmbientBackground()
                content()
            }
        }
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(52.dp).glass(CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), tint = Po.Text, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(title, color = Po.Text, fontSize = (27 * Po.displayScale).sp, fontFamily = Po.Display,
            fontWeight = if (Po.decor == Decor.AURORE) FontWeight.Medium else FontWeight.SemiBold, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

/** Une grande carte en verre, facile à toucher même pendant qu'on joue. */
@Composable
fun BigCard(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier, accent: Color = Po.Gold, onClick: () -> Unit) {
    Column(
        modifier
            .glass(RoundedCornerShape(30.dp))
            .clickable(onClick = onClick)
            .padding(26.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            Modifier
                .size(66.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f))))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = accent, modifier = Modifier.size(34.dp)) }
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Po.Text, fontSize = (25 * Po.displayScale).sp, fontFamily = Po.Display,
                fontWeight = if (Po.decor == Decor.AURORE) FontWeight.Medium else FontWeight.SemiBold, lineHeight = (29 * Po.displayScale).sp)
            Text(subtitle, color = Po.Muted, fontSize = 16.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .glass(RoundedCornerShape(26.dp))
            .padding(22.dp)
    ) { content() }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    // laque et plateau : un titre gravé en Cormorant ; aurore : petites capitales espacées
    if (Po.decor == Decor.AURORE) Text(text.uppercase(), color = Po.Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.5.sp, modifier = modifier)
    else Text(text, color = Po.Gold, fontSize = 23.sp, fontFamily = Cormorant, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

/** Choix de la langue : français ou russe, toujours visible sur l'accueil. */
@Composable
fun LanguageToggle(current: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .glass(RoundedCornerShape(50))
            .padding(5.dp)
    ) {
        for ((code, label) in listOf("fr" to stringResource(R.string.lang_fr), "ru" to stringResource(R.string.lang_ru))) {
            val selected = current == code
            Text(
                label,
                color = if (selected) Po.Night else Po.Text,
                fontSize = 18.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Po.accentBrush else SolidColor(Color.Transparent))
                    .clickable { if (!selected) onChange(code) }
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            )
        }
    }
}

/** Petite pastille de verre cliquable (bas de l'accueil, raccourcis). */
@Composable
fun GlassPill(text: String, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .glass(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = Po.Text, modifier = Modifier.size(20.dp))
        Text(text, color = Po.Text, fontSize = 16.sp)
    }
}

/** Couleurs des « pochettes » des morceaux. */
val Covers = listOf(
    Color(0xFFF3CC86) to Color(0xFFC98B36),
    Color(0xFFB9A6FF) to Color(0xFF6E54FF),
    Color(0xFF8FF0E3) to Color(0xFF2E9C8F),
    Color(0xFFFFB3CF) to Color(0xFFD9578A),
    Color(0xFF9CC3FF) to Color(0xFF3A6BD9),
    Color(0xFFFFC59A) to Color(0xFFE0703A),
)

/** do3 (C4) en français, до (C4) en russe. */
fun noteLabel(note: Int, names: Array<String>, lang: String): String {
    val name = names[note % 12]
    val sci = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B")[note % 12] + (note / 12 - 1)
    return if (lang == "fr") "$name${note / 12 - 2} ($sci)" else "$name ($sci)"
}

/** Les écrans de l'application. */
enum class Screen { HOME, KEYBOARD, PLAYALONG, FREEPLAY, SETTINGS, CATALOG, EXCHANGE, COMPOSER, LESSONS, PROGRESS, WELCOME }
