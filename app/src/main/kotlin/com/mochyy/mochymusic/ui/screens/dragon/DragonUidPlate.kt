package com.mochyy.mochymusic.ui.screens.dragon

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.R
import kotlinx.coroutines.delay

private val DragonGold = Color(0xFFE09F3E)
private val DragonEmber = Color(0xFFFF7B39)
private val DragonPlateDark = Color(0xFF161310)
private val DragonPlateDarkEnd = Color(0xFF211812)

/**
 * Splits a standard "DRG-1234-5678" UID into (prefix, groupedDigits) for clean display.
 * The underlying stored UID string is never altered so backups & Google Sheet lookups stay intact.
 */
internal fun splitDragonUid(raw: String): Pair<String, String> {
    val clean = raw.trim()
    val parts = clean.split("-")
    return if (parts.size == 3 && parts[0].equals("DRG", ignoreCase = true)) {
        parts[0].uppercase() to "${parts[1]} · ${parts[2]}"
    } else if (parts.size == 2 && parts[0].length <= 4) {
        parts[0].uppercase() to parts[1]
    } else {
        "ID" to clean
    }
}

/**
 * Premium, clean Dragon UID badge plate with ember-gold border, Dragon emblem,
 * segmented monospace digits, and animated tap-to-copy feedback.
 */
@Composable
fun DragonUidPlate(
    uid: String,
    label: String = "DRAGON UID",
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (prefix, digits) = remember(uid) { splitDragonUid(uid) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    val borderBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                DragonGold.copy(alpha = 0.65f),
                DragonEmber.copy(alpha = 0.35f),
                DragonGold.copy(alpha = 0.65f),
            ),
        )
    }

    val plateBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                DragonPlateDark.copy(alpha = 0.92f),
                DragonPlateDarkEnd.copy(alpha = 0.92f),
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(plateBrush)
            .border(BorderStroke(1.dp, borderBrush), RoundedCornerShape(16.dp))
            .clickable {
                copied = true
                onCopy()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Dragon crest emblem
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                DragonGold.copy(alpha = 0.28f),
                                DragonEmber.copy(alpha = 0.08f),
                            ),
                        ),
                    )
                    .border(BorderStroke(1.dp, DragonGold.copy(alpha = 0.45f)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_dragon_mark),
                    contentDescription = null,
                    tint = DragonGold,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(DragonGold),
                    )
                    Text(
                        text = label.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                        color = DragonGold.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = DragonGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.75.dp, DragonGold.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = prefix,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = DragonGold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = digits,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.4.sp,
                        color = Color(0xFFFDF5E6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Animated Copy / Copied pill
            Surface(
                color = if (copied) Color(0xFF2E7D32).copy(alpha = 0.25f) else DragonGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    0.75.dp,
                    if (copied) Color(0xFF66BB6A).copy(alpha = 0.55f) else DragonGold.copy(alpha = 0.38f),
                ),
            ) {
                AnimatedContent(
                    targetState = copied,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "uid_copy_state",
                ) { isCopied ->
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = if (isCopied) "Copied" else "Copy UID",
                            tint = if (isCopied) Color(0xFF81C784) else DragonGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (isCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isCopied) Color(0xFF81C784) else DragonGold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean compact inline pill for displaying a Dragon UID next to a username or in dialogs.
 */
@Composable
fun DragonUidChip(
    uid: String,
    modifier: Modifier = Modifier,
) {
    val (prefix, digits) = remember(uid) { splitDragonUid(uid) }
    Surface(
        modifier = modifier,
        color = DragonGold.copy(alpha = 0.10f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.75.dp, DragonGold.copy(alpha = 0.32f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = prefix,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                color = DragonGold,
            )
            Text(
                text = digits,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                letterSpacing = 0.7.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
