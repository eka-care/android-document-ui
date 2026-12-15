package eka.care.documents.ui.components.smartreport

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eka.ui.theme.EkaTheme
import dev.jeziellago.compose.markdowntext.MarkdownText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Shows a Markdown (.md) record file as formatted text: headings, lists, tables, bold and links.
 * The text is scrollable and selectable.
 */
@Composable
fun MarkdownDocumentView(
    filePath: String,
    modifier: Modifier = Modifier
) {
    val markdown by produceState<Result<String>?>(initialValue = null, filePath) {
        value = withContext(Dispatchers.IO) {
            runCatching { File(filePath).readText(Charsets.UTF_8) }
        }
    }

    val result = markdown
    when {
        result == null -> LoadingState()
        result.isFailure -> ErrorState(message = "Unable to open this document")
        result.getOrNull().isNullOrBlank() -> ErrorState(message = "This document is empty")
        else -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(EkaTheme.colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            MarkdownText(
                markdown = result.getOrThrow(),
                modifier = Modifier.fillMaxWidth(),
                isTextSelectable = true,
                linkColor = EkaTheme.colors.primary,
                style = EkaTheme.typography.bodyLarge.copy(color = EkaTheme.colors.onSurface)
            )
        }
    }
}
