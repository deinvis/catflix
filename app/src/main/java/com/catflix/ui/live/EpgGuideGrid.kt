package com.catflix.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catflix.data.local.EpgProgramEntity
import com.catflix.data.local.LiveChannelWithNow
import com.catflix.ui.components.AppAsyncImage
import com.catflix.ui.theme.Accent
import com.catflix.ui.theme.SurfaceHigh
import com.catflix.ui.theme.SurfaceLow
import com.catflix.ui.theme.TextPrimary
import com.catflix.ui.theme.TextSecondary
import com.catflix.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EpgGuideGrid(
    channels: List<LiveChannelWithNow>,
    schedules: Map<String, List<EpgProgramEntity>>,
    playingId: String?,
    onSelectChannel: (LiveChannelWithNow) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentTime = remember { System.currentTimeMillis() }
    val slotDurationMs = 30 * 60 * 1000L
    val startTime = currentTime - (2 * 60 * 60 * 1000L)
    val endTime = currentTime + (6 * 60 * 60 * 1000L)
    
    val timeSlots = remember(startTime, endTime) {
        val list = mutableListOf<Long>()
        var t = startTime
        while (t <= endTime) {
            list.add(t)
            t += slotDurationMs
        }
        list
    }

    val horizontalScrollState = rememberScrollState()

    Column(modifier = modifier.background(SurfaceLow).clip(RoundedCornerShape(16.dp))) {
        // Time Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceHigh)
                .padding(vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(180.dp)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("Canais / Guia EPG", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                timeSlots.forEach { slotTime ->
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val isNowSlot = currentTime in slotTime until (slotTime + slotDurationMs)
                        Text(
                            text = formatTime(slotTime),
                            color = if (isNowSlot) Accent else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isNowSlot) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Channels and Program Grid
        LazyColumn(
            modifier = Modifier.fillMaxSize()
        ) {
            items(channels, key = { it.id }) { channel ->
                val channelPrograms = schedules[channel.id].orEmpty()
                val isPlaying = channel.id == playingId

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(if (isPlaying) Accent.copy(alpha = 0.15f) else Color.Transparent)
                        .clickable { onSelectChannel(channel) }
                        .border(0.5.dp, SurfaceHigh),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Channel Info Column (Fixed width 180.dp)
                    Row(
                        modifier = Modifier
                            .width(180.dp)
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppAsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.displayName,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceHigh)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.displayName,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isPlaying) {
                                Text("No ar", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Program Blocks Timeline Row (Scrollable horizontally)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScrollState),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (channelPrograms.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .width(600.dp)
                                    .fillMaxHeight()
                                    .padding(4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text("Sem programação EPG disponível", color = TextTertiary, fontSize = 12.sp)
                            }
                        } else {
                            timeSlots.forEach { slotTime ->
                                val slotEnd = slotTime + slotDurationMs
                                val programsInSlot = channelPrograms.filter {
                                    it.stopMillis > slotTime && it.startMillis < slotEnd
                                }

                                Box(
                                    modifier = Modifier
                                        .width(150.dp)
                                        .fillMaxHeight()
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (currentTime in slotTime until slotEnd)
                                                Accent.copy(alpha = 0.25f)
                                            else
                                                SurfaceHigh.copy(alpha = 0.7f)
                                        )
                                        .padding(8.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    val prog = programsInSlot.firstOrNull { currentTime in it.startMillis until it.stopMillis }
                                        ?: programsInSlot.firstOrNull()

                                    Column {
                                        Text(
                                            text = prog?.title ?: "Programa",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (prog != null) {
                                            Text(
                                                text = "${formatTime(prog.startMillis)} - ${formatTime(prog.stopMillis)}",
                                                color = TextSecondary,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}
