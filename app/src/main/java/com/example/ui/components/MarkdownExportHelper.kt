package com.example.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.Normalizer

object MarkdownExportHelper {

    fun safeFileName(prefix: String, rawName: String): String {
        val normalized = Normalizer.normalize(rawName, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("\\.[a-zA-Z0-9]{2,5}$"), "")
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "video" }
        return "${prefix}_${normalized}.md"
    }

    fun shareMarkdownFile(
        context: Context,
        fileName: String,
        markdown: String,
    ) {
        runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            exportsDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(10)
                ?.forEach { it.delete() }

            val safeName = if (fileName.endsWith(".md")) fileName else "$fileName.md"
            val outFile = File(exportsDir, safeName)
            outFile.writeText(markdown, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/markdown"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, safeName)
                putExtra(Intent.EXTRA_TITLE, safeName)
                clipData = ClipData.newRawUri(safeName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Enviar arquivo .md").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(
                context,
                "Não foi possível gerar o arquivo .md para envio.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun saveMarkdownToUri(
        context: Context,
        uri: Uri,
        markdown: String,
        fileName: String,
    ) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(markdown.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("OutputStream indisponível")
            Toast.makeText(
                context,
                "Arquivo $fileName salvo!",
                Toast.LENGTH_SHORT,
            ).show()
        }.onFailure {
            Toast.makeText(
                context,
                "Não foi possível salvar o arquivo .md.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
