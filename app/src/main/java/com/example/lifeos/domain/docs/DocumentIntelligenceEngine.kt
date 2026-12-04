package com.example.lifeos.domain.docs

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.max

@Serializable
enum class DocumentFormat(val label: String, val extensions: Set<String>) {
    PDF("PDF", setOf("pdf")),
    DOCX("Word (DOCX)", setOf("docx")),
    XLSX("Spreadsheet (XLSX)", setOf("xlsx")),
    PPTX("Presentation (PPTX)", setOf("pptx")),
    MARKDOWN("Markdown", setOf("md", "markdown")),
    TEXT("Plain Text", setOf("txt", "csv", "json", "log")),
    IMAGE("Image", setOf("png", "jpg", "jpeg", "webp")),
}

@Serializable
enum class WritingTemplateType(val label: String, val category: String) {
    CV("CV / Resume", "Career"),
    COVER_LETTER("Cover Letter", "Career"),
    REPORT("Executive Report", "Operations"),
    RESEARCH("Research Paper", "Knowledge"),
    TECH_DOCS("Technical Documentation", "Engineering"),
    PROPOSAL("Project Proposal", "Strategy"),
    MANUSCRIPT("Book Manuscript", "Authoring"),
}

@Serializable
data class DocumentVersionRecord(
    val versionNumber: Int,
    val content: String,
    val changeSummary: String,
    val savedAt: Long,
)

