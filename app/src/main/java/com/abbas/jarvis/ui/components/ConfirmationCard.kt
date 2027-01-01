package com.abbas.jarvis.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.ActionOrigin
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.ui.theme.JarvisColors

/**
 * Mandatory on-screen confirmation card shown before any sensitive action.
 * Enforces Section 7: one Confirm tap covers one action only, and voice alone is never enough.
 */
@Composable
fun ConfirmationCard(
    action: SensitiveAction,
    onConfirm: (SensitiveAction) -> Unit,
    onCancel: (SensitiveAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1910)),
        border = BorderStroke(1.5.dp, JarvisColors.Amber.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = "Confirmation required",
                    tint = JarvisColors.Amber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "CONFIRMATION REQUIRED",
                    style = MaterialTheme.typography.labelMedium,
                    color = JarvisColors.Amber,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisColors.Amber.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = action.type.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisColors.Amber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = action.title,
                style = MaterialTheme.typography.titleMedium,
                color = JarvisColors.TextPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14110B), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                DetailRow(label = "What", value = action.what)
                DetailRow(label = "To whom", value = action.recipient)
                DetailRow(label = "Amount", value = action.amount)
                DetailRow(label = "Risk", value = action.risk, valueColor = Color(0xFFFDE68A))
            }

            if (action.origin == ActionOrigin.VOICE_TOOL) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = JarvisColors.Amber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Voice alone cannot approve this. Tap Confirm below for this one action.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "One tap approves this single action only. Never share OTP, PIN, password, or card details here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisColors.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onCancel(action) },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, JarvisColors.SurfaceBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = JarvisColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = JarvisColors.TextPrimary)
                }

                Button(
                    onClick = { onConfirm(action) },
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisColors.Amber,
                        contentColor = Color(0xFF1F1200)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = JarvisColors.TextPrimary
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            color = JarvisColors.TextMuted,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            modifier = Modifier.weight(1f)
        )
    }
}
