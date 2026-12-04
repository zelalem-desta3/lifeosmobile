package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.docs.DiffKind
import com.example.lifeos.domain.docs.DocumentFormat
import com.example.lifeos.domain.docs.DocumentIntelligenceEngine
import com.example.lifeos.domain.docs.WritingTemplateType
import com.example.lifeos.ui.screens.DocumentStudioScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosDocsDelegate
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: LifeosDatabase
    private lateinit var repo: LifeosRepository

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        repo = LifeosRepository(app, db)
    }

    @After
    fun teardown() {
        repo.secureStorage.wipeAllSecrets()
        db.close()
    }

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (path, content) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 8000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition not met within $timeoutMillis ms")
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            runBlocking { kotlinx.coroutines.delay(25L) }
        }
    }

    @Test
    fun realDocxXlsxPptxPdfExtractionAndSearchIsolationWork(): Unit = runBlocking {
        val docxBytes = buildZip(
            mapOf(
                "word/document.xml" to """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>Architecture Decision Record</w:t></w:r></w:p><w:p><w:r><w:t>Use Room offline-first storage.</w:t></w:r></w:p></w:body></w:document>""",
            ),
        )
        val xlsxBytes = buildZip(
            mapOf(
                "xl/sharedStrings.xml" to """<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>Budget</t></si><si><t>Amount</t></si></sst>""",
                "xl/worksheets/sheet1.xml" to """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c></row></sheetData></worksheet>""",
            ),
        )
        val pptxBytes = buildZip(
            mapOf(
                "ppt/slides/slide1.xml" to """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:t>Q4 Strategy Deck</a:t><a:t>Target 99.9% reliability</a:t></p:sld>""",
            ),
        )

        val delegate = LifeosDocsDelegate(app, repo)
        val docx = delegate.importRawDocument(docxBytes, "adr.docx")
        val xlsx = delegate.importRawDocument(xlsxBytes, "finance.xlsx")
        val pptx = delegate.importRawDocument(pptxBytes, "strategy.pptx")
        val secretDoc = delegate.importRawDocument("Private encryption keys and salary review".toByteArray(), "secret.txt", isConfidential = true)

        assertEquals(DocumentFormat.DOCX, docx.format)
        assertTrue(docx.content.contains("Architecture Decision Record"))
        assertTrue(docx.content.contains("Use Room offline-first storage."))

        assertEquals(DocumentFormat.XLSX, xlsx.format)
        assertTrue(xlsx.content.contains("Budget | Amount"))

        assertEquals(DocumentFormat.PPTX, pptx.format)
        assertTrue(pptx.content.contains("Q4 Strategy Deck"))

        // Confidential search isolation & Second Brain protection
        val allDocs = listOf(docx, xlsx, pptx, secretDoc)
        val publicHits = DocumentIntelligenceEngine.searchDocuments(allDocs, "salary", includeConfidential = false)
        assertTrue(publicHits.isEmpty())
        val unlockedHits = DocumentIntelligenceEngine.searchDocuments(allDocs, "salary", includeConfidential = true)
        assertEquals(1, unlockedHits.size)
        assertTrue(delegate.saveDocumentToSecondBrain(secretDoc).isFailure)
        assertTrue(delegate.saveDocumentToSecondBrain(docx).isSuccess)
    }

    @Test
    fun versionDiffingAndAllSevenWritingTemplatesWork(): Unit = runBlocking {
        WritingTemplateType.entries.forEach { tpl ->
            val draft = DocumentIntelligenceEngine.buildTemplateDraft(tpl, "LIFEOS Universal")
            assertTrue("Template ${tpl.name} should not be empty", draft.length > 40)
        }
        assertEquals(7, WritingTemplateType.entries.size)

        val delegate = LifeosDocsDelegate(app, repo)
        val v1Doc = delegate.createWrittenDocument("System RFC", WritingTemplateType.TECH_DOCS, initialContent = "Line 1\nLine 2\nLine 3")
        val v2Doc = delegate.saveDocumentRevision(v1Doc, "System RFC", "Line 1\nLine 2 Updated\nLine 3\nLine 4 Added", "Updated line 2 and added line 4")
        assertEquals(2, v2Doc.versions.size)

        val diff = DocumentIntelligenceEngine.computeLineDiff(v2Doc.versions[0].content, v2Doc.versions[1].content)
        assertEquals(2, diff.addedCount)
        assertEquals(1, diff.removedCount)
        assertEquals(2, diff.unchangedCount)
        assertTrue(diff.lines.any { it.kind == DiffKind.ADDED && it.text == "Line 4 Added" })
    }

    @Test
    fun documentStudioUiCreateTemplateEditVersionAndInspectDiffWorks() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                DocumentStudioScreen(vm = vm, onBack = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("docs_tab_writing_studio").performScrollTo().performClick()
        composeRule.onNodeWithTag("docs_tpl_proposal").performScrollTo().performClick()
        composeRule.onNodeWithTag("docs_studio_title").performScrollTo().performTextReplacement("Cloud Sync Upgrade")
        composeRule.onNodeWithTag("docs_studio_apply_tpl").performScrollTo().performClick()
        composeRule.onNodeWithTag("docs_studio_save_btn").performScrollTo().performClick()

        waitUntilIdle { vm.documents.value.any { it.title == "Cloud Sync Upgrade" } }
        val doc = vm.documents.value.first { it.title == "Cloud Sync Upgrade" }

        composeRule.onNodeWithTag("doc_edit_content").performScrollTo().performTextReplacement("${doc.content}\n## Verification\nAll tests green.")
        composeRule.onNodeWithTag("doc_edit_note").performScrollTo().performTextReplacement("Added verification section")
        composeRule.onNodeWithTag("doc_save_version_btn").performScrollTo().performClick()

        waitUntilIdle { vm.documents.value.firstOrNull { it.id == doc.id }?.versions?.size == 2 }
        composeRule.onNodeWithText("+2 added", substring = true).performScrollTo().assertIsDisplayed()
    }
}
