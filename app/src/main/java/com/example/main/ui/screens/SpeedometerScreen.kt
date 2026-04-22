package com.example.main.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.main.statemgmt.AppViewModel
import com.example.main.statemgmt.ConnectionState
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Speedometer Screen now displays the ESP32's Potentiometer value.
 * ADC range on ESP32 is 0 - 4095.
 */
@Composable
fun SpeedometerScreen(viewModel: AppViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val sensorValue = uiState.lastReceivedData?.potiArray?.lastOrNull() ?: 0
    
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "ESP32 Sensor Value",
            style = MaterialTheme.typography.headlineSmall
        )
        
        Spacer(modifier = Modifier.height(32.dp))

        // The Speedometer Visual
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(300.dp)
        ) {
            SpeedometerView(value = sensorValue.toFloat(), min = 0f, max = 4095f)
            
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$sensorValue",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp
                    )
                )
                Text(text = "Raw ADC (0-4095)", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (uiState.connectionState != ConnectionState.Connected) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Not connected to ESP32",
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * A custom-drawn Speedometer using Compose Canvas.
 */
@Composable
fun SpeedometerView(
    value: Float,
    min: Float,
    max: Float,
    modifier: Modifier = Modifier
) {
    // Smoothly animate the needle movement
    val animatedValue by animateFloatAsState(
        targetValue = value.coerceIn(min, max),
        label = "NeedleAnimation"
    )
    
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier.fillMaxSize()) {
        val centerPoint = size.center
        val radius = size.minDimension / 2
        
        // 1. Draw the background arc (Gray path)
        drawArc(
            color = secondaryColor,
            startAngle = 135f,
            sweepAngle = 270f,
            useCenter = false,
            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
        )

        // 2. Draw the colored "progress" arc
        val sweepAngle = ((animatedValue - min) / (max - min)) * 270f
        drawArc(
            color = primaryColor,
            startAngle = 135f,
            sweepAngle = sweepAngle,
            useCenter = false,
            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
        )

        // 3. Draw the Needle (Red line)
        val angleInRadians = Math.toRadians((135f + sweepAngle).toDouble())
        val needleLength = radius * 0.9f
        val endX = centerPoint.x + needleLength * cos(angleInRadians).toFloat()
        val endY = centerPoint.y + needleLength * sin(angleInRadians).toFloat()

        drawLine(
            color = Color.Red,
            start = centerPoint,
            end = Offset(endX, endY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
        
        drawCircle(color = Color.Red, radius = 8.dp.toPx(), center = centerPoint)
    }
}
