package com.tenura.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tenura.app.ui.components.BrassButton
import com.tenura.app.ui.components.LogoMark
import com.tenura.app.ui.theme.Brand

/** Welcome / lock screen shown when "Lock with fingerprint" is on. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Brand.Teal).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(112.dp).clip(RoundedCornerShape(34.dp)).background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Brand.Brass.copy(alpha = 0.35f), RoundedCornerShape(34.dp)),
                contentAlignment = Alignment.Center,
            ) { LogoMark(Modifier.size(66.dp)) }
            Spacer(Modifier.height(26.dp))
            Text("Tenura", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Text(
                "Rent, tenants and receipts for all your buildings — in one calm place.",
                color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
        BrassButton("Unlock", onUnlock, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
    }
}
