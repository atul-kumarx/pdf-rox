package com.example.ui.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CyberBackgroundDark
import com.example.ui.theme.CyberCyanLight
import com.example.ui.theme.CyberCyanPrimary
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "splash_glow")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val cyberGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cyber_glow"
    )

    val entryProgress = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(Unit) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(700, easing = FastOutSlowInEasing)
        )
        delay(1300) // Total ~2s smooth splash
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0F1E36),
                        CyberBackgroundDark
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Futuristic Cyber Background Grid Circles
        Box(
            modifier = Modifier
                .size(340.dp)
                .scale(pulseScale)
                .alpha(cyberGlowAlpha * 0.4f)
                .border(1.dp, CyberCyanPrimary, CircleShape)
        )
        Box(
            modifier = Modifier
                .size(420.dp)
                .alpha(cyberGlowAlpha * 0.2f)
                .border(1.dp, Color(0xFF38BDF8), CircleShape)
        )

        Column(
            modifier = Modifier
                .padding(24.dp)
                .scale(entryProgress.value)
                .alpha(entryProgress.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Main Logo Frame
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF0D1527))
                    .border(2.dp, CyberCyanPrimary, RoundedCornerShape(26.dp))
                    .shadow(16.dp, RoundedCornerShape(26.dp), spotColor = CyberCyanPrimary),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_pdfrox_logo),
                    contentDescription = "PDFROX Logo",
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // App Name
            Text(
                text = "PDFROX",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 4.sp,
                    color = CyberCyanPrimary
                )
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Cyber Awareness Tagline
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF00363F),
                border = androidx.compose.foundation.BorderStroke(1.dp, CyberCyanPrimary.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "LEARN • SECURE • DEFEND",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyanLight
                    )
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Developer Credit
            Text(
                text = "Developed by Cyber Awareness Team — Atul Kumar",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF94A3B8)
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Privacy-Focused • Offline-First PDF Engine",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color(0xFF64748B)
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}
