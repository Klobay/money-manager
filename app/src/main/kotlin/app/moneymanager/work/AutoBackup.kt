package app.moneymanager.work

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.moneymanager.data.FinanceRepository
import java.time.LocalDate

object AutoBackup {
    private const val KEEP = 14
    private const val PREFIX = "MoneyManager_Auto_"
    private val pattern = Regex("""MoneyManager_Auto_\d{4}-\d{2}-\d{2}\.json""")

    fun folderName(uri: String): String = runCatching {
        DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').substringAfterLast('/').ifEmpty { null }
    }.getOrNull() ?: "Chosen folder"

    suspend fun run(context: Context, repo: FinanceRepository, folder: String): Boolean {
        if (!repo.hasUserData()) return false
        val resolver = context.contentResolver
        val tree = Uri.parse(folder)
        val root = DocumentsContract.getTreeDocumentId(tree)
        val files = HashMap<String, String>()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, root)
        checkNotNull(
            resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
        ) { "Folder is not available" }.use { c -> while (c.moveToNext()) c.getString(1)?.let { if (pattern.matches(it)) files[it] = c.getString(0) } }

        val name = "$PREFIX${LocalDate.now()}.json"
        val target = files[name]?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it) }
            ?: checkNotNull(DocumentsContract.createDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, root), "application/json", name)) { "Could not create the file" }
        val bytes = repo.exportBackupText().toByteArray()
        checkNotNull(resolver.openOutputStream(target, "wt")).use { it.write(bytes) }
        val written = checkNotNull(resolver.openInputStream(target)).use { it.readBytes() }
        check(written.contentEquals(bytes)) { "The backup file is incomplete" }

        (files.keys - name).sortedDescending().drop(KEEP - 1).forEach { old ->
            runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, files.getValue(old))) }
        }
        return true
    }
}
