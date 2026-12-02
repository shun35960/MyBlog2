package com.example.MyBlog.Controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import lombok.RequiredArgsConstructor;
import org.owasp.html.PolicyFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.example.MyBlog.Entity.Article;
import com.example.MyBlog.Entity.Series;
import com.example.MyBlog.Service.AgentContentService;
import com.example.MyBlog.Service.MyBlogService;
import com.example.MyBlog.Service.SeriesService;

/**
 * IndexControllerは、アプリケーションのインデックスページを表示するためのコントローラーです。
 * MyBlogServiceを使用して記事を取得し、index.htmlテンプレートに渡します。
 * 未ログイン者のためにビューを渡す
 */
@Controller
@RequiredArgsConstructor
public class IndexController {

    private final MyBlogService myBlogService;
    private final SeriesService seriesService;
    private final Parser markdownParser;
    private final HtmlRenderer htmlRenderer;
    private final PolicyFactory htmlSanitizationPolicy;
    private final AgentContentService agentContentService;

    /** Markdown 版の応答の Content-Type(文字化け防止のため charset を明示する) */
    private static final MediaType TEXT_MARKDOWN_UTF8 = new MediaType(MediaType.TEXT_MARKDOWN, StandardCharsets.UTF_8);

    @Value("${myblog.about.article-id}")
    private String aboutArticleId;

    // index.htmlを返すためのメソッド
    @GetMapping("/")
    public String index(Model model) {
        List<Article> articleList = myBlogService.findArticlePublishedTrue();
        model.addAttribute("articles", articleList);
        //シリーズバッジ表示用にシリーズID→シリーズ名のマップを渡す
        //Collectors.toMap は key/value が null だと NPE を投げるため、事前に除外する
        Map<String, String> seriesTitles = seriesService.findAllSeries().stream()
                .filter(series -> series.id() != null && series.title() != null)
                .collect(Collectors.toMap(Series::id, Series::title));
        model.addAttribute("seriesTitles", seriesTitles);
        model.addAttribute("Indextitle", "ようこそ");
        return "index"; // index.htmlを返す
    }

    // Accept: text/markdown のとき、トップページを Markdown(サイト概要と公開記事一覧)で返す。
    // produces を指定したマッピングは Accept が text/markdown を明示した場合にだけ選ばれ、
    // ブラウザ等(text/html や */*)は従来どおり上の index() が処理する。
    @GetMapping(value = "/", produces = MediaType.TEXT_MARKDOWN_VALUE)
    public ResponseEntity<String> indexMarkdown() {
        return markdownResponse(HttpStatus.OK, agentContentService.siteIndexMarkdown());
    }

    //~/Series -> 未ログイン者向けのシリーズ一覧(管理機能なし)
    @GetMapping("/Series")
    public String viewSeriesList(Model model) {
        model.addAttribute("seriesSummaries", seriesService.findPublishedSeriesSummaries());
        model.addAttribute("SeriesListTitle", "シリーズ一覧");
        return "ViewSeriesList"; // ViewSeriesList.htmlを返す
    }

    //~/Series/{id} -> 未ログイン者向けのシリーズ詳細(公開記事を作成日時順に連結表示・管理機能なし)
    @GetMapping("/Series/{id}")
    public String viewSeriesDetail(Model model, @PathVariable String id) {
        Series series = seriesService.findSeriesById(id);
        List<SeriesController.ArticleView> articleViews = myBlogService.findPublishedArticlesBySeriesId(id).stream()
                .map(article -> new SeriesController.ArticleView(article, renderMarkdown(article.content())))
                .toList();
        model.addAttribute("series", series);
        model.addAttribute("renderedDescription", renderMarkdown(series.description()));
        model.addAttribute("articleViews", articleViews);
        return "ViewSeriesDetail"; // ViewSeriesDetail.htmlを返す
    }

    private String renderMarkdown(String content) {
        Node document = markdownParser.parse(content != null ? content : "");
        return htmlSanitizationPolicy.sanitize(htmlRenderer.render(document));
    }

    //~/About-> 筆者紹介の記事を返す
    @GetMapping("/about")
    public String About(Model model) {
        Article article = myBlogService.findArticleById(aboutArticleId);
        Node document = markdownParser.parse(article.content() != null ? article.content() : "");
        String renderedHtmlContent = htmlRenderer.render(document);
        String sanitizedHtmlContent = htmlSanitizationPolicy.sanitize(renderedHtmlContent);
        model.addAttribute("article", article);
        model.addAttribute("renderedHtmlContent", sanitizedHtmlContent);
        return "ViewDescription"; // ViewDescription.htmlを返す
    }

    //~/Privacy-> プライバシーポリシーのページを返す
    @GetMapping("/privacy")
    public String privacy(Model model) {
        model.addAttribute("Indextitle", "プライバシーポリシー");
        return "Privacy"; // Privacy.htmlを返す
    }

    @GetMapping("/ViewDescription/{id}")
    public String viewDescription(Model model, @PathVariable String id) {
        Article article = myBlogService.findPublishedArticleById(id);
        Node document = markdownParser.parse(article.content() != null ? article.content() : "");
        String renderedHtmlContent = htmlRenderer.render(document);
        String sanitizedHtmlContent = htmlSanitizationPolicy.sanitize(renderedHtmlContent);
        model.addAttribute("article", article);
        model.addAttribute("renderedHtmlContent", sanitizedHtmlContent);
        return "ViewDescription"; // ViewDescription.htmlを返す
    }

    // Accept: text/markdown のとき、公開記事を Markdown で返す。
    // 記事本文は Markdown で保存されているため、変換せずにそのまま配信する。
    // 下書き・存在しない記事は HTML 版と同様に 404 とする。
    @GetMapping(value = "/ViewDescription/{id}", produces = MediaType.TEXT_MARKDOWN_VALUE)
    public ResponseEntity<String> viewDescriptionMarkdown(@PathVariable String id) {
        Article article;
        try {
            article = myBlogService.findPublishedArticleById(id);
        } catch (IllegalArgumentException e) {
            return markdownResponse(HttpStatus.NOT_FOUND, "# Not Found\n\n記事が見つかりません。\n");
        }
        return markdownResponse(HttpStatus.OK, agentContentService.articleMarkdown(article));
    }

    private ResponseEntity<String> markdownResponse(HttpStatus status, String body) {
        return ResponseEntity.status(status)
                .contentType(TEXT_MARKDOWN_UTF8)
                .body(body);
    }

}
