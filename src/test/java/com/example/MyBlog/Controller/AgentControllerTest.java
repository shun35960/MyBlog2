package com.example.MyBlog.Controller;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.MyBlog.Config.SecurityConfig;
import com.example.MyBlog.Entity.Article;
import com.example.MyBlog.Service.AgentContentService;
import com.example.MyBlog.Service.MyBlogService;

@WebMvcTest(AgentController.class)
@Import({AgentContentService.class, SecurityConfig.class})
@TestPropertySource(properties = "myblog.site.base-url=https://p49e.com")
class AgentControllerTest {

    private static final Date CREATED_AT = Date.from(Instant.parse("2026-12-01T00:00:00Z"));
    private static final Date UPDATED_AT = Date.from(Instant.parse("2026-12-02T00:00:00Z"));

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    MyBlogService myBlogService;

    // --- sitemap.xml ---

    @Test
    void sitemap_公開記事とトップページのURLをXMLで返す() throws Exception {
        // Arrange
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("id1", "タイトル1", "内容1", true, null, CREATED_AT, UPDATED_AT)
        ));

        // Act & Assert
        mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("<loc>https://p49e.com/</loc>")))
                .andExpect(content().string(containsString("<loc>https://p49e.com/ViewDescription/id1</loc>")))
                .andExpect(content().string(containsString("<lastmod>2026-12-02T09:00:00+09:00</lastmod>")));

        verify(myBlogService).findArticlePublishedTrue();
        verify(myBlogService, never()).findArticlePublishedFalse();
    }

    // --- llms.txt ---

    @Test
    void llmsTxt_サイト概要と公開記事のリンク一覧を返す() throws Exception {
        // Arrange
        when(myBlogService.findArticlePublishedTrue()).thenReturn(List.of(
                new Article("id1", "タイトル1", "内容1", true, null, CREATED_AT, UPDATED_AT)
        ));

        // Act & Assert
        mockMvc.perform(get("/llms.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string(containsString("# " + AgentContentService.SITE_NAME + "\n")))
                .andExpect(content().string(containsString("- [タイトル1](https://p49e.com/ViewDescription/id1)")));
    }

    // --- robots.txt(静的リソース) ---

    @Test
    void robotsTxt_ContentSignalとAIクローラー別ルールとSitemapを含む() throws Exception {
        mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string(containsString("Content-Signal: search=yes, ai-input=no, ai-train=no")))
                .andExpect(content().string(containsString("User-agent: GPTBot")))
                .andExpect(content().string(containsString("User-agent: Claude-User")))
                .andExpect(content().string(containsString("Disallow: /")))
                .andExpect(content().string(containsString("Sitemap: https://p49e.com/sitemap.xml")));
    }
}
