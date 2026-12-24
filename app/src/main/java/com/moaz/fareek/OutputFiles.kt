package com.moaz.fareek

import android.content.Context
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** بيحفظ الكود النهائي كملفات حقيقية في مخزن التطبيق، وينفع تفتحها أو تبعتها. */
object OutputFiles {

    data class Saved(val report: File, val code: File)

    fun dir(ctx: Context): File {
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

    fun save(ctx: Context, task: String, code: String): Saved {
        val d = dir(ctx)
        val s = stamp()
        val ext = extFor(code)
        val codeFile = File(d, "fareek-$s.$ext")
        codeFile.writeText(code)
        val report = File(d, "fareek-$s.md")
        report.writeText(
            buildString {
                append("# فريق — نتيجة\n\n")
                append("**المهمة:** ").append(task.trim()).append("\n\n")
                append("**ملف الكود:** `").append(codeFile.name).append("`\n\n")
                append("## الكود\n\n```").append(ext).append("\n").append(code).append("\n```\n")
            }
        )
        return Saved(report, codeFile)
    }

    fun uri(ctx: Context, f: File) = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    fun mime(f: File): String = when (f.extension.lowercase()) {
        "html" -> "text/html"
        "md", "txt", "py", "kt", "java", "js", "c", "sql", "php", "dart" -> "text/plain"
        else -> "application/octet-stream"
    }
}
