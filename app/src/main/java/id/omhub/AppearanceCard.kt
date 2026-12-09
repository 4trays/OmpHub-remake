package id.omphub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun AppearanceCard() {
    val ctx = LocalContext.current
    val colors by AppTheme.colors
    var editing by remember { mutableStateOf<Int?>(null) }

    fun apply(list: List<Color>) {
        AppTheme.colors.value = list
        AppTheme.save(ctx)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Appearance", style = MaterialTheme.typography.titleMedium)
            Text(
                "Warna tema gradient 4 warna. Juga menjadi warna aksen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(colors))
            )

            Text("Preset", style = MaterialTheme.typography.labelMedium)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppTheme.presets.forEach { p ->
                    val selected = p.colors == colors
                    Column(
                        Modifier.clickable { apply(p.colors) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            Modifier.size(width = 68.dp, height = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.horizontalGradient(p.colors))
                                .then(
                                    if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(10.dp))
                                    else Modifier
                                )
                        )
                        Text(p.name, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Text("Color Picker", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                colors.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(46.dp).clip(CircleShape).background(c)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { editing = i }
                    )
                }
                if (colors.size < 4) {
                    OutlinedButton(onClick = { apply(colors + colors.last()) }) { Text("+ Add") }
                } else {
                    TextButton(onClick = { apply(colors.dropLast(1)) }) { Text("- Del") }
                }
            }

            val k = AppTheme.intensity.floatValue
            Text("Opacity: ${(k * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = k,
                onValueChange = { AppTheme.intensity.floatValue = it },
                onValueChangeFinished = { AppTheme.save(ctx) },
                valueRange = 0.05f..0.6f
            )
            TextButton(onClick = {
                AppTheme.intensity.floatValue = 0.22f
                apply(AppTheme.presets[0].colors)
            }) { Text("Reset Theme") }
        }
    }

    editing?.let { i ->
        if (i < colors.size) {
            ColorPickerDialog(
                initial = colors[i],
                onDismiss = { editing = null },
                onPick = { c ->
                    apply(colors.toMutableList().also { it[i] = c })
                    editing = null
                }
            )
        } else editing = null
    }
}

@Composable
private fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var s by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    var hexInput by remember { mutableStateOf<String?>(null) }
    val current = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(current))
                Text("Hue", style = MaterialTheme.typography.labelSmall)
                Slider(value = h, onValueChange = { h = it; hexInput = null }, valueRange = 0f..360f)
                Text("Saturation", style = MaterialTheme.typography.labelSmall)
                Slider(value = s, onValueChange = { s = it; hexInput = null }, valueRange = 0f..1f)
                Text("Brightness", style = MaterialTheme.typography.labelSmall)
                Slider(value = v, onValueChange = { v = it; hexInput = null }, valueRange = 0f..1f)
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
