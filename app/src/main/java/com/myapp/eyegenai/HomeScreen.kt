

package com.myapp.eyegenai

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(onStartScan: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Eye Gen AI",
                    style = MaterialTheme.typography.headlineMedium
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Take a clear photo of your eye to get basic risk hints " +
                            "and educational info about possible eye conditions.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(Modifier.height(20.dp))

                Text(
                    text = "⚠ Disclaimer:\n" +
                            "This app does NOT provide a medical diagnosis.\n" +
                            "Always consult an eye specialist for real medical advice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Red
                )
            }

            Button(
                onClick = onStartScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Scan My Eye")
            }
        }
    }
}
