package com.example.mrs.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mrs.model.MrsCalculator
import com.example.mrs.model.Point2D
import java.util.Locale

private fun formatNum(value: Double, decimals: Int = 6): String {
    return if (value.isFinite()) {
        String.format(Locale.US, "%.${decimals}f", value)
    } else {
        "—"
    }
}

private fun parseDecimal(text: String): Double? {
    val normalized = text.trim().replace(',', '.')
    val v = normalized.toDoubleOrNull()
    return if (v != null && v.isFinite()) v else null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MrsScreen() {
    val points = remember { mutableStateListOf<Point2D>() }
    var showClosestVoronoi by remember { mutableStateOf(false) }
    var showFarthestVoronoi by remember { mutableStateOf(false) }
    var showPointNumbers by remember { mutableStateOf(true) }

    var inputX by remember { mutableStateOf("") }
    var inputY by remember { mutableStateOf("") }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editX by remember { mutableStateOf("") }
    var editY by remember { mutableStateOf("") }

    val pointSnapshot = points.toList()
    val result = remember(pointSnapshot) { MrsCalculator.compute(pointSnapshot) }
    val atLimit = points.size >= MrsCalculator.MAX_POINTS

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("MRS Rundhet", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Minimum Radial Separation · max ${MrsCalculator.MAX_POINTS} punkter",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (points.isNotEmpty()) {
                        TextButton(onClick = { points.clear() }) {
                            Text("Rensa", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2x2 KPI Result Cards (diameters!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricCard(
                            label = "Centrum (x, y)",
                            value = result?.let {
                                "(${formatNum(it.center.x, 4)}, ${formatNum(it.center.y, 4)})"
                            } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Referensdiameter (d_ref)",
                            value = result?.let { formatNum(it.dRef, 6) } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricCard(
                            label = "Inre / Yttre diameter",
                            value = result?.let {
                                "${formatNum(it.dInner, 4)} / ${formatNum(it.dOuter, 4)}"
                            } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Radiell bredd (R − r)",
                            value = result?.let { formatNum(it.width, 6) } ?: "—",
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Interactive Plot Card
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = showClosestVoronoi,
                                onClick = { showClosestVoronoi = !showClosestVoronoi },
                                label = { Text("Closest", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = showFarthestVoronoi,
                                onClick = { showFarthestVoronoi = !showFarthestVoronoi },
                                label = { Text("Farthest", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = showPointNumbers,
                                onClick = { showPointNumbers = !showPointNumbers },
                                label = { Text("Nr", fontSize = 12.sp) }
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = result?.source ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        MrsPlotCanvas(
                            points = pointSnapshot,
                            result = result,
                            showClosestVoronoi = showClosestVoronoi,
                            showFarthestVoronoi = showFarthestVoronoi,
                            showPointNumbers = showPointNumbers
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(Color(0xFF10B981), "Inre kontakt")
                            LegendDot(Color(0xFFF59E0B), "Yttre kontakt")
                            LegendDot(MaterialTheme.colorScheme.onSurface, "Övrig punkt")
                        }
                    }
                }
            }

            // Points header + Quick-Add form
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Punkter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${points.size} / ${MrsCalculator.MAX_POINTS}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (atLimit) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { showPasteDialog = true }) {
                                Text("Klistra in lista")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = inputX,
                                onValueChange = { inputX = it },
                                label = { Text("x") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = inputY,
                                onValueChange = { inputY = it },
                                label = { Text("y") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                enabled = !atLimit && parseDecimal(inputX) != null && parseDecimal(inputY) != null,
                                onClick = {
                                    val x = parseDecimal(inputX)
                                    val y = parseDecimal(inputY)
                                    if (x != null && y != null && points.size < MrsCalculator.MAX_POINTS) {
                                        points.add(Point2D(x, y))
                                        inputX = ""
                                        inputY = ""
                                    }
                                }
                            ) {
                                Text("+")
                            }
                        }

                        if (atLimit) {
                            Text(
                                text = "Maxgränsen på ${MrsCalculator.MAX_POINTS} punkter är nådd. Ta bort en punkt för att lägga till fler.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD97706)
                            )
                        }
                    }
                }
            }

            // Point list rows
            if (points.isEmpty()) {
                item {
                    Text(
                        text = "Inga punkter ännu. Fyll i x och y ovan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                itemsIndexed(pointSnapshot) { idx, pt ->
                    val isIn = result?.innerContacts?.contains(idx) == true
                    val isOut = result?.outerContacts?.contains(idx) == true
                    val dist = result?.distances?.getOrNull(idx)

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val dotColor = when {
                                isOut -> Color(0xFFF59E0B)
                                isIn -> Color(0xFF10B981)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "#${idx + 1}",
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "x = ${formatNum(pt.x, 3)},  y = ${formatNum(pt.y, 3)}",
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (dist != null) {
                                    Text(
                                        text = "Avstånd till centrum: ${formatNum(dist, 4)}",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    editIndex = idx
                                    editX = pt.x.toString()
                                    editY = pt.y.toString()
                                }
                            ) {
                                Text("Ändra")
                            }
                            TextButton(onClick = { points.removeAt(idx) }) {
                                Text("×", color = MaterialTheme.colorScheme.error, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Dialog: Edit existing point
    val activeEdit = editIndex
    if (activeEdit != null && activeEdit in points.indices) {
        AlertDialog(
            onDismissRequest = { editIndex = null },
            title = { Text("Ändra punkt #${activeEdit + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editX,
                        onValueChange = { editX = it },
                        label = { Text("x") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = editY,
                        onValueChange = { editY = it },
                        label = { Text("y") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = parseDecimal(editX) != null && parseDecimal(editY) != null,
                    onClick = {
                        val nx = parseDecimal(editX)
                        val ny = parseDecimal(editY)
                        if (nx != null && ny != null) {
                            points[activeEdit] = Point2D(nx, ny)
                            editIndex = null
                        }
                    }
                ) {
                    Text("Spara")
                }
            },
            dismissButton = {
                TextButton(onClick = { editIndex = null }) { Text("Avbryt") }
            }
        )
    }

    // Dialog: Bulk paste CSV / text list
    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Klistra in punkter (max ${MrsCalculator.MAX_POINTS})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "En punkt per rad, t.ex. \"15.12, -2.05\" eller \"15.12 -2.05\":",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        minLines = 5,
                        maxLines = 8,
                        placeholder = { Text("15.12, -2.05\n13.05, 3.92\n8.15, 7.48") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    val previewCount = MrsCalculator.parsePointList(pasteText).size
                    Text(
                        text = "Hittade $previewCount giltiga punkter",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = MrsCalculator.parsePointList(pasteText).isNotEmpty(),
                    onClick = {
                        val parsed = MrsCalculator.parsePointList(pasteText)
                        if (parsed.isNotEmpty()) {
                            points.clear()
                            points.addAll(parsed)
                            pasteText = ""
                            showPasteDialog = false
                        }
                    }
                ) {
                    Text("Läs in")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Avbryt") }
            }
        )
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            RoundedCornerShape(10.dp)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
