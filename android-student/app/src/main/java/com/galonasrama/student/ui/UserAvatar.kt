package com.galonasrama.student.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    online: Boolean = false
) {
    val image by produceState<ImageBitmap?>(initialValue = null, key1 = photoUrl) {
        value = if (photoUrl.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        photoUrl.startsWith("data:image", ignoreCase = true) && photoUrl.contains(",") -> {
                            val b64 = photoUrl.substringAfter(",")
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                        photoUrl.startsWith("http://") || photoUrl.startsWith("https://") -> {
                            URL(photoUrl).openStream().use { stream ->
                                BitmapFactory.decodeStream(stream)?.asImageBitmap()
                            }
                        }
                        else -> null
                    }
                }.getOrNull()
            }
        }
    }

    val bmp = image
    if (bmp == null) {
        Avatar(name = name, modifier = modifier, size = size, online = online)
    } else {
        val surface = MaterialTheme.colorScheme.surfaceContainer
        Box(modifier.size(size)) {
            Image(
                bitmap = bmp,
                contentDescription = if (online) "$name, aktif" else name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
            if (online) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(size * 0.3f)
                        .background(Color(0xFF22C55E), CircleShape)
                        .border(2.dp, surface, CircleShape)
                )
            }
        }
    }
}
