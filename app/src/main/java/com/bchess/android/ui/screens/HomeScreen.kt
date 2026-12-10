package com.bchess.android.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bchess.android.data.GitHubProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF0F1113)
private val Panel = Color(0xFF171A1D)
private val Line = Color(0xFF2A2F34)
private val TextMain = Color(0xFFECEFF1)
private val TextMuted = Color(0xFF9AA3A9)
private val Accent = Color(0xFF9FC5A8)
private val AccentDark = Color(0xFF1E2A24)

@Composable
fun HomeScreen(
    inSession: Boolean,
    isGuestSession: Boolean,
    profileConfigured: Boolean,
    profileName: String,
    profilePhotoBase64: String,
    clockSummary: String,
    onProfile: () -> Unit,
    onPractice: () -> Unit,
    onFinishConnection: () -> Unit = {},
    onOpenConexiones: () -> Unit = {},
    remoteName: String = "",
    onExit: () -> Unit = {}
) {
    val context = LocalContext.current
    val avatar = produceState<ImageBitmap?>(initialValue = null, profilePhotoBase64) {
        value = withContext(Dispatchers.IO) {
            try {
                val raw = profilePhotoBase64.substringAfter("base64,", profilePhotoBase64)
                if (raw.isBlank()) return@withContext null
                val bytes = android.util.Base64.decode(raw, android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }.value

    val openUrl: (String) -> Unit = { url ->
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    val name = profileName.ifBlank { "Jugador" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))

            // Logo de la app arriba
            Image(
                painter = painterResource(com.bchess.android.R.drawable.chessx_mark),
                contentDescription = "Logo de B-Chess",
                modifier = Modifier.size(56.dp)
            )

            Text(
                text = "B-CHESS",
                color = TextMain,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                letterSpacing = 3.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                text = "AJEDREZ CLASICO",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 28.dp)
            )

            // Perfil (unico bloque principal)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Panel)
                    .border(1.dp, Line, RoundedCornerShape(8.dp))
                    .clickable(onClick = onProfile)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF101315))
                        .border(2.dp, Accent.copy(alpha = 0.75f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatar != null) {
                        Image(
                            bitmap = avatar,
                            contentDescription = "Foto de perfil",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "J",
                            color = Accent,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PERFIL",
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = name,
                        color = TextMain,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (profileConfigured) "Toca para editar" else "Toca para crear tu perfil",
                        color = if (profileConfigured) TextMuted else Accent,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Botones lado a lado: Stockfish / Conexion
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeActionButton(
                    label = "STOCKFISH",
                    icon = {
                        Image(
                            painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
                            contentDescription = "Stockfish",
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                            contentScale = ContentScale.Fit
                        )
                    },
                    modifier = Modifier.weight(1f),
                    onClick = onPractice
                )
                HomeActionButton(
                    label = "CONEXION",
                    icon = { Icon(Icons.Outlined.Hub, null, tint = Accent, modifier = Modifier.size(22.dp)) },
                    modifier = Modifier.weight(1f),
                    onClick = onOpenConexiones
                )
            }

            if (inSession) {
                Text(
                    text = if (isGuestSession) "Sesion activa: esperando anfitrion" else "Sesion activa${if (remoteName.isNotBlank()) ": $remoteName" else ""}",
                    color = Accent,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 14.dp)
                )
            }

            Spacer(Modifier.weight(1f, fill = true))
            Spacer(Modifier.height(28.dp))

            // Abajo del todo: CREADO POR
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openUrl(GitHubProfile.PROFILE_URL) }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "CREADO POR",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "S4moth",
                    color = TextMain,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeActionButton(
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(AccentDark)
                .border(1.dp, Accent.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Text(
            text = label,
            color = TextMain,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
    }
}
