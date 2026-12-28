package com.fastaccess.provider.rest.jsoup

import com.fastaccess.data.dao.TrendingModel
import org.jsoup.Jsoup

/**
 * Parses https://github.com/trending, which has no API.
 */
object TrendingParser {

    @JvmStatic fun parse(html: String): List<TrendingModel> = Jsoup.parse(html).select("article.Box-row").map {
        TrendingModel(
            title = it.select("h2 > a, h1 > a").text(),
            description = it.select("article > p").text(),
            language = it.select("[itemprop=programmingLanguage]").text(),
            stars = it.select("a[href$=/stargazers]").text(),
            forks = it.select("a[href$=/forks], a[href*=/network]").text(),
            todayStars = it.select("span.float-sm-right").text()
        )
    }
}
