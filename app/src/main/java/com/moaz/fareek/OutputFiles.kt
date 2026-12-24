package com.moaz.fareek

import android.content.Context
import androidx.core.content.FileProvider
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class OutFile(val name: String, val path: String, val size: Long)

data class RunOut(val dir: String, val files: List<OutFile>, val zip: String, val report: String)

/**
 * بيحوّل رد المبرمج لملفات حقيقية: كل بلوك كود ملف بامتداده، وبعدها ZIP للرن كله.
 * مفيش اعتماد على تطبيق جيمناي إنه يصدّر حاجة — فريق هو اللي بيكتب الملفات.
 */
object OutputFiles {

    private val fence = Regex("```([A-Za-z0-9_+#.-]*)[ \\t]*\\n([\\s\\S]*?)```")
    private val nameRe = Regex(
        "([A-Za-z0-9_][A-Za-z0-9_./-]*\\.(?:kt|kts|java|py|js|jsx|ts|tsx|html|css|scss|json|xml|md|dart|c|h|cpp|hpp|sql|php|sh|yml|yaml|gradle|txt|rs|go|swift|cs|rb))"
    )

    private val langExt = mapOf(
        "kotlin" to "kt", "kt" to "kt", "kts" to "kts", "java" to "java", "python" to "py", "py" to "py",
        "javascript" to "js", "js" to "js", "jsx" to "jsx", "typescript" to "ts", "ts" to "ts", "tsx" to "tsx",
        "html" to "html", "css" to "css", "scss" to "scss", "json" to "json", "xml" to "xml", "markdown" to "md",
        "md" to "md", "dart" to "dart", "c" to "c", "cpp" to "cpp", "c++" to "cpp", "h" to "h", "sql" to "sql",
        "php" to "php", "bash" to "sh", "sh" to "sh", "shell" to "sh", "yml" to "yml", "yaml" to "yaml",
        "gradle" to "gradle", "rust" to "rs", "rs" to "rs", "go" to "go", "swift" to "swift", "csharp" to "cs",
        "cs" to "cs", "ruby" to "rb", "rb" to "rb", "text" to "txt", "txt" to "txt"
    )

    fun root(ctx: Context): File {
        val base = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val d = File(base, "fareek")
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

    fun extFor(code: String): String {
        val t = code.lowercase()
        return when {
            t.contains("<?php") -> "php"
            t.contains("<html") -> "html"
            t.contains("#include") || t.contains("int main(") -> "c"
            t.contains("void main") || t.contains("dart:") -> "dart"
            t.contains("fun ") && (t.contains("val ") || t.contains("package ")) -> "kt"
            t.contains("public class") || t.contains("import java.") -> "java"
            t.contains("def ") && t.contains(":") -> "py"
            t.contains("function ") || t.contains("const ") -> "js"
            t.contains("select ") && t.contains(" from ") -> "sql"
            else -> "txt"
        }
    }

    data class Block(val name: String, val body: String)

    fun parseBlocks(code: String): List<Block> {
        val out = ArrayList<Block>()
        val matches = fence.findAll(code).toList()
        if (matches.isEmpty()) {
            val body = code.trim()
            if (body.isNotEmpty()) out.add(Block("main.${extFor(body)}", body))
            return out
        }
        matches.forEachIndexed { i, m ->
            val lang = m.groupValues[1].lowercase()
            val body = m.groupValues[2].trim()
            if (body.isBlank()) return@forEachIndexed
            val before = code.substring(0, m.range.first).takeLast(300)
            val fromBefore = nameRe.find(before)?.value
            val fromBody = nameRe.find(body.lines().take(3).joinToString("\n"))?.value
            val ext = langExt[lang] ?: extFor(body)
            val fallback = if (i == 0) "main.$ext" else "part${i + 1}.$ext"
            out.add(Block(sanitize(fromBefore ?: fromBody ?: fallback), body))
        }
        return out
    }

    /** بيمنع إن ملفين ياخدوا نفس الاسم. */
    internal fun uniqueNames(names: List<String>): List<String> {
        val used = HashSet<String>()
        val out = ArrayList<String>()
        for (n in names) {
            var name = n
            var k = 2
            while (used.contains(name)) {
                val dot = n.lastIndexOf('.')
                name = if (dot > 0) n.substring(0, dot) + "-$k" + n.substring(dot) else "$n-$k"
                k++
            }
            used.add(name)
            out.add(name)
        }
        return out
    }

    internal fun sanitize(name: String): String {
        var n = name.replace('\\', '/').trim()
        while (n.startsWith("/")) n = n.substring(1)
        n = n.split("/").filter { it.isNotBlank() && it != ".." && it != "." }.joinToString("/")
        return if (n.isBlank()) "main.txt" else n
    }

    fun saveRun(ctx: Context, task: String, code: String): RunOut {
        val base = root(ctx)
        val s = stamp()
        val dir = File(base, "run-$s")
        if (!dir.exists()) dir.mkdirs()

        val blocks = parseBlocks(code)
        val written = ArrayList<File>()
        val names = uniqueNames(blocks.map { it.name })
        for ((i, b) in blocks.withIndex()) {
            val name = names[i]
            val f = File(dir, name)
            f.parentFile?.mkdirs()
            f.writeText(b.body)
            written.add(f)
        }
        if (written.isEmpty()) {
            val f = File(dir, "main.txt")
            f.writeText(code)
            written.add(f)
        }

        val report = File(dir, "README.md")
        report.writeText(
            buildString {
                append("# فريق — نتيجة\n\n")
                append("**المهمة:** ").append(task.trim()).append("\n\n")
                append("## الملفات\n\n")
                for (f in written) {
                    append("- `").append(f.relativeTo(dir).path).append("` — ").append(human(f.length())).append("\n")
                }
                append("\n## النص الأصلي من المبرمج\n\n")
                append(code)
                append("\n")
            }
        )

        val zip = File(base, "fareek-$s.zip")
        zipInto(dir, written + report, zip)

        return RunOut(
            dir = dir.absolutePath,
            files = written.map { OutFile(it.relativeTo(dir).path, it.absolutePath, it.length()) },
            zip = zip.absolutePath,
            report = report.absolutePath
        )
    }

    internal fun zipInto(dir: File, files: List<File>, out: File) {
        ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { zos ->
            for (f in files) {
                val entry = ZipEntry(f.relativeTo(dir).path)
                zos.putNextEntry(entry)
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    fun human(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f ميجا", bytes / 1048576.0)
        bytes >= 1024 -> String.format(Locale.US, "%.1f كيلو", bytes / 1024.0)
        else -> "$bytes بايت"
    }

    fun uri(ctx: Context, f: File) = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    fun mime(f: File): String = when (f.extension.lowercase()) {
        "html" -> "text/html"
        "zip" -> "application/zip"
        "md", "txt", "py", "kt", "java", "js", "ts", "json", "xml", "c", "sql", "php", "dart", "sh", "yml" -> "text/plain"
        else -> "application/octet-stream"
    }
}
