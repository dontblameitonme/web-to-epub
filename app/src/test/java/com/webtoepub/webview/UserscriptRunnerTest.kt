package com.webtoepub.webview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserscriptRunnerTest {

    private val sampleScript = """
        // ==UserScript==
        // @name         测试脚本
        // @version      1.2.3
        // @author       tester
        // @match        *://*.zhihu.com/*
        // @match        *://tieba.baidu.com/*
        // @run-at       document-idle
        // ==/UserScript==
        console.log('hello');
    """.trimIndent()

    @Test
    fun parseMeta_extractsFields() {
        val meta = UserscriptRunner.parseMeta(sampleScript)
        assertNotNull(meta)
        assertEquals("测试脚本", meta!!.name)
        assertEquals("1.2.3", meta.version)
        assertEquals("tester", meta.author)
        assertEquals(2, meta.matches.size)
        assertEquals("document-idle", meta.runAt)
    }

    @Test
    fun parseMeta_returnsNullForNonUserscript() {
        assertNull(UserscriptRunner.parseMeta("console.log('no meta');"))
    }

    @Test
    fun matchesUrl_matchesWildcardSubdomain() {
        assertTrue(UserscriptRunner.matchesUrl(sampleScript, "https://www.zhihu.com/question/123"))
        assertTrue(UserscriptRunner.matchesUrl(sampleScript, "https://zhuanlan.zhihu.com/p/1"))
        assertTrue(UserscriptRunner.matchesUrl(sampleScript, "http://tieba.baidu.com/p/123"))
        assertFalse(UserscriptRunner.matchesUrl(sampleScript, "https://example.com/"))
        assertFalse(UserscriptRunner.matchesUrl(sampleScript, "https://notzhihu.com/"))
    }

    @Test
    fun matchPattern_escapesSpecialChars() {
        assertTrue(UserscriptRunner.matchPattern("*://m.baidu.com/sf_baijiahao/*", "https://m.baidu.com/sf_baijiahao/x"))
        assertFalse(UserscriptRunner.matchPattern("*://m.baidu.com/sf_baijiahao/*", "https://mxbaidu.com/sf_baijiahao/x"))
    }

    @Test
    fun isValidUserscript_requiresMatches() {
        assertTrue(UserscriptRunner.isValidUserscript(sampleScript))
        assertFalse(
            UserscriptRunner.isValidUserscript(
                "// ==UserScript==\n// @name x\n// ==/UserScript==\nalert(1);"
            )
        )
    }
}
