package com.dwip.audio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dwip.audio.model.Quality

@Composable
fun AudioSyncApp(vm: MainViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.9f, targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulseScale"
    )
    val gradient = Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A)))

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
            Box(modifier = Modifier.fillMaxSize().background(gradient)) {
                Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("AudioSync", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Text("PC audio to your phone — zero setup", color = Color(0xFF94A3B8))
                    Spacer(Modifier.height(16.dp))

                    // Status card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(contentAlignment = Alignment.Center) {
                                if (state.isStreaming) {
                                    Box(modifier = Modifier.size(48.dp).scale(pulse).background(Color(0xFF38BDF8).copy(alpha = 0.25f), CircleShape))
                                }
                                Icon(Icons.Filled.WifiTethering, contentDescription = null, tint = if (state.isStreaming) Color(0xFF38BDF8) else Color(0xFF64748B), modifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(state.status, color = Color.White, fontWeight = FontWeight.SemiBold)
                                state.format?.let { f ->
                                    Text("${f.sampleRate} Hz • ${f.channels}ch • ${f.bits}-bit ${if (f.float) "float" else "int"}", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Discovered PCs", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    if (state.pcs.isEmpty()) {
                        Text("Scanning your network…", color = Color(0xFF94A3B8))
                    }
                    LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 220.dp)) {
                        items(state.pcs) { pc ->
                            AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically(), exit = fadeOut() + slideOutVertically()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pc.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text(pc.ip, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                                        }
                                        FilledTonalButton(onClick = { vm.selectPc(pc) }) { Text("Select") }
                                    }
                                }
                            }
                        }
                    }
                    state.selectedPc?.let { pc ->
                        Text("Selected: ${pc.name}", color = Color(0xFF38BDF8))
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Quality", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        FilledTonalButton(onClick = { expanded = true }) { Text(state.selectedQuality.label) }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            Quality.entries.forEach { q ->
                                DropdownMenuItem(text = { Text(q.label) }, onClick = {
                                    vm.setQuality(q); expanded = false
                                })
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row {
                        Button(
                            onClick = { vm.start() },
                            enabled = !state.isStreaming && state.selectedPc != null,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Start Streaming", fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { vm.stop() },
                            enabled = state.isStreaming,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Stop") }
                    }
                }
            }
        }
    }
}
EOF