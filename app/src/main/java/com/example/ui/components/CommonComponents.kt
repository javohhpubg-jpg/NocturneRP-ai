package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import android.graphics.Bitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.model.countWords
import com.example.data.model.extractInitials
import com.example.ui.theme.NocturneAccent
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCounterTextStyle
import com.example.ui.theme.NocturneError
import com.example.ui.theme.NocturneOnAccent
import com.example.ui.theme.NocturneSurface
import com.example.ui.theme.NocturneSurfaceVariant
import com.example.ui.theme.NocturneTextPrimary
import com.example.ui.theme.NocturneTextSecondary
import java.io.File

@Composable
fun AvatarView(
    name: String,
    photoPath: String?,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    val imageRequest = remember(photoPath, sizePx) {
        val file = photoPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
        if (file != null) {
            ImageRequest.Builder(context)
                .data(file)
                .size(sizePx)
                .bitmapConfig(Bitmap.Config.RGB_565)
                .crossfade(false)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
        } else null
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(NocturneSurfaceVariant)
            .border(1.dp, NocturneBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = "$name profil rasmi",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = remember(name) { extractInitials(name) },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.34f).coerceIn(11f, 26f).let {
                        MaterialTheme.typography.titleMedium.fontSize * (it / 16f)
                    }
                ),
                color = NocturneAccent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun WordCountedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxWords: Int,
    placeholder: String = "",
    minLines: Int = 2,
    maxLines: Int = 8,
    modifier: Modifier = Modifier
) {
    val words = countWords(value)
    val isOverLimit = words > maxWords

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = NocturneTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = "$words / $maxWords so‘z",
                style = NocturneCounterTextStyle,
                color = if (isOverLimit) NocturneError else NocturneTextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotEmpty()) {
                {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NocturneTextSecondary.copy(alpha = 0.7f)
                    )
                }
            } else null,
            isError = isOverLimit,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = NocturneTextPrimary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = NocturneSurface,
                unfocusedContainerColor = NocturneSurface,
                focusedBorderColor = if (isOverLimit) NocturneError else NocturneAccent,
                unfocusedBorderColor = if (isOverLimit) NocturneError else NocturneBorder,
                cursorColor = NocturneAccent,
                focusedTextColor = NocturneTextPrimary,
                unfocusedTextColor = NocturneTextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (isOverLimit) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "So‘z limiti ($maxWords) oshib ketdi.",
                style = MaterialTheme.typography.bodySmall,
                color = NocturneError
            )
        }
    }
}

@Composable
fun TagPill(
    label: String,
    selected: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) NocturneAccent else NocturneSurfaceVariant
    val borderColor = if (selected) NocturneAccent else NocturneBorder
    val contentColor = if (selected) NocturneOnAccent else NocturneTextSecondary

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            color = bgColor,
            modifier = modifier
                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
