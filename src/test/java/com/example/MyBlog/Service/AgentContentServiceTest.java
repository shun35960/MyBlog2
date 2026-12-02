package com.example.MyBlog.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.MyBlog.Entity.Article;

class AgentContentServiceTest {

    private static final Date OLD = Date.from(Instant.parse("2026-11-01T00:00:00Z"));
    private static final Date NEW = Date.from(Instant.parse("2026-12-01T03:04:05.678Z"));
    private static final Date UPDATED = Date.from(Instant.parse("2026-12-10T01:02:03Z"));

    private MyBlogService myBlogService;
    private AgentContentService service;

    @BeforeEach
    void setUp() {
        myBlogService = mock(MyBlogService.class);
        service = new AgentContentService(myBlogService, "https://p49e.com/");
    }

    // --- URL ---

    @Test
    void canonicalURL_末尾スラッシュ付きのbaseUrlでも二重スラッシュにならない() {
        assertThat(service.homeUrl()).isEqualTo("https://p49e.com/");
        assertThat(service.articleUrl("abc123")).isEqualTo("https://p49e.com/ViewDescription/abc123");
    }

    // --- sitemap.xml ---

    @Test
    void sitemapXml_トップページと公開記事のURLを新しい順で含む() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("old", "古い記事", "本文", true, null, OLD, OLD),
                new Article("new", "新しい記事", "本文", true, null, NEW, NEW)
        ));

        String xml = service.sitemapXml();

        assertThat(xml).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        assertThat(xml).contains("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">");
        assertThat(xml).contains("<loc>https://p49e.com/</loc>");
        assertThat(xml).contains("<loc>https://p49e.com/ViewDescription/new</loc>");
        assertThat(xml).contains("<loc>https://p49e.com/ViewDescription/old</loc>");
        assertThat(xml.indexOf("/ViewDescription/new")).isLessThan(xml.indexOf("/ViewDescription/old"));
        // lastmod は Asia/Tokyo の W3C Datetime(秒単位)
        assertThat(xml).contains("<lastmod>2026-12-01T12:04:05+09:00</lastmod>");
        assertThat(xml).contains("<lastmod>2026-11-01T09:00:00+09:00</lastmod>");
        // 下書きは公開記事の取得結果にしか依存しない
        verify(myBlogService).findArticlePublishedTrue();
        verify(myBlogService, never()).findArticlePublishedFalse();
    }

    @Test
    void sitemapXml_記事のlastmodにupdatedAtを使い未設定の記事はlastmodを省略する() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("updated", "更新済み記事", "本文", true, null, OLD, UPDATED),
                new Article("legacy", "既存記事", "本文", true, null, NEW, null)
        ));

        String xml = service.sitemapXml();

        // トップページの lastmod は updatedAt を含めた最新日時(UPDATED)
        assertThat(xml).contains(
                "  <url>\n"
                        + "    <loc>https://p49e.com/</loc>\n"
                        + "    <lastmod>2026-12-10T10:02:03+09:00</lastmod>\n"
                        + "  </url>");
        // updatedAt がある記事は createdAt(OLD) ではなく updatedAt(UPDATED) を使う
        assertThat(xml).contains(
                "  <url>\n"
                        + "    <loc>https://p49e.com/ViewDescription/updated</loc>\n"
                        + "    <lastmod>2026-12-10T10:02:03+09:00</lastmod>\n"
                        + "  </url>");
        // updatedAt が null の記事は createdAt へフォールバックせず lastmod を省略する
        assertThat(xml).contains(
                "  <url>\n"
                        + "    <loc>https://p49e.com/ViewDescription/legacy</loc>\n"
                        + "  </url>");
        assertThat(xml).doesNotContain("<lastmod>2026-12-01T12:04:05+09:00</lastmod>");
        assertThat(xml).doesNotContain("<lastmod>2026-11-01T09:00:00+09:00</lastmod>");
    }

    @Test
    void sitemapXml_全記事のupdatedAtがnullでもトップページのlastmodには最新のcreatedAtを使う() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("old", "古い記事", "本文", true, null, OLD, null),
                new Article("new", "新しい記事", "本文", true, null, NEW, null)
        ));

        String xml = service.sitemapXml();

        assertThat(xml).contains(
                "  <url>\n"
                        + "    <loc>https://p49e.com/</loc>\n"
                        + "    <lastmod>2026-12-01T12:04:05+09:00</lastmod>\n"
                        + "  </url>");
        assertThat(xml).contains(
                "  <url>\n"
                        + "    <loc>https://p49e.com/ViewDescription/new</loc>\n"
                        + "  </url>");
        assertThat(xml).contains(
                "  <url>\n"
                        + "    <loc>https://p49e.com/ViewDescription/old</loc>\n"
                        + "  </url>");
    }

    @Test
    void sitemapXml_XMLとして妥当である() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("a&b", "記事", "本文", true, null, NEW, NEW),
                new Article("no-date", "日付なし", "本文", true, null, null, null)
        ));

        String xml = service.sitemapXml();

        assertThatCode(() -> DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))))
                .doesNotThrowAnyException();
        assertThat(xml).contains("<loc>https://p49e.com/ViewDescription/a&amp;b</loc>");
    }

    @Test
    void sitemapXml_公開記事がなくてもトップページだけを返す() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of());

        String xml = service.sitemapXml();

        assertThat(xml).contains("<loc>https://p49e.com/</loc>");
        assertThat(xml).doesNotContain("/ViewDescription/");
        assertThat(xml).doesNotContain("<lastmod>");
    }

    @Test
    void sitemapXml_IDのない記事は含めない() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article(null, "IDなし", "本文", true, null, NEW, NEW)
        ));

        assertThat(service.sitemapXml()).doesNotContain("/ViewDescription/");
    }

    // --- llms.txt / トップページの Markdown ---

    @Test
    void siteIndexMarkdown_サイト概要と公開記事のリンク一覧を含む() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("id1", "記事[1]", "本文", true, null, NEW, NEW)
        ));

        String md = service.siteIndexMarkdown();

        assertThat(md).startsWith("# " + AgentContentService.SITE_NAME + "\n\n> ");
        assertThat(md).contains("## 記事");
        assertThat(md).contains("- [記事\\[1\\]](https://p49e.com/ViewDescription/id1): 2026-12-01");
        assertThat(md).contains("https://p49e.com/sitemap.xml");
    }

    @Test
    void siteIndexMarkdown_公開記事がない場合はその旨を表示する() {
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of());

        assertThat(service.siteIndexMarkdown()).contains("公開中の記事はまだありません。");
    }

    // --- 記事の Markdown ---

    @Test
    void articleMarkdown_保存されているMarkdown本文をそのまま含む() {
        String content = "## 見出し\n\n- 項目\n\n```java\nSystem.out.println(\"hi\");\n```";
        Article article = new Article("id1", "タイトル", content, true, null, NEW, NEW);

        String md = service.articleMarkdown(article);

        assertThat(md).startsWith("# タイトル\n\n");
        assertThat(md).contains("- URL: https://p49e.com/ViewDescription/id1");
        assertThat(md).contains("- 作成日: 2026-12-01");
        assertThat(md).endsWith(content + "\n");
    }

    @Test
    void articleMarkdown_本文がnullでも例外にならない() {
        Article article = new Article("id1", "タイトル", null, true, null, null, null);

        String md = service.articleMarkdown(article);

        assertThat(md).startsWith("# タイトル\n\n");
        assertThat(md).doesNotContain("作成日");
    }
}
