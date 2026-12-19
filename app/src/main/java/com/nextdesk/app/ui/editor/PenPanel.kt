package com.nextdesk.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.domain.ColorMath
import com.nextdesk.app.domain.PenPreset

/** Seletor de cor livre: matiz, saturação, brilho, opacidade, código hexadecimal e cores recentes. */
@Composable
internal fun ColorPickerDialog(initial: Int, recent: List<Int>, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { ColorMath.argbToHsv(initial) }
    var h by remember { mutableFloatStateOf(start[0]) }
    var s by remember { mutableFloatStateOf(start[1]) }
    var v by remember { mutableFloatStateOf(start[2]) }
    var a by remember { mutableFloatStateOf(start[3]) }
    val color = ColorMath.hsvToArgb(h, s, v, a)
    var hex by remember { mutableStateOf(ColorMath.toHex(initial)) }

    fun apply(argb: Int) {
        val x = ColorMath.argbToHsv(argb)
        h = x[0]; s = x[1]; v = x[2]
        hex = ColorMath.toHex(argb)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pick_color)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                ) { Box(Modifier.fillMaxWidth().height(44.dp).background(Color(color))) }
                LabeledSlider(R.string.color_hue, h, 0f..359f) { h = it; hex = ColorMath.toHex(ColorMath.hsvToArgb(h, s, v, 1f)) }
                LabeledSlider(R.string.color_sat, s, 0f..1f) { s = it; hex = ColorMath.toHex(ColorMath.hsvToArgb(h, s, v, 1f)) }
                LabeledSlider(R.string.color_val, v, 0f..1f) { v = it; hex = ColorMath.toHex(ColorMath.hsvToArgb(h, s, v, 1f)) }
                LabeledSlider(R.string.color_alpha, a, 0.05f..1f) { a = it }
                OutlinedTextField(
                    value = hex, onValueChange = { text ->
                        hex = text
                        ColorMath.parseHex(text)?.let { parsed -> val x = ColorMath.argbToHsv(parsed); h = x[0]; s = x[1]; v = x[2] }
                    },
                    label = { Text(stringResource(R.string.color_hex)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (recent.isNotEmpty()) {
                    Text(stringResource(R.string.color_recent), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        recent.take(8).forEach { c ->
                            Box(Modifier.size(28.dp).clip(CircleShape).background(Color(c)).clickable { apply(c) })
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color) }) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun LabeledSlider(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.width(90.dp), style = MaterialTheme.typography.labelMedium)
        Slider(value, onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}

/** Botão de estrela: salva a caneta atual e aplica as canetas favoritas. */
@Composable
internal fun PenPresets(vm: EditorViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.Star, stringResource(R.string.pen_favorites)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pen_save_current)) },
                onClick = { vm.saveCurrentPreset(); open = false },
            )
            vm.presets.forEach { p ->
                DropdownMenuItem(
                    text = { Text("${stringResource(brushLabelRes(p.brush))}  ·  ${"%.1f".format(p.width)}") },
                    leadingIcon = { Box(Modifier.size(18.dp).clip(CircleShape).background(Color(p.color))) },
                    trailingIcon = {
                        IconButton(onClick = { vm.removePreset(p) }) { Icon(Icons.Filled.Close, stringResource(R.string.action_delete)) }
                    },
                    onClick = { vm.applyPreset(p); open = false },
                )
            }
        }
    }
}
