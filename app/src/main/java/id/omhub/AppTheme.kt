package id.omphub

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

enum class ThemeMode { PICTURE, CUSTOM }

object AppTheme {
    private val Base = Color(0xFF0B0D0F)
    private const val PREF = "omphub_theme"
    private const val IMAGE_FILE = "theme_bg.jpg"

    class Preset(val name: String, val colors: List<Color>)

    private val defaultColors = listOf(
        Color(0xFF20C7D9),
        Color(0xFF9B70F5),
        Color(0xFF35D49A),
        Color(0xFFF5B544)
    )

    val presets = listOf(
        Preset("Senja", listOf(Color(0xFFFF7E5F), Color(0xFFFEB47B), Color(0xFFB06AB3))),
        Preset("Samudra", listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF5B5BFF))),
        Preset("Hutan", listOf(Color(0xFF11998E), Color(0xFF38EF7D), Color(0xFFB2FF59))),
        Preset("Neon", listOf(Color(0xFFFF2E93), Color(0xFF7B2FF7), Color(0xFF00E5FF), Color(0xFFFFE600))),
        Preset("Aurora", listOf(Color(0xFF00F5A0), Color(0xFF00D9F5), Color(0xFF7F5AF0), Color(0xFFFF6AC1)))
    )

    val mode = mutableStateOf(ThemeMode.PICTURE)
    val gradientOn = mutableStateOf(true)
    val solid = mutableStateOf(defaultColors[0])
    val customColors = mutableStateOf(presets.last().colors)
    val angle = mutableFloatStateOf(90f)
    val intensity = mutableFloatStateOf(0.22f)
    val dim = mutableFloatStateOf(0.45f)
    val bgImage = mutableStateOf<ImageBitmap?>(null)
    private var loaded = false

    fun colors(): List<Color> = when {
        mode.value != ThemeMode.CUSTOM -> defaultColors
        gradientOn.value -> customColors.value
        else -> listOf(solid.value)
    }

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        mode.value = if (sp.getString("mode", null) == "CUSTOM") ThemeMode.CUSTOM else ThemeMode.PICTURE
        gradientOn.value = sp.getBoolean("gradient", true)
        sp.getString("solid", null)?.let { parseHex(it) }?.let { solid.value = it }
        sp.getString("custom", null)?.let { s ->
            val parsed = s.split(',').mapNotNull { parseHex(it) }
            if (parsed.size in 2..6) customColors.value = parsed
        }
        angle.floatValue = sp.getFloat("angle", 90f).coerceIn(0f, 360f)
        intensity.floatValue = sp.getFloat("intensity", 0.22f).coerceIn(0.05f, 0.6f)
        dim.floatValue = sp.getFloat("dim", 0.45f).coerceIn(0f, 0.85f)
        if (sp.getBoolean("image", false)) {
            val f = File(ctx.filesDir, IMAGE_FILE)
            if (f.exists()) bgImage.value = runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("mode", mode.value.name)
            .putString("custom", customColors.value.joinToString(",") { toHex(it) })
            .putBoolean("gradient", gradientOn.value)
            .putString("solid", toHex(solid.value))
            .putFloat("angle", angle.floatValue)
            .putFloat("intensity", intensity.floatValue)
            .putFloat("dim", dim.floatValue)
            .putBoolean("image", bgImage.value != null)
            .apply()
    }

    fun setImage(ctx: Context, uri: Uri): Boolean {
        return try {
            val cr = ctx.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 2000) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
            val orientation = cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) {
                val m = Matrix().apply { postRotate(degrees) }
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
            FileOutputStream(File(ctx.filesDir, IMAGE_FILE)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bgImage.value = bmp.asImageBitmap()
            save(ctx)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun clearImage(ctx: Context) {
        bgImage.value = null
        File(ctx.filesDir, IMAGE_FILE).delete()
        save(ctx)
    }

    fun resetAll(ctx: Context) {
        mode.value = ThemeMode.PICTURE
        gradientOn.value = true
        solid.value = defaultColors[0]
        customColors.value = presets.last().colors
        angle.floatValue = 90f
        intensity.floatValue = 0.22f
        dim.floatValue = 0.45f
        clearImage(ctx)
    }

    fun toHex(c: Color): String = String.format("%06X", c.toArgb() and 0xFFFFFF)

    fun parseHex(s: String): Color? {
        val t = s.trim().removePrefix("#")
        if (t.length != 6) return null
        val v = t.toLongOrNull(16) ?: return null
        return Color(0xFF000000L or v)
    }

    fun accent(i: Int): Color {
        val list = colors()
        return list.getOrElse(i) { list.last() }
    }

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

    fun brush(size: Size): Brush {
        if (mode.value != ThemeMode.CUSTOM || size.width <= 0f || size.height <= 0f) return SolidColor(Base)
        val k = intensity.floatValue
        if (!gradientOn.value) return SolidColor(lerp(Base, solid.value, k))
        val list = colors().map { lerp(Base, it, k) }
        val a = angle.floatValue
        val r = Math.toRadians(a.toDouble())
        val dx = cos(r).toFloat()
        val dy = sin(r).toFloat()
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        return Brush.linearGradient(
            colors = list,
            start = Offset(cx - dx * half, cy - dy * half),
            end = Offset(cx + dx * half, cy + dy * half)
        )
    }
}

@Composable
fun ThemeBackdrop(modifier: Modifier = Modifier) {
    val img = AppTheme.bgImage.value
    Box(modifier) {
        if (img != null && AppTheme.mode.value == ThemeMode.PICTURE) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = AppTheme.dim.floatValue)))
        } else {
            Box(Modifier.matchParentSize().drawBehind { drawRect(AppTheme.brush(size)) })
        }
    }
}

@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.app_logo),
        contentDescription = "Logo OmpHub",
        modifier = modifier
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
