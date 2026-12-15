package eka.care.documents.ui.components.smartreport

import eka.care.records.client.model.RecordModel

internal enum class RecordFileKind {
    PDF,
    IMAGE,
    MARKDOWN
}

/**
 * Works out how to show a record file. The saved file's extension wins, because older
 * SDK versions stored every file of a record with the first file's type. The server's
 * file type ("MD") is the fallback, for markdown files cached before they were saved as .md.
 */
internal fun RecordModel.RecordFile.kind(): RecordFileKind {
    val extension = filePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val type = fileType.trim().lowercase()
    return when {
        extension == "pdf" -> RecordFileKind.PDF
        extension == "md" -> RecordFileKind.MARKDOWN
        type == "md" || type == "markdown" -> RecordFileKind.MARKDOWN
        else -> RecordFileKind.IMAGE
    }
}
