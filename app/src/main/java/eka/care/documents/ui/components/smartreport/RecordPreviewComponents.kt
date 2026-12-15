package eka.care.documents.ui.components.smartreport

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.eka.ui.theme.EkaTheme
import com.rizzi.bouquet.ResourceType
import com.rizzi.bouquet.VerticalPDFReader
import com.rizzi.bouquet.rememberVerticalPdfReaderState
import eka.care.documents.ui.state.DocumentPreviewState
import eka.care.records.client.model.RecordModel
import eka.care.records.client.utils.Document
import java.io.File

@Composable
fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
fun ErrorState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = message)
    }
}


@Composable
fun ImagePreview(uri: Uri, modifier: Modifier, decodeSizePx: Int = 2048) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset(0f, 0f)) }
    AsyncImage(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    // Update the scale based on zoom gestures.
                    scale *= zoom

                    // Limit the zoom levels within a certain range (optional).
                    scale = scale.coerceIn(0.5f, 3f)

                    // Update the offset to implement panning when zoomed.
                    offset = if (scale == 1f) Offset(0f, 0f) else offset + pan
                }
            }
            .graphicsLayer(
                scaleX = scale, scaleY = scale,
                translationX = offset.x, translationY = offset.y
            ),
        model = ImageRequest.Builder(LocalContext.current)
            .data(uri)
            .size(decodeSizePx)
            .build(),
        contentScale = ContentScale.Fit,
        contentDescription = ""
    )
}

@Composable
fun RecordSuccessState(
    record: DocumentPreviewState.Success?,
    onUriSelected: (Uri) -> Unit
) {
    val context = LocalContext.current
    val recordFiles = record?.data?.files?.filter { !it.filePath.isNullOrBlank() } ?: emptyList()
    if (recordFiles.any { it.kind() == RecordFileKind.MARKDOWN }) {
        RecordPagesPreview(files = recordFiles, onUriSelected = onUriSelected)
        return
    }

    val filePaths = record?.data?.files?.mapNotNull { it.filePath?.toUri() } ?: emptyList()
    val file = File(filePaths.firstOrNull()?.path ?: "")
    when (file.extension) {
        "pdf" -> {
            record?.data?.files?.firstOrNull()?.filePath?.let { pdfUriString ->
                val uri: Uri = FileProvider.getUriForFile(
                    context,
                    Document.getConfiguration().provider,
                    File(file.absolutePath)
                )

                onUriSelected(uri)

                PdfPreview(uri = uri)
            }
        }

        else -> {
            RecordImagePreview(filePaths = filePaths, onSelectUri = onUriSelected)
        }
    }
}

@Composable
private fun PdfPreview(uri: Uri) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (constraints.maxWidth > 0) {
            val pdfVerticalReaderState = rememberVerticalPdfReaderState(
                resource = ResourceType.Local(uri),
                isZoomEnable = true
            )
            VerticalPDFReader(
                state = pdfVerticalReaderState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(color = Color.Gray)
            )
        }
    }
}

/**
 * Shows a record whose files are of different kinds (Markdown next to PDF or image pages).
 * The selected page fills the screen, and a row of page chips switches between pages.
 */
@Composable
private fun RecordPagesPreview(
    files: List<RecordModel.RecordFile>,
    onUriSelected: (Uri) -> Unit
) {
    val context = LocalContext.current
    var selectedIndex by remember(files) { mutableIntStateOf(0) }
    val selected = files.getOrNull(selectedIndex) ?: return
    val selectedPath = selected.localPath()
    val selectedKind = selected.kind()

    LaunchedEffect(selectedPath) {
        onUriSelected(selected.shareableUri(context))
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            key(selectedPath) {
                when (selectedKind) {
                    RecordFileKind.MARKDOWN -> MarkdownDocumentView(filePath = selectedPath)
                    RecordFileKind.PDF -> PdfPreview(uri = selected.shareableUri(context))
                    RecordFileKind.IMAGE -> ImagePreview(
                        uri = selectedPath.toUri(),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    )
                }
            }
        }

        if (files.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 48.dp, start = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp)
            ) {
                itemsIndexed(files) { index, file ->
                    RecordPageChip(
                        file = file,
                        isSelected = index == selectedIndex,
                        onClick = { selectedIndex = index }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordPageChip(
    file: RecordModel.RecordFile,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor =
        if (isSelected) EkaTheme.colors.primary else EkaTheme.colors.outlineVariant
    val chipModifier = Modifier
        .size(48.dp)
        .border(width = if (isSelected) 2.dp else 1.dp, color = borderColor)
        .clickable(onClick = onClick)
    when (file.kind()) {
        RecordFileKind.IMAGE -> ImagePreview(
            uri = file.localPath().toUri(),
            decodeSizePx = 256,
            modifier = chipModifier
        )

        RecordFileKind.PDF, RecordFileKind.MARKDOWN -> Box(
            modifier = chipModifier.background(EkaTheme.colors.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (file.kind() == RecordFileKind.PDF) "PDF" else "MD",
                style = EkaTheme.typography.labelSmall,
                color = EkaTheme.colors.onSurfaceVariant
            )
        }
    }
}

private fun RecordModel.RecordFile.localPath(): String {
    val path = filePath.orEmpty()
    return path.toUri().path ?: path
}

/** A content Uri for PDF and Markdown files (for the PDF reader, download and open-with); a plain path Uri for images. */
private fun RecordModel.RecordFile.shareableUri(context: Context): Uri {
    val path = localPath()
    if (kind() == RecordFileKind.IMAGE) return path.toUri()
    return runCatching {
        FileProvider.getUriForFile(context, Document.getConfiguration().provider, File(path))
    }.getOrElse { path.toUri() }
}

@Composable
fun RecordImagePreview(filePaths: List<Uri>, onSelectUri: (Uri) -> Unit) {
    var selectedUri by remember { mutableStateOf(filePaths.firstOrNull()) }

    LaunchedEffect(Unit) {
        filePaths.firstOrNull()?.let { it1 -> onSelectUri(it1) }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        selectedUri?.let {
            ImagePreview(
                uri = it,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp)
            )
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 48.dp, start = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp)
        ) {
            items(filePaths) {
                ImagePreview(
                    uri = it,
                    decodeSizePx = 256,
                    modifier = Modifier
                        .size(48.dp)
                        .border(
                            width = 1.dp,
                            color = EkaTheme.colors.outlineVariant
                        )
                        .clickable {
                            selectedUri = it
                            onSelectUri(it)
                        }
                )
            }
        }
    }
}