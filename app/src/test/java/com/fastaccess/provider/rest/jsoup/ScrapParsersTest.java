package com.fastaccess.provider.rest.jsoup;

import com.fastaccess.data.dao.TrendingModel;
import com.fastaccess.data.dao.wiki.WikiContentModel;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ScrapParsersTest {

    @Test public void parsesTrendingRepository() {
        List<TrendingModel> repos = TrendingParser.parse("<div data-hpc><article class=\"Box-row\">"
                + "<div><a href=\"/login?return_to=%2Fa%2Fb\">Star</a></div>"
                + "<h2 class=\"h3 lh-condensed\"><a href=\"/a/b\"><span>a /</span> b</a></h2><p class=\"col-9\">Desc</p>"
                + "<div class=\"f6\"><span><span itemprop=\"programmingLanguage\">Python</span></span>"
                + "<a href=\"/a/b/stargazers\"> 21,603</a><a href=\"/a/b/forks\"> 2,881</a>"
                + "<span class=\"d-inline-block float-sm-right\"> 500 stars today</span></div></article></div>");
        assertEquals(1, repos.size());
        TrendingModel repo = repos.get(0);
        assertEquals("a / b", repo.getTitle());
        assertEquals("Desc", repo.getDescription());
        assertEquals("Python", repo.getLanguage());
        assertEquals("21,603", repo.getStars());
        assertEquals("2,881", repo.getForks());
        assertEquals("500 stars today", repo.getTodayStars());
    }

    @Test public void parsesWikiPageAndSidebar() {
        WikiContentModel wiki = WikiParser.parse("<div id=\"wiki-wrapper\"><h1 class=\"gh-header-title\">Home</h1>"
                + "<div class=\"gh-header-meta\">edited</div><div id=\"wiki-content\"><div id=\"wiki-body\"><p>Body</p></div>"
                + "<nav id=\"wiki-pages-box\"><ul><li><div class=\"js-wiki-sidebar-page-container\"><a href=\"/a/b/wiki\">Home</a>"
                + "<ul><li><a href=\"/a/b/wiki#x\">X</a></li></ul></div></li>"
                + "<li><div class=\"js-wiki-sidebar-page-container\"><a href=\"/a/b/wiki/FAQ\">FAQ</a></div></li></ul></nav></div></div>");
        assertTrue(wiki.getContent().contains("<p>Body</p>"));
        assertEquals(2, wiki.getSidebar().size());
        assertEquals("FAQ", wiki.getSidebar().get(1).getTitle());
        assertEquals("/a/b/wiki/FAQ", wiki.getSidebar().get(1).getLink());
    }

    @Test public void repositoryWithoutWikiHasNoSidebar() {
        assertTrue(WikiParser.parse("<html><body></body></html>").getSidebar().isEmpty());
    }
}
