package com.example.MyBlog.Repository;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.MyBlog.Config.MongoConfig;
import com.example.MyBlog.Entity.Article;

/**
 * MyBlogRepositoryTest
 * リポジトリクラスのテスト
 * MongoDBを使用しているため、DataMongoTestを使用してリポジトリのテストを行う
 * MyBlogRepositoryクラスのメソッドをテストする
 */
@DataMongoTest
@Import(MongoConfig.class)
@ActiveProfiles("test")
public class MyBlogRepositoryTest {
    @Autowired
    private MyBlogRepository myBlogRepository;
    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void setUp() {
        String databaseName = mongoTemplate.getDb().getName();
        assertTrue(
                databaseName.toLowerCase(Locale.ROOT).contains("test"),
                "Unsafe MongoDB database for tests: " + databaseName
        );
        // Clean up the repository before each test
        myBlogRepository.deleteAll();
    }

    // Add your test methods here
    @Test
    void getAllBlogs() {
        // Add test data
        Article article1 = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        Article article2 = new Article("id2", "Title 2", "Content 2", false, null, new Date(), new Date());

        myBlogRepository.save(article1);
        myBlogRepository.save(article2);

        // Call the method to be tested
        List<Article> articles = myBlogRepository.findAll();

        // Assertions
        assertEquals(2, articles.size());
        assertEquals("Title 1", articles.get(0).title());
        assertEquals("Title 2", articles.get(1).title());

    }

    @Test
    void findByPublishedTrue() {
        // Add test data
        Article article1 = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        Article article2 = new Article("id2", "Title 2", "Content 2", false, null, new Date(), new Date());

        myBlogRepository.save(article1);
        myBlogRepository.save(article2);

        // Call the method to be tested
        List<Article> articles = myBlogRepository.findByPublishedTrue();

        // Assertions
        assertEquals(1, articles.size());
        //article1が公開状態trueのため、1件取得される
        assertTrue(articles.getFirst().published());
        //公開状態がtrueのものを取得するメソッドをテスト
        assertEquals("id1", articles.getFirst().id());


    }

    @Test
    void findByPublishedFalse() {
        // Add test data
        Article article1 = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        Article article2 = new Article("id2", "Title 2", "Content 2", false, null, new Date(), new Date());

        myBlogRepository.save(article1);
        myBlogRepository.save(article2);

        // Call the method to be tested
        List<Article> articles = myBlogRepository.findByPublishedFalse();

        // Assertions
        assertEquals(1, articles.size());
        //article2が公開状態falseのため、1件取得される
        assertFalse(articles.getFirst().published());
        //公開状態がfalseのものを取得するメソッドをテスト
        assertEquals("id2", articles.getFirst().id());

    }

    @Test
    void mongoAuditing_新規保存と更新でcreatedAtとupdatedAtが正しく設定される() {
        // 新規保存(id=null)時は @CreatedDate と @LastModifiedDate の両方が自動設定される
        Article created = myBlogRepository.save(new Article(null, "新規記事", "本文", true, null, null, null));
        assertNotNull(created.id());
        assertNotNull(created.createdAt());
        assertNotNull(created.updatedAt());

        // 既存記事更新時は createdAt を維持し、@LastModifiedDate で updatedAt が更新される
        Date pastCreatedAt = Date.from(Instant.parse("2026-10-01T00:00:00Z"));
        Date pastUpdatedAt = Date.from(Instant.parse("2026-10-02T00:00:00Z"));
        Article updated = myBlogRepository.save(new Article(
                created.id(), "更新後タイトル", "更新後本文", true, null, pastCreatedAt, pastUpdatedAt));
        Article reloaded = myBlogRepository.findById(created.id()).orElseThrow();
        assertEquals(pastCreatedAt, reloaded.createdAt());
        assertNotNull(reloaded.updatedAt());
        assertTrue(reloaded.updatedAt().after(pastUpdatedAt));
        assertEquals(updated.updatedAt(), reloaded.updatedAt());
    }

    @Test
    void newArticle_createdAtとupdatedAtが同一の日時で初期化される() {
        Article article = Article.newArticle();
        assertNotNull(article.createdAt());
        assertEquals(article.createdAt(), article.updatedAt());
    }

    @Test
    void legacyDocument_updatedAtフィールドがない既存ドキュメントはnullとして読み込まれる() {
        Date createdAt = Date.from(Instant.parse("2026-10-01T00:00:00Z"));
        Document legacyDoc = new Document()
                .append("_id", "legacy-id")
                .append("title", "既存記事")
                .append("content", "本文")
                .append("published", true)
                .append("createdAt", createdAt);
        mongoTemplate.getCollection("Articles").insertOne(legacyDoc);

        Article loaded = myBlogRepository.findById("legacy-id").orElseThrow();
        assertEquals(createdAt, loaded.createdAt());
        assertNull(loaded.updatedAt());
    }

}
