package id.omphub

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

object AppearanceNav {
    val open = mutableStateOf(false)
}

private val angleOptions = listOf(
    "↓" to 90f, "↑" to 270f, "→" to 0f, "←" to 180f,
    "↘" to 45f, "↗" to 315f, "↙" to 135f, "↖" to 225f
)

private val quickColors = listOf(
    0xFFFF3B30, 0xFFFF9500, 0xFFFFD60A, 0xFF35D49A, 0xFF20C7D9,
    0xFF0A84FF, 0xFF5E5CE6, 0xFF9B70F5, 0xFFFF2E93, 0xFFFFFFFF
).map { Color(it) }

@Composable
fun AppearanceCard() {
    Card(Modifier.fillMaxWidth().clickable { AppearanceNav.open.value = true }) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ThemeBackdrop(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tema gradient, warna, dan background",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode by AppTheme.mode
    val custom by AppTheme.customColors
    val gradientOn by AppTheme.gradientOn
    val solid by AppTheme.solid
    val img by AppTheme.bgImage
    var editing by remember { mutableStateOf<Int?>(null) }
    var editingSolid by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { AppTheme.setImage(ctx, uri) }
                AppToast.show(ctx, if (ok) "Background diterapkan" else "Gagal memuat gambar")
            }
        }
    }

    fun setCustom(list: List<Color>) {
        AppTheme.customColors.value = list
        AppTheme.save(ctx)
    }

    fun setGradient(v: Boolean) {
        AppTheme.gradientOn.value = v
        AppTheme.save(ctx)
    }

    fun setMode(m: ThemeMode) {
        AppTheme.mode.value = m
        AppTheme.save(ctx)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Kembali") }
            Text("Appearance", style = MaterialTheme.typography.headlineSmall)
        }

        ThemeBackdrop(
            Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == ThemeMode.PICTURE, onClick = { setMode(ThemeMode.PICTURE) }, label = { Text("Picture Background") })
                    FilterChip(selected = mode == ThemeMode.CUSTOM, onClick = { setMode(ThemeMode.CUSTOM) }, label = { Text("Kustom") })
                }

                if (mode == ThemeMode.CUSTOM) {
                    if (gradientOn) {
                        Text("Preset", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppTheme.presets.forEach { p ->
                                Column(
                                    Modifier.clickable { setCustom(p.colors) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        Modifier.size(width = 68.dp, height = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.horizontalGradient(p.colors))
                                            .then(
                                                if (p.colors == custom) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(10.dp))
                                                else Modifier
                                            )
                                    )
                                    Text(p.name, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (gradientOn) "Warna (${custom.size}/6)" else "Warna",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text("Gradient", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = gradientOn, onCheckedChange = { setGradient(it) })
                    }

                    if (gradientOn) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            custom.forEachIndexed { i, c ->
                                Box(
                                    Modifier.size(46.dp).clip(CircleShape).background(c)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable { editing = i }
                                )
                            }
                            if (custom.size < 6) {
                                OutlinedButton(onClick = { setCustom(custom + custom.last()) }) { Text("+ Warna") }
                            }
                        }
                        TextButton(onClick = { setCustom(custom.reversed()) }) { Text("Balikkan urutan warna") }

                        Text("Arah gradient: ${AppTheme.angle.floatValue.roundToInt()}°", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = AppTheme.angle.floatValue,
                            onValueChange = { AppTheme.angle.floatValue = it },
                            onValueChangeFinished = { AppTheme.save(ctx) },
                            valueRange = 0f..360f
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            angleOptions.forEach { (label, deg) ->
                                FilterChip(
                                    selected = AppTheme.angle.floatValue.roundToInt() == deg.roundToInt(),
                                    onClick = {
                                        AppTheme.angle.floatValue = deg
                                        AppTheme.save(ctx)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    } else {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(solid)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { editingSolid = true }
                        )
                    }

                    val k = AppTheme.intensity.floatValue
                    Text("Intensitas: ${(k * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = k,
                        onValueChange = { AppTheme.intensity.floatValue = it },
                        onValueChangeFinished = { AppTheme.save(ctx) },
                        valueRange = 0.05f..0.6f
                    )
                }
            }
        }

        if (mode == ThemeMode.PICTURE) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Background galeri", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (img != null) "Gambar dari galeri sedang dipakai sebagai background."
                        else "Pakai foto dari galeri HP sebagai background aplikasi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { picker.launch(arrayOf("image/*")) }) {
                            Text(if (img != null) "Ganti gambar" else "Pilih dari galeri")
                        }
                        if (img != null) {
                            OutlinedButton(onClick = { AppTheme.clearImage(ctx) }) { Text("Hapus") }
                        }
                    }
                    if (img != null) {
                        Text("Kegelapan gambar: ${(AppTheme.dim.floatValue * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = AppTheme.dim.floatValue,
                            onValueChange = { AppTheme.dim.floatValue = it },
                            onValueChangeFinished = { AppTheme.save(ctx) },
                            valueRange = 0f..0.85f
                        )
                    }
                }
            }
        }

        TextButton(onClick = { AppTheme.resetAll(ctx) }) { Text("Reset semua tema") }
    }

    editing?.let { i ->
        if (i < custom.size) {
            ColorPickerDialog(
                initial = custom[i],
                canDelete = custom.size > 2,
                onDismiss = { editing = null },
                onDelete = {
                    setCustom(custom.toMutableList().also { it.removeAt(i) })
                    editing = null
                },
                onPick = { c ->
                    setCustom(custom.toMutableList().also { it[i] = c })
                    editing = null
                }
            )
        } else editing = null
    }

    if (editingSolid) {
        ColorPickerDialog(
            initial = solid,
            canDelete = false,
            onDismiss = { editingSolid = false },
            onDelete = {},
            onPick = { c ->
                AppTheme.solid.value = c
                AppTheme.save(ctx)
                editingSolid = false
            }
        )
    }
}

@Composable
private fun ValueBar(fraction: Float, brush: Brush, onChange: (Float) -> Unit) {
    val update = rememberUpdatedState(onChange)
    val thumb = 28.dp
    val thumbPx = with(LocalDensity.current) { thumb.toPx() }
    var width by remember { mutableFloatStateOf(1f) }
    fun toFraction(x: Float): Float = ((x - thumbPx / 2f) / (width - thumbPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxWidth().height(thumb).clip(RoundedCornerShape(14.dp)).background(brush)
            .onSizeChanged { width = it.width.toFloat() }
            .pointerInput(Unit) { detectTapGestures { update.value(toFraction(it.x)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    update.value(toFraction(change.position.x))
                }
            }
    ) {
        Box(
            Modifier
                .offset { IntOffset((fraction.coerceIn(0f, 1f) * (width - thumbPx)).roundToInt(), 0) }
                .size(thumb)
                .clip(CircleShape)
                .border(3.dp, Color.White, CircleShape)
        )
    }
}

private fun hsvColor(h: Float, s: Float, v: Float): Color =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))))

@Composable
private fun ColorPickerDialog(
    initial: Color,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onPick: (Color) -> Unit
) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var s by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    var hexInput by remember { mutableStateOf<String?>(null) }
    val current = hsvColor(h, s, v)

    fun setFrom(c: Color) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), arr)
        h = arr[0]; s = arr[1]; v = arr[2]
        hexInput = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih warna") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(current))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickColors.forEach { c ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(c)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { setFrom(c) }
                        )
                    }
                }
                Text("Warna", style = MaterialTheme.typography.labelSmall)
                ValueBar(
                    fraction = h / 360f,
                    brush = Brush.horizontalGradient((0..6).map { hsvColor(it * 60f, 1f, 1f) }),
                    onChange = { h = it * 360f; hexInput = null }
                )
                Text("Kepekatan", style = MaterialTheme.typography.labelSmall)
                ValueBar(
                    fraction = s,
                    brush = Brush.horizontalGradient(listOf(hsvColor(h, 0f, v), hsvColor(h, 1f, v))),
                    onChange = { s = it; hexInput = null }
                )
                Text("Kecerahan", style = MaterialTheme.typography.labelSmall)
                ValueBar(
                    fraction = v,
                    brush = Brush.horizontalGradient(listOf(Color.Black, hsvColor(h, s, 1f))),
                    onChange = { v = it; hexInput = null }
                )
                OutlinedTextField(
                    value = hexInput ?: AppTheme.toHex(current),
                    onValueChange = { raw ->
                        val t = raw.uppercase().filter { it.isDigit() || it in 'A'..'F' }.take(6)
                        hexInput = t
                        AppTheme.parseHex(t)?.let { c ->
                            val arr = FloatArray(3)
                            android.graphics.Color.colorToHSV(c.toArgb(), arr)
                            h = arr[0]; s = arr[1]; v = arr[2]
                        }
                    },
                    singleLine = true,
                    label = { Text("Kode hex (RRGGBB)") },
                    prefix = { Text("#") }
                )
            }
        },
        confirmButton = { TextButton(onClick = { onPick(current) }) { Text("Pakai") } },
        dismissButton = {
            Row {
                if (canDelete) TextButton(onClick = onDelete) { Text("Hapus warna") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    )
}
