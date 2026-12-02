package com.example.MyBlog.Service;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriUtils;

import com.example.MyBlog.Entity.Article;

/**
 * AgentContentServiceは、AI エージェントやクローラー向けの機械可読コンテンツを組み立てるクラスです。
 * sitemap.xml、llms.txt、Markdown 版のトップページ・記事ページを生成します。
 * 対象は公開記事のみで、下書き(published=false)は含めません。
 * 記事本文は Markdown で保存されているため、Markdown 版の記事ページでは保存内容をそのまま返します。
 */
@Service
public class AgentContentService {

    /** サイト名(layout.html のブランド表記と揃える) */
    public static final String SITE_NAME = "ベテランペーパードライバー";

    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final MyBlogService myBlogService;
    private final String baseUrl;

    public AgentContentService(MyBlogService myBlogService,
                               @Value("${myblog.site.base-url:https://p49e.com}") String baseUrl) {
        this.myBlogService = myBlogService;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    /** トップページの canonical URL */
    public String homeUrl() {
        return baseUrl + "/";
    }

    /** 記事ページの canonical URL */
    public String articleUrl(String id) {
        return baseUrl + "/ViewDescription/" + UriUtils.encodePathSegment(id, StandardCharsets.UTF_8);
    }

    /** 公開記事を作成日時の新しい順で返す(ID が無いものは URL を作れないため除外する) */
    public List<Article> publishedArticlesNewestFirst() {
        return myBlogService.findArticlePublishedTrue().stream()
                .filter(article -> article.id() != null && !article.id().isBlank())
                .sorted(Comparator.comparing(Article::createdAt, Comparator.nullsLast(Comparator.<Date>reverseOrder())))
                .toList();
    }

    /**
     * sitemap.xml を生成する(Sitemaps protocol 0.9)。
     * トップページと公開記事の canonical URL を含める。
     * 記事の lastmod には更新日時(updatedAt)を使い、未設定(null)の場合は省略する。
     */
    public String sitemapXml() {
        List<Article> articles = publishedArticlesNewestFirst();
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");

        // トップページの lastmod は公開記事の最新日時(createdAt / updatedAt の最新)とする
        Optional<Date> latest = articles.stream()
                .flatMap(article -> Stream.of(article.createdAt(), article.updatedAt()))
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder());
        appendUrl(xml, homeUrl(), latest.orElse(null));

        for (Article article : articles) {
            appendUrl(xml, articleUrl(article.id()), article.updatedAt());
        }
        xml.append("</urlset>\n");
        return xml.toString();
    }

    private void appendUrl(StringBuilder xml, String loc, Date lastmod) {
        xml.append("  <url>\n");
        xml.append("    <loc>").append(escapeXml(loc)).append("</loc>\n");
        if (lastmod != null) {
            xml.append("    <lastmod>").append(formatW3cDateTime(lastmod)).append("</lastmod>\n");
        }
        xml.append("  </url>\n");
    }

    /**
     * サイト概要と公開記事一覧を Markdown で生成する(llmstxt.org の形式)。
     * /llms.txt と、Markdown 版のトップページの両方で使う。
     */
    public String siteIndexMarkdown() {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(SITE_NAME).append("\n\n");
        md.append("> ").append(SITE_NAME).append(" は p49e.com で公開している個人ブログです。\n\n");
        md.append("- 各記事ページは `Accept: text/markdown` を指定すると Markdown で取得できます。\n");
        md.append("- サイトマップ: ").append(baseUrl).append("/sitemap.xml\n");
        md.append("- 利用条件: AI の学習(ai-train)および AI への入力(ai-input)への利用は許可していません。"
                + "詳細は ").append(baseUrl).append("/robots.txt の Content-Signal を参照してください。\n\n");

        md.append("## 記事\n\n");
        List<Article> articles = publishedArticlesNewestFirst();
        if (articles.isEmpty()) {
            md.append("公開中の記事はまだありません。\n");
        }
        for (Article article : articles) {
            md.append("- [").append(escapeMarkdownLinkText(article.title())).append("](")
                    .append(articleUrl(article.id())).append(")");
            if (article.createdAt() != null) {
                md.append(": ").append(formatDate(article.createdAt()));
            }
            md.append("\n");
        }

        md.append("\n## Optional\n\n");
        md.append("- [このサイトについて](").append(baseUrl).append("/about)\n");
        md.append("- [シリーズ一覧](").append(baseUrl).append("/Series)\n");
        md.append("- [プライバシーポリシー](").append(baseUrl).append("/privacy)\n");
        return md.toString();
    }

    /**
     * 記事を Markdown で生成する。
     * 本文は保存されている Markdown をそのまま使い、先頭にタイトルとメタ情報を付ける。
     */
    public String articleMarkdown(Article article) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(singleLine(article.title())).append("\n\n");
        md.append("- URL: ").append(articleUrl(article.id())).append("\n");
        if (article.createdAt() != null) {
            md.append("- 作成日: ").append(formatDate(article.createdAt())).append("\n");
        }
        md.append("- サイト: [").append(SITE_NAME).append("](").append(homeUrl()).append(")\n\n");
        md.append("---\n\n");
        String content = article.content() != null ? article.content() : "";
        md.append(content);
        if (!content.endsWith("\n")) {
            md.append("\n");
        }
        return md.toString();
    }

    private static String formatW3cDateTime(Date date) {
        return date.toInstant().atZone(ZONE).truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static String formatDate(Date date) {
        return date.toInstant().atZone(ZONE).format(DATE_FORMAT);
    }

    private static String singleLine(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("[\\r\\n]+", " ").trim();
    }

    static String escapeXml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    static String escapeMarkdownLinkText(String text) {
        return singleLine(text).replace("\\", "\\\\")
                .replace("[", "\\[")
                .replace("]", "\\]");
    }
}
