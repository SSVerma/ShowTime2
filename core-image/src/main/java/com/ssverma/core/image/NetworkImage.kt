package com.ssverma.core.image

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size

object NetworkImageDefaults {
    const val CrossFadeDurationMs = 200
    const val PlaceHolderAlpha = 0.1f
}

@Composable
fun NetworkImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit, // Safe global default
    loadingPlaceholder: @Composable () -> Unit = { DefaultImagePlaceHolder() },
    errorPlaceholder: @Composable () -> Unit = { ErrorImagePlaceHolder() },
    enableCrossFade: Boolean = true,
    crossFadeDurationMillis: Int = NetworkImageDefaults.CrossFadeDurationMs,
    diskCachePolicy: CachePolicy = CachePolicy.ENABLED,
    memoryCachePolicy: CachePolicy = CachePolicy.ENABLED,
    targetSize: Size? = null,
    onSuccess: (() -> Unit)? = null,
    onError: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val imageRequest = remember(
        context,
        url,
        enableCrossFade,
        crossFadeDurationMillis,
        diskCachePolicy,
        memoryCachePolicy,
        targetSize
    ) {
        ImageRequest.Builder(context)
            .data(url)
            .crossfade(enableCrossFade)
            .crossfade(crossFadeDurationMillis)
            .diskCachePolicy(diskCachePolicy)
            .memoryCachePolicy(memoryCachePolicy)
            .apply {
                if (targetSize != null) {
                    size(targetSize)
                }
            }
            .build()
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        loading = { loadingPlaceholder() },
        error = { errorPlaceholder() },
        onSuccess = { onSuccess?.invoke() },
        onError = { onError?.invoke() }
    )
}

@Composable
fun DefaultImagePlaceHolder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.onSurface.copy(
                    alpha = NetworkImageDefaults.PlaceHolderAlpha
                )
            )
    )
}

@Composable
fun ErrorImagePlaceHolder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.surfaceVariant
            )
    )
}
