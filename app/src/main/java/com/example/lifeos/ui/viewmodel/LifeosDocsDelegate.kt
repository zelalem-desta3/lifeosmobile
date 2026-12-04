package com.example.lifeos.ui.viewmodel

import android.app.Application
import android.net.Uri
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.docs.DocumentFormat
import com.example.lifeos.domain.docs.DocumentIntelligenceEngine
import com.example.lifeos.domain.docs.DocumentRecord
import com.example.lifeos.domain.docs.DocumentVersionRecord
import com.example.lifeos.domain.docs.WritingTemplateType
import java.util.UUID

class LifeosDocsDelegate(
    private val app: Application,
    private val repo: LifeosRepository,
) {
    suspend fun importDocumentFromUri(uri: Uri, isConfidential: Boolean = false): Result<DocumentRecord> {
        val res = DocumentIntelligenceEngine.extractFromUri(app, uri)
        res.onSuccess { doc ->
            val finalDoc = doc.copy(isConfidential = isConfidential)
            repo.store.put("documents", finalDoc.id, finalDoc, finalDoc.createdAt)
            repo.store.logAudit("docs", "info", "Imported ${finalDoc.format.label}: ${finalDoc.title} (${finalDoc.sizeBytes} bytes)")
        }
        return res
    }

    suspend fun importRawDocument(
        bytes: ByteArray,
        fileName: String,
        mimeType: String = "",
        isConfidential: Boolean = false,
        tags: List<String> = emptyList(),
    ): DocumentRecord {
        val extracted = DocumentIntelligenceEngine.extractFromBytes(bytes, fileName, mimeType)
        val now = System.currentTimeMillis()
        val doc = DocumentRecord(
            id = UUID.randomUUID().toString(),
            title = fileName.substringBeforeLast('.').ifBlank { fileName },
            format = extracted.format,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            content = extracted.extractedText,
            summary = DocumentIntelligenceEngine.summarizeText(extracted.extractedText),
            keyPoints = DocumentIntelligenceEngine.extractKeyPoints(extracted.extractedText),
            tags = tags,
            pageCount = extracted.pageCount,
            extractionNote = extracted.extractionNote,
            isConfidential = isConfidential,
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
        repo.store.put("documents", doc.id, doc, now)
        return doc
    }

    suspend fun createWrittenDocument(
        title: String,
        template: WritingTemplateType? = null,
        initialContent: String? = null,
        isConfidential: Boolean = false,
        tags: List<String> = emptyList(),
        linkedGoalId: String? = null,
    ): DocumentRecord {
        val now = System.currentTimeMillis()
        val body = initialContent?.takeIf { it.isNotBlank() }
            ?: template?.let { DocumentIntelligenceEngine.buildTemplateDraft(it, title) }
            ?: ""
        val cleanTitle = title.trim().ifBlank { template?.label ?: "Untitled Document" }
        val doc = DocumentRecord(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            format = DocumentFormat.MARKDOWN,
            fileName = "${cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_")}.md",
            mimeType = "text/markdown",
            sizeBytes = body.toByteArray().size.toLong(),
            content = body,
            summary = DocumentIntelligenceEngine.summarizeText(body),
            keyPoints = DocumentIntelligenceEngine.extractKeyPoints(body),
            tags = (tags + listOfNotNull(template?.category)).distinct(),
            isConfidential = isConfidential,
            linkedGoalId = linkedGoalId,
            versions = listOf(
                DocumentVersionRecord(
                    versionNumber = 1,
                    content = body,
                    changeSummary = template?.let { "Created from ${it.label} template" } ?: "Created document",
                    savedAt = now,
                ),
            ),
            createdAt = now,
            updatedAt = now,
        )
        repo.store.put("documents", doc.id, doc, now)
        return doc
    }

    suspend fun saveDocumentRevision(
        doc: DocumentRecord,
        newTitle: String,
        newContent: String,
        changeSummary: String,
        isConfidential: Boolean = doc.isConfidential,
        tags: List<String> = doc.tags,
        linkedGoalId: String? = doc.linkedGoalId,
        relatedDocIds: List<String> = doc.relatedDocIds,
    ): DocumentRecord {
        val now = System.currentTimeMillis()
        val nextVerNum = (doc.versions.maxOfOrNull { it.versionNumber } ?: doc.versions.size) + 1
        val nextVersions = if (newContent != doc.content) {
            doc.versions + DocumentVersionRecord(
                versionNumber = nextVerNum,
                content = newContent,
                changeSummary = changeSummary.trim().ifBlank { "Revision $nextVerNum" },
                savedAt = now,
            )
        } else {
            doc.versions
        }
        val updated = doc.copy(
            title = newTitle.trim().ifBlank { doc.title },
            content = newContent,
            sizeBytes = newContent.toByteArray().size.toLong(),
            summary = DocumentIntelligenceEngine.summarizeText(newContent),
            keyPoints = DocumentIntelligenceEngine.extractKeyPoints(newContent),
            isConfidential = isConfidential,
            tags = tags,
            linkedGoalId = linkedGoalId,
            relatedDocIds = relatedDocIds,
            versions = nextVersions,
            updatedAt = now,
        )
        repo.store.put("documents", updated.id, updated, updated.createdAt)
        return updated
    }

    suspend fun saveDocumentToSecondBrain(doc: DocumentRecord): Result<String> {
        if (doc.isConfidential) {
            return Result.failure(SecurityException("Confidential documents cannot be exported to public Second Brain notes."))
        }
        val noteId = UUID.randomUUID().toString()
        val rec = FeatureRecord(
            id = noteId,
            fields = mapOf(
                "title" to doc.title,
                "note" to doc.summary.ifBlank { doc.content.take(400) },
                "tags" to (doc.tags + doc.format.label).distinct().joinToString(", "),
                "source" to "Document Studio",
            ),
            status = "Active",
        )
        repo.store.put("knowledge_notes", noteId, rec)
        return Result.success(noteId)
    }

    suspend fun deleteDocument(id: String) = repo.store.remove(id)
}