@Serializable
data class DocumentRecord(
    val id: String,
    val title: String,
    val format: DocumentFormat,
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val content: String = "",
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val pageCount: Int? = null,
    val extractionNote: String = "",
    val isConfidential: Boolean = false,
    val linkedGoalId: String? = null,
    val linkedProjectId: String? = null,
    val relatedDocIds: List<String> = emptyList(),
    val versions: List<DocumentVersionRecord> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class DocumentExtractionResult(
    val format: DocumentFormat,
    val extractedText: String,
    val pageCount: Int? = null,
    val extractionNote: String = "",
)

data class DiffLine(
    val kind: DiffKind,
    val text: String,
)

enum class DiffKind { UNCHANGED, ADDED, REMOVED }

data class DocumentDiffReport(
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int,
    val lines: List<DiffLine>,
)

object DocumentIntelligenceEngine {
    const val MAX_FILE_BYTES: Long = 20L * 1024L * 1024L // 20 MB guard

    fun detectFormat(fileName: String, mimeType: String): DocumentFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            ext == "pdf" || mimeType.equals("application/pdf", ignoreCase = true) -> DocumentFormat.PDF
            ext == "docx" || mimeType.contains("wordprocessingml", ignoreCase = true) -> DocumentFormat.DOCX
            ext == "xlsx" || mimeType.contains("spreadsheetml", ignoreCase = true) -> DocumentFormat.XLSX
            ext == "pptx" || mimeType.contains("presentationml", ignoreCase = true) -> DocumentFormat.PPTX
            ext in setOf("md", "markdown") -> DocumentFormat.MARKDOWN
            ext in setOf("png", "jpg", "jpeg", "webp") || mimeType.startsWith("image/", ignoreCase = true) -> DocumentFormat.IMAGE
            else -> DocumentFormat.TEXT
        }
    }

    fun extractFromUri(context: Context, uri: Uri): Result<DocumentRecord> = runCatching {
        val resolver = context.contentResolver
        var fileName = "document.txt"
        var sizeBytes = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }
        val mimeType = resolver.getType(uri).orEmpty()
        require(sizeBytes <= MAX_FILE_BYTES) { "File exceeds 20 MB limit ($sizeBytes bytes)." }

        val bytes = resolver.openInputStream(uri)?.use { stream ->
            val buf = stream.readBytes()
            require(buf.size.toLong() <= MAX_FILE_BYTES) { "File exceeds 20 MB limit." }
            buf
        } ?: error("Unable to open selected document.")

        val format = detectFormat(fileName, mimeType)
        var pageCount: Int? = null
        if (format == DocumentFormat.PDF) {
            pageCount = runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                }
            }.getOrNull()
        }

        val extracted = extractFromBytes(
            bytes = bytes,
            fileName = fileName,
            mimeType = mimeType,
            pdfPageCountHint = pageCount,
        )

        val now = System.currentTimeMillis()
        val summary = summarizeText(extracted.extractedText)
        val keyPoints = extractKeyPoints(extracted.extractedText)
        DocumentRecord(
            id = UUID.randomUUID().toString(),
            title = fileName.substringBeforeLast('.').ifBlank { fileName },
            format = extracted.format,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            content = extracted.extractedText,
            summary = summary,
            keyPoints = keyPoints,
            pageCount = extracted.pageCount ?: pageCount,
            extractionNote = extracted.extractionNote,
            versions = listOf(
                DocumentVersionRecord(
                    versionNumber = 1,
                    content = extracted.extractedText,
                    changeSummary = "Initial import ($fileName)",
                    savedAt = now,
                ),
            ),
            createdAt = now,
            updatedAt = now,
        )
    }

    fun extractFromBytes(
        bytes: ByteArray,
        fileName: String,
        mimeType: String = "",
        pdfPageCountHint: Int? = null,
    ): DocumentExtractionResult {
        val format = detectFormat(fileName, mimeType)
        return when (format) {
            DocumentFormat.DOCX -> extractDocx(bytes)
            DocumentFormat.XLSX -> extractXlsx(bytes)
            DocumentFormat.PPTX -> extractPptx(bytes)
            DocumentFormat.PDF -> extractPdfFallback(bytes, pdfPageCountHint)
            DocumentFormat.IMAGE -> extractImageMetadata(bytes, fileName)
            DocumentFormat.MARKDOWN, DocumentFormat.TEXT -> {
                val text = String(bytes, StandardCharsets.UTF_8).trim()
                DocumentExtractionResult(
                    format = format,
                    extractedText = text,
                    extractionNote = "UTF-8 text extracted (${text.length} chars)",
                )
            }
        }
    }

    private fun extractDocx(bytes: ByteArray): DocumentExtractionResult {
        val paragraphs = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xml = zis.readBytes()
                    val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                        .newDocumentBuilder().parse(ByteArrayInputStream(xml))
                    val pNodes = doc.getElementsByTagNameNS("*", "p")
                    for (i in 0 until pNodes.length) {
                        val p = pNodes.item(i)
                        val tNodes = (p as? org.w3c.dom.Element)?.getElementsByTagNameNS("*", "t")
                        val sb = StringBuilder()
                        if (tNodes != null) {
                            for (j in 0 until tNodes.length) {
                                sb.append(tNodes.item(j).textContent)
                            }
                        }
                        val line = sb.toString().trim()
                        if (line.isNotEmpty()) paragraphs.add(line)
                    }
                    break
                }
                entry = zis.nextEntry
            }
        }
        val text = paragraphs.joinToString("\n\n")
        return DocumentExtractionResult(
            format = DocumentFormat.DOCX,
            extractedText = text,
            extractionNote = if (text.isBlank()) "DOCX contained no readable text nodes." else "Extracted ${paragraphs.size} paragraph(s) from word/document.xml.",
        )
    }

    private fun extractXlsx(bytes: ByteArray): DocumentExtractionResult {
        val sharedStrings = mutableListOf<String>()
        val sheetXmls = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name.equals("xl/sharedStrings.xml", ignoreCase = true)) {
                    val xml = zis.readBytes()
                    val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                        .newDocumentBuilder().parse(ByteArrayInputStream(xml))
                    val siNodes = doc.getElementsByTagNameNS("*", "si")
                    for (i in 0 until siNodes.length) {
                        val si = siNodes.item(i) as? org.w3c.dom.Element ?: continue
                        val tNodes = si.getElementsByTagNameNS("*", "t")
                        val sb = StringBuilder()
                        for (j in 0 until tNodes.length) sb.append(tNodes.item(j).textContent)
                        sharedStrings.add(sb.toString())
                    }
                } else if (name.startsWith("xl/worksheets/sheet", ignoreCase = true) && name.endsWith(".xml", ignoreCase = true)) {
                    sheetXmls[name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val out = StringBuilder()
        sheetXmls.entries.sortedBy { it.key }.forEach { (sheetName, xml) ->
            out.appendLine("## ${sheetName.substringAfterLast('/').substringBeforeLast('.')}")
            val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                .newDocumentBuilder().parse(ByteArrayInputStream(xml))
            val rows = doc.getElementsByTagNameNS("*", "row")
            for (r in 0 until rows.length) {
                val rowEl = rows.item(r) as? org.w3c.dom.Element ?: continue
                val cells = rowEl.getElementsByTagNameNS("*", "c")
                val rowVals = mutableListOf<String>()
                for (cIdx in 0 until cells.length) {
                    val cEl = cells.item(cIdx) as? org.w3c.dom.Element ?: continue
                    val type = cEl.getAttribute("t")
                    val vNodes = cEl.getElementsByTagNameNS("*", "v")
                    val rawVal = if (vNodes.length > 0) vNodes.item(0).textContent else ""
                    val cellText = when (type) {
                        "s" -> rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: rawVal
                        "inlineStr" -> cEl.getElementsByTagNameNS("*", "t").let { ts ->
                            if (ts.length > 0) ts.item(0).textContent else rawVal
                        }
                        else -> rawVal
                    }
                    if (cellText.isNotBlank()) rowVals.add(cellText.trim())
                }
                if (rowVals.isNotEmpty()) out.appendLine(rowVals.joinToString(" | "))
            }
            out.appendLine()
        }
        val finalText = out.toString().trim()
        return DocumentExtractionResult(
            format = DocumentFormat.XLSX,
            extractedText = finalText,
            pageCount = sheetXmls.size,
            extractionNote = "Extracted ${sheetXmls.size} worksheet(s) (${sharedStrings.size} shared strings).",
        )
    }

    private fun extractPptx(bytes: ByteArray): DocumentExtractionResult {
        val slides = linkedMapOf<Int, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val m = Regex("""ppt/slides/slide(\d+)\.xml""", RegexOption.IGNORE_CASE).matchEntire(entry.name)
                if (m != null) {
                    val slideNum = m.groupValues[1].toIntOrNull() ?: 0
                    val xml = zis.readBytes()
                    val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                        .newDocumentBuilder().parse(ByteArrayInputStream(xml))
                    val tNodes = doc.getElementsByTagNameNS("*", "t")
                    val lines = mutableListOf<String>()
                    for (i in 0 until tNodes.length) {
                        val txt = tNodes.item(i).textContent?.trim().orEmpty()
                        if (txt.isNotEmpty()) lines.add(txt)
                    }
                    slides[slideNum] = lines.joinToString("\n")
                }
                entry = zis.nextEntry
            }
        }
        val text = slides.entries.sortedBy { it.key }.joinToString("\n\n") { (num, body) ->
            "### Slide $num\n$body"
        }
        return DocumentExtractionResult(
            format = DocumentFormat.PPTX,
            extractedText = text,
            pageCount = slides.size,
            extractionNote = "Extracted ${slides.size} slide(s) from PPTX archive.",
        )
    }

    private fun extractPdfFallback(bytes: ByteArray, pageCountHint: Int?): DocumentExtractionResult {
        val rawLatin = String(bytes, StandardCharsets.ISO_8859_1)
        val estimatedPages = pageCountHint ?: Regex("""/Type\s*/Page\b""").findAll(rawLatin).count().coerceAtLeast(1)
        // Extract uncompressed PDF literal text strings between BT ... ET or (...) Tj/TJ operators
        val literalMatches = Regex("""\(([\x20-\x7E]{3,200})\)""").findAll(rawLatin)
            .map { match ->
                match.groupValues[1]
                    .replace("\\(", "(")
                    .replace("\\)", ")")
                    .replace("\\\\", "\\")
                    .trim()
            }
            .filter { s -> s.any { it.isLetter() } && !s.startsWith("Adobe", ignoreCase = true) }
            .distinct()
            .take(250)
            .toList()

        val text = literalMatches.joinToString(" ")
        val note = if (text.isBlank()) {
            "PDF detected ($estimatedPages page(s)); compressed/scanned streams contain no uncompressed ASCII literals. Add notes or AI summary manually."
        } else {
            "PDF ($estimatedPages page(s)): extracted uncompressed text literals."
        }
        return DocumentExtractionResult(
            format = DocumentFormat.PDF,
            extractedText = text,
            pageCount = estimatedPages,
            extractionNote = note,
        )
    }

    private fun extractImageMetadata(bytes: ByteArray, fileName: String): DocumentExtractionResult {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val dims = if (opts.outWidth > 0 && opts.outHeight > 0) "${opts.outWidth}x${opts.outHeight}px" else "unknown dimensions"
        return DocumentExtractionResult(
            format = DocumentFormat.IMAGE,
            extractedText = "[Image: $fileName · $dims · ${bytes.size / 1024} KB]",
            extractionNote = "Image metadata extracted ($dims). Local OCR is not bundled; type or paste transcript/caption below.",
        )
    }

    fun summarizeText(text: String, maxSentences: Int = 3): String {
        val clean = text.replace(Regex("""\s+"""), " ").trim()
        if (clean.isEmpty()) return ""
        val sentences = clean.split(Regex("""(?<=[.!?])\s+""")).filter { it.length >= 16 }
        if (sentences.isEmpty()) return clean.take(220)
        return sentences.take(maxSentences).joinToString(" ").take(360)
    }

    fun extractKeyPoints(text: String, maxPoints: Int = 5): List<String> {
        val lines = text.lines()
            .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("### ").removePrefix("## ").removePrefix("# ") }
            .filter { it.length in 10..160 }
        return lines.distinct().take(maxPoints)
    }

    fun computeLineDiff(previous: String, current: String): DocumentDiffReport {
        val a = if (previous.isEmpty()) emptyList() else previous.lines()
        val b = if (current.isEmpty()) emptyList() else current.lines()
        val m = a.size
        val n = b.size
        val lcs = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                lcs[i][j] = if (a[i] == b[j]) lcs[i + 1][j + 1] + 1 else max(lcs[i + 1][j], lcs[i][j + 1])
            }
        }
        val lines = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        var added = 0
        var removed = 0
        var unchanged = 0
        while (i < m && j < n) {
            when {
                a[i] == b[j] -> {
                    lines.add(DiffLine(DiffKind.UNCHANGED, a[i]))
                    unchanged++
                    i++
                    j++
                }
                lcs[i + 1][j] >= lcs[i][j + 1] -> {
                    lines.add(DiffLine(DiffKind.REMOVED, a[i]))
                    removed++
                    i++
                }
                else -> {
                    lines.add(DiffLine(DiffKind.ADDED, b[j]))
                    added++
                    j++
                }
            }
        }
        while (i < m) {
            lines.add(DiffLine(DiffKind.REMOVED, a[i++]))
            removed++
        }
        while (j < n) {
            lines.add(DiffLine(DiffKind.ADDED, b[j++]))
            added++
        }
        return DocumentDiffReport(added, removed, unchanged, lines)
    }

    fun searchDocuments(
        docs: List<DocumentRecord>,
        query: String,
        includeConfidential: Boolean = false,
    ): List<DocumentRecord> {
        val visible = if (includeConfidential) docs else docs.filterNot { it.isConfidential }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return visible
        val tokens = q.split(Regex("""\s+""")).filter { it.isNotBlank() }
        return visible.mapNotNull { doc ->
            val hay = "${doc.title} ${doc.summary} ${doc.tags.joinToString(" ")} ${doc.content}".lowercase()
            val score = tokens.count { tok -> hay.contains(tok) }
            if (score > 0) doc to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    fun buildTemplateDraft(type: WritingTemplateType, titleHint: String): String {
        val subject = titleHint.trim().ifBlank { type.label }
        return when (type) {
            WritingTemplateType.CV -> """
                # $subject — Curriculum Vitae
                
                ## Professional Summary
                Results-oriented engineer/specialist focused on measurable delivery, reliability, and cross-functional leadership.
                
                ## Core Competencies
                - Architecture & Systems Design
                - Execution & Delivery Metrics
                
                ## Experience
                ### Role Title — Organization (Year–Present)
                - Delivered [measurable outcome %] by implementing [system/initiative].
                
                ## Education & Certifications
                - Degree / Certification — Institution (Year)
            """.trimIndent()

            WritingTemplateType.COVER_LETTER -> """
                # Cover Letter — $subject
                
                Dear Hiring Committee,
                
                I am writing to express my strong interest in **$subject**. Over my recent work, I have built reliable, outcome-driven systems matching your core requirements.
                
                ### Key Alignment
                - Proven impact in [domain]
                - Strong ownership from architecture through production verification
                
                Thank you for your time and consideration.
                
                Sincerely,
                [Your Name]
            """.trimIndent()

            WritingTemplateType.REPORT -> """
                # Executive Report: $subject
                
                ## 1. Executive Summary
                - Current status, headline metrics, and primary recommendation.
                
                ## 2. Key Findings & Evidence
                - Metric / Observation 1
                - Metric / Observation 2
                
                ## 3. Risks & Mitigations
                - Risk -> Owner -> Mitigation step
                
                ## 4. Next Actions
                - Action item | Owner | Due date
            """.trimIndent()

            WritingTemplateType.RESEARCH -> """
                # Research Paper: $subject
                
                ## Abstract
                Concise problem statement, methodology, primary finding, and implication.
                
                ## 1. Research Questions & Hypotheses
                - H1: ...
                
                ## 2. Methodology & Evidence Sources
                - Dataset / primary literature / evaluation criteria.
                
                ## 3. Analysis & Limitations
                - Results vs. alternative interpretations.
                
                ## 4. References
                1. Author (Year). Title. Source.
            """.trimIndent()

            WritingTemplateType.TECH_DOCS -> """
                # Technical Specification: $subject
                
                ## Overview & Scope
                Purpose, non-goals, and system boundaries.
                
                ## Architecture & Data Flow
                - Component responsibilities
                - State & storage guarantees
                
                ## API / Interface Contracts
                - Endpoint / Function signature, inputs, error modes
                
                ## Security, Rollback & Verification
                - Auth/encryption requirements
                - Rollback procedure & test plan
            """.trimIndent()

            WritingTemplateType.PROPOSAL -> """
                # Project Proposal: $subject
                
                ## Problem Statement
                What bottleneck or opportunity this proposal addresses.
                
                ## Proposed Solution & Deliverables
                - Deliverable 1 (Milestone)
                - Deliverable 2 (Milestone)
                
                ## Resource Budget (Time, Money, Attention, Energy)
                - Timeline: [X weeks]
                - Success Criteria: [quantifiable metric]
            """.trimIndent()

            WritingTemplateType.MANUSCRIPT -> """
                # $subject — Book Manuscript
                
                ## Chapter 1: The Core Premise
                Opening scene or thesis hook.
                
                ### Key Concept
                Explain the central mental model clearly with concrete examples.
                
                ### Chapter Takeaway & Reader Action
                - Prompt or exercise for the reader.
            """.trimIndent()
        }
    }

    fun exportAsMarkdown(doc: DocumentRecord): String = buildString {
        appendLine("# ${doc.title}")
        appendLine("> Format: ${doc.format.label} | Version: ${doc.versions.size} | Confidential: ${doc.isConfidential}")
        if (doc.tags.isNotEmpty()) appendLine("> Tags: ${doc.tags.joinToString(", ")}")
        appendLine()
        if (doc.summary.isNotBlank()) {
            appendLine("## Summary")
            appendLine(doc.summary)
            appendLine()
        }
        appendLine("## Content")
        appendLine(doc.content)
    }
}
