package com.qelva.naje

import androidx.compose.runtime.Composable

data class WritingBlockData(
    val title: String?,
    val subtitle: String?,
    val body: String,
    val label: String? = null,
)

/**
 * Parses a writing fence via [parseCopyBlock]: JSON with label/title/body, metadata lines
 * (`label:`, `title:`, `subtitle:`, bare known labels), or markdown with `# title` / `## subtitle`.
 * Returns null when the body is empty after stripping metadata.
 */
fun parseWritingBlock(raw: String): WritingBlockData? {
    val parsed = parseCopyBlock(raw)
    if (parsed.isEmpty) return null
    return WritingBlockData(
        title = parsed.title,
        subtitle = parsed.subtitle,
        body = parsed.body,
        label = parsed.label,
    )
}

/** Flat «الكتابة» copy card inside a reply: full inline body, poetry layout, copy/share/expand. */
@Composable
fun NajeWritingReplyCard(data: WritingBlockData, label: String = tr(R.string.cp_writing)) {
    NajeCopyBlockCard(
        label = data.label ?: label,
        title = data.title,
        subtitle = data.subtitle,
        content = data.body,
    )
}
