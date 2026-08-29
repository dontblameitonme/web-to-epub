package com.webtoepub.data.model

/** 提取出的文章正文 */
data class Article(
    val url: String,
    val title: String,
    /** Readability 提取后的正文 HTML */
    val contentHtml: String,
    /** 疑似被截断/折叠 */
    val possiblyTruncated: Boolean = false,
)

/** 链接抓取状态 */
sealed class LinkStatus {
    data object Idle : LinkStatus()
    data object Fetching : LinkStatus()
    data class Success(val article: Article) : LinkStatus()
    data class Error(val message: String) : LinkStatus()
}

/** 主页中的一条链接 */
data class LinkItem(
    val id: Long,
    val url: String,
    val status: LinkStatus = LinkStatus.Idle,
) {
    val domain: String
        get() = try {
            java.net.URI(url).host ?: url
        } catch (_: Exception) {
            url
        }
}
