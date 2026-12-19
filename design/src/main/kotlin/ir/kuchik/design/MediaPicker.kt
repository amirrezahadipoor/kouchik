package ir.kuchik.design

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

enum class PickKind { IMAGES, VIDEOS, BOTH }

@Composable
fun rememberMediaPicker(
    kind: PickKind,
    multiple: Boolean,
    onPicked: (List<Uri>) -> Unit,
): () -> Unit {
    val current = rememberUpdatedState(onPicked)
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) current.value(listOf(uri))
    }
    val multi = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_PICK),
    ) { uris ->
        if (uris.isNotEmpty()) current.value(uris)
    }
    val request = remember(kind) {
        PickVisualMediaRequest(
            when (kind) {
                PickKind.IMAGES -> ActivityResultContracts.PickVisualMedia.ImageOnly
                PickKind.VIDEOS -> ActivityResultContracts.PickVisualMedia.VideoOnly
                PickKind.BOTH -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
            },
        )
    }
    return remember(multiple, single, multi, request) {
        {
            if (multiple) multi.launch(request) else single.launch(request)
        }
    }
}

private const val MAX_PICK = 100
