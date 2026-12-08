package io.github.ghoshm21.lauschter.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

/**
 * Folders read through Android's folder picker (Storage Access Framework), used on Android 11+.
 * The user grants the app one folder once; everything inside it is readable without any storage
 * or media permission. One query per folder lists all its children with sizes and dates.
 */
class DocumentSource(context: Context, private val treeUri: Uri) : LibrarySource {
    private val resolver = context.contentResolver

    /** Node id → document id, filled while listing (the scanner only sees path-like ids). */
    private val documentIds = HashMap<String, String>()

    override val root: Node = run {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val id = DocumentPaths.pathFor(docId)
        documentIds[id] = docId
        Node(
            id = id,
            name = id.substringAfterLast('/'),
            isDir = true,
            size = 0L,
            modified = 0L,
            uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString(),
        )
    }

    override fun children(dir: Node): List<Node> {
        val parentDocId = documentIds[dir.id] ?: return emptyList()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val nodes = mutableListOf<Node>()
        resolver.query(childrenUri, COLUMNS, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val docId = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val isDir = c.getString(2) == Document.MIME_TYPE_DIR
                // Child ids from the picker are path-like for local storage; keep the parent's path as
                // a fallback base for providers whose ids aren't.
                val mapped = DocumentPaths.pathFor(docId)
                val id = if (mapped.startsWith("doc:")) "${dir.id}/$name" else mapped
                documentIds[id] = docId
                nodes += Node(
                    id = id,
                    name = name,
                    isDir = isDir,
                    size = if (c.isNull(3)) 0L else c.getLong(3),
                    modified = if (c.isNull(4)) 0L else c.getLong(4),
                    uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString(),
                )
            }
        }
        return nodes
    }

    private companion object {
        val COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )
    }
}
