package com.webtoepub.epub

import com.webtoepub.data.model.Article
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class EpubBuilderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val articles = listOf(
        Article(
            url = "https://example.com/a",
            title = "第一章 测试",
            contentHtml = "<p>这是正文段落。</p><img src=\"https://example.com/img.png\" alt=\"图\">",
        ),
        Article(
            url = "https://example.com/b",
            title = "第二章 <特殊&字符>",
            contentHtml = "<p>第二章正文</p>",
        ),
    )

    @Test
    fun build_createsValidStructure() = runBlocking {
        val output = tempFolder.newFile("test.epub")
        EpubBuilder.build(
            meta = BookMeta("测试书籍"),
            articles = articles,
            embedImages = false,
            userAgent = "test",
            outputFile = output,
        )

        ZipFile(output).use { zip ->
            val names = zip.entries().toList().map { it.name }
            // mimetype 必须是第一个条目且不压缩
            assertEquals("mimetype", names.first())
            assertEquals(ZipEntry.STORED, zip.getEntry("mimetype").method)

            assertTrue(names.contains("META-INF/container.xml"))
            assertTrue(names.contains("OEBPS/content.opf"))
            assertTrue(names.contains("OEBPS/toc.ncx"))
            assertTrue(names.contains("OEBPS/nav.xhtml"))
            assertTrue(names.contains("OEBPS/chapter_001.xhtml"))
            assertTrue(names.contains("OEBPS/chapter_002.xhtml"))

            val opf = zip.getInputStream(zip.getEntry("OEBPS/content.opf")).readBytes().toString(Charsets.UTF_8)
            assertTrue(opf.contains("<dc:title>测试书籍</dc:title>"))
            assertTrue(opf.contains("spine"))

            // 特殊字符需转义
            val nav = zip.getInputStream(zip.getEntry("OEBPS/nav.xhtml")).readBytes().toString(Charsets.UTF_8)
            assertTrue(nav.contains("&lt;特殊&amp;字符&gt;"))

            // 不嵌图时正文不应包含 img 标签
            val chapter1 = zip.getInputStream(zip.getEntry("OEBPS/chapter_001.xhtml")).readBytes().toString(Charsets.UTF_8)
            assertTrue(!chapter1.contains("<img"))
        }
    }

    @Test
    fun xhtmlConverter_stripsDisallowedTags() {
        val (body, _) = XhtmlConverter.toXhtmlBody(
            "<p onclick=\"evil()\">文本</p><script>bad()</script><p>第二段</p>",
            "https://example.com/",
        )
        assertTrue(body.contains("文本"))
        assertTrue(body.contains("第二段"))
        assertTrue(!body.contains("onclick"))
        assertTrue(!body.contains("<script"))
    }
}
