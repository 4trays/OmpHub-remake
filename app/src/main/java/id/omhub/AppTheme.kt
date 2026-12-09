package id.omphub

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

object AppTheme {
    private val Base = Color(0xFF0B0D0F)
    private const val PREF = "omphub_theme"

    class Preset(val name: String, val colors: List<Color>)

    val presets = listOf(
        Preset("Bawaan", listOf(Color(0xFF20C7D9), Color(0xFF9B70F5), Color(0xFF35D49A))),
        Preset("Senja", listOf(Color(0xFFFF7E5F), Color(0xFFFEB47B), Color(0xFFB06AB3))),
        Preset("Samudra", listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF5B5BFF))),
        Preset("Hutan", listOf(Color(0xFF11998E), Color(0xFF38EF7D), Color(0xFFB2FF59))),
        Preset("Neon", listOf(Color(0xFFFF2E93), Color(0xFF7B2FF7), Color(0xFF00E5FF), Color(0xFFFFE600))),
        Preset("Aurora", listOf(Color(0xFF00F5A0), Color(0xFF00D9F5), Color(0xFF7F5AF0), Color(0xFFFF6AC1)))
    )

    val colors = mutableStateOf(presets[0].colors)
    val intensity = mutableFloatStateOf(0.22f)
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        sp.getString("colors", null)?.let { s ->
            val parsed = s.split(',').mapNotNull { parseHex(it) }
            if (parsed.size in 3..4) colors.value = parsed
        }
        intensity.floatValue = sp.getFloat("intensity", 0.22f).coerceIn(0.05f, 0.6f)
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("colors", colors.value.joinToString(",") { toHex(it) })
            .putFloat("intensity", intensity.floatValue)
            .apply()
    }

    fun toHex(c: Color): String = String.format("%06X", c.toArgb() and 0xFFFFFF)

    fun parseHex(s: String): Color? {
        val t = s.trim().removePrefix("#")
        if (t.length != 6) return null
        val v = t.toLongOrNull(16) ?: return null
        return Color(0xFF000000L or v)
    }

    fun accent(i: Int): Color = colors.value.getOrElse(i) { colors.value.last() }

    private fun onColor(c: Color): Color = if (c.luminance() > 0.45f) Color(0xFF061316) else Color.White

    fun scheme(): ColorScheme {
        val c1 = accent(0)
        val c2 = accent(1)
        val c3 = accent(2)
        val panel = Color(0xFF15181C)
        return darkColorScheme(
            primary = c1, onPrimary = onColor(c1),
            secondary = c2, onSecondary = onColor(c2),
            tertiary = c3, onTertiary = onColor(c3),
            primaryContainer = lerp(panel, c1, 0.30f), onPrimaryContainer = Color(0xFFE8EDF2),
            secondaryContainer = lerp(panel, c2, 0.30f), onSecondaryContainer = Color(0xFFE8EDF2),
            tertiaryContainer = lerp(panel, c3, 0.30f), onTertiaryContainer = Color(0xFFE8EDF2),
            background = Base,
            surface = panel,
            surfaceVariant = Color(0xFF1D2228),
            onSurface = Color(0xFFE8EDF2),
            onSurfaceVariant = Color(0xFF929BA6),
            outline = Color(0xFF343B44)
        )
    }

    fun backgroundBrush(): Brush {
        val k = intensity.floatValue
        return Brush.verticalGradient(colors.value.map { lerp(Base, it, k) })
    }
}

@Composable
fun AppLogo(modifier: Modifier = Modifier, pulse: Boolean = false) {
    val s = if (pulse) {
        val t = rememberInfiniteTransition(label = "logo")
        t.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "logoScale"
        ).value
    } else 1f
    Image(
        painter = painterResource(R.drawable.app_logo),
        contentDescription = "Logo OmpHub",
        modifier = modifier.scale(s)
    )
}

object AppToast {
    val message = mutableStateOf<String?>(null)
    val seq = mutableIntStateOf(0)
    @Volatile var hostActive = false

    fun show(ctx: Context, msg: String) {
        if (hostActive) {
            message.value = msg
            seq.intValue++
        } else {
            val app = ctx.applicationContext
            Handler(Looper.getMainLooper()).post { Toast.makeText(app, msg, Toast.LENGTH_LONG).show() }
        }
    }
}

@Composable
fun AppToastHost(modifier: Modifier = Modifier) {
    val msg by AppToast.message
    val seq = AppToast.seq.intValue
    LaunchedEffect(seq) {
        if (AppToast.message.value != null) {
            delay(2600)
            AppToast.message.value = null
        }
    }
    val m = msg
    if (m != null) {
        Surface(
            modifier = modifier.padding(horizontal = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xF2171B20),
            contentColor = Color.White,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AppLogo(Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text(m, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
