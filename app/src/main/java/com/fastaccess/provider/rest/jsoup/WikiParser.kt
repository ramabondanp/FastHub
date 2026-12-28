package com.fastaccess.provider.rest.jsoup

import com.fastaccess.data.dao.wiki.WikiContentModel
import com.fastaccess.data.dao.wiki.WikiSideBarModel
import org.jsoup.Jsoup

/**
 * Parses the wiki pages of a repository, which have no API.
 */
object WikiParser {

    @JvmStatic fun parse(html: String): WikiContentModel {
        val wrapper = Jsoup.parse(html).selectFirst("#wiki-wrapper")
            ?: return WikiContentModel("<h2 align='center'>No Wiki</h2>", "", arrayListOf())
        val header = wrapper.select(".gh-header-title").text()
        val subHeader = wrapper.select(".gh-header-meta").text()
        val body = wrapper.select("#wiki-body").html()
        // The first link of an entry is the page, the ones after it are the headings within that page.
        val sidebar = wrapper.select("#wiki-pages-box .js-wiki-sidebar-page-container")
            .mapNotNull { it.selectFirst("a[href]") }
            .map { WikiSideBarModel(it.text(), it.attr("href")) }
        return WikiContentModel("<div class='gh-header-meta'><h1>$header</h1><p>$subHeader</p></div> $body", null, sidebar)
    }
}
