package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocksTest {

    @Test fun singleBlockUsesLanguage() {
        val code = "```python\nprint(1)\n```"
        val blocks = OutputFiles.parseBlocks(code)
        assertEquals(1, blocks.size)
        assertEquals("main.py", blocks[0].name)
        assertEquals("print(1)", blocks[0].body)
    }

    @Test fun filenameFromTextBeforeBlock() {
        val code = "الملف الأول: app.js\n```javascript\nconsole.log(1)\n```"
        val blocks = OutputFiles.parseBlocks(code)
        assertEquals("app.js", blocks[0].name)
    }

    @Test fun filenameFromFirstLineComment() {
        val code = "```\n// index.html\n<h1>hi</h1>\n```"
        val blocks = OutputFiles.parseBlocks(code)
        assertEquals("index.html", blocks[0].name)
    }

    @Test fun twoBlocksGetDistinctNames() {
        val code = "```python\nprint(1)\n```\nوالتاني:\n```js\nconsole.log(2)\n```"
        val blocks = OutputFiles.parseBlocks(code)
        assertEquals(2, blocks.size)
        assertEquals("main.py", blocks[0].name)
        assertEquals("part2.js", blocks[1].name)
    }

    @Test fun noFenceStillMakesOneFile() {
        val blocks = OutputFiles.parseBlocks("def hello():\n    print('hi')")
        assertEquals(1, blocks.size)
        assertEquals("main.py", blocks[0].name)
    }

    @Test fun emptyInputMakesNothing() {
        assertTrue(OutputFiles.parseBlocks("").isEmpty())
        assertTrue(OutputFiles.parseBlocks("   ").isEmpty())
    }

    @Test fun emptyBlockSkipped() {
        val blocks = OutputFiles.parseBlocks("```python\n```\n```js\nvar a=1\n```")
        assertEquals(1, blocks.size)
        assertEquals("part2.js", blocks[0].name)
    }

    @Test fun unsafePathsSanitised() {
        assertEquals("etc/passwd.txt", OutputFiles.sanitize("/etc/passwd.txt"))
        assertEquals("a/b.py", OutputFiles.sanitize("../../a/b.py"))
        assertEquals("main.txt", OutputFiles.sanitize(""))
    }

    @Test fun duplicateNamesGetSuffix() {
        val names = OutputFiles.uniqueNames(listOf("main.py", "main.py", "main.py"))
        assertEquals(listOf("main.py", "main-2.py", "main-3.py"), names)
    }

    @Test fun extensionDetection() {
        assertEquals("py", OutputFiles.extFor("def f():\n    return 1"))
        assertEquals("kt", OutputFiles.extFor("fun main() { val x = 1 }"))
        assertEquals("html", OutputFiles.extFor("<!doctype html><html></html>"))
    }
}
