package com.example.MyBlog.Controller;

import java.nio.charset.StandardCharsets;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.MyBlog.Service.AgentContentService;

/**
 * AgentControllerは、AI エージェントやクローラー向けの機械可読リソースを返すコントローラーです。
 * - /sitemap.xml : 公開記事とトップページの canonical URL 一覧
 * - /llms.txt    : サイト概要と公開記事一覧(Markdown)
 * robots.txt は静的リソース(static/robots.txt)で配信している。
 */
@RestController
@RequiredArgsConstructor
public class AgentController {

    private static final MediaType APPLICATION_XML_UTF8 = new MediaType(MediaType.APPLICATION_XML, StandardCharsets.UTF_8);
    private static final MediaType TEXT_PLAIN_UTF8 = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);

    private final AgentContentService agentContentService;

    @GetMapping("/sitemap.xml")
    public ResponseEntity<String> sitemap() {
        return ResponseEntity.ok()
                .contentType(APPLICATION_XML_UTF8)
                .body(agentContentService.sitemapXml());
    }

    @GetMapping("/llms.txt")
    public ResponseEntity<String> llmsTxt() {
        return ResponseEntity.ok()
                .contentType(TEXT_PLAIN_UTF8)
                .body(agentContentService.siteIndexMarkdown());
    }
}
