package com.example.MyBlog.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.MyBlog.Entity.Article;
import com.example.MyBlog.Repository.MyBlogRepository;

/**
 * MyBlogServiceTest
 * サービスクラスのテスト
 * mockitoを使用してリポジトリをモック化し、サービスメソッドのテストを行う
 * MyBlogServiceImplクラスのメソッドをテストする
 */
@ExtendWith(MockitoExtension.class)
public class MyBlogServiceTest {
    // MyBlogServiceImplクラスのテスト

    @Mock
    private MyBlogRepository myBlogRepository;

    @InjectMocks
    private MyBlogServiceImpl myBlogService;

    @Test
    void test_findArticleById() {
        // Implement your test logic here
        Article article = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        when(myBlogRepository.findById("id1")).thenReturn(Optional.of(article));

        Article result = myBlogService.findArticleById("id1");

        assertNotNull(result);
        assertEquals("id1", result.id());
        assertEquals("Title 1", result.title());
        assertEquals("Content 1", result.content());
        verify(myBlogRepository).findById("id1");

    }

    @Test
    void test_findPublishedArticleById_公開記事が返る() {
        Article article = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        when(myBlogRepository.findByIdAndPublishedTrue("id1")).thenReturn(Optional.of(article));

        Article result = myBlogService.findPublishedArticleById("id1");

        assertNotNull(result);
        assertEquals("id1", result.id());
        verify(myBlogRepository).findByIdAndPublishedTrue("id1");
    }

    @Test
    void test_findPublishedArticleById_下書きは例外がスローされる() {
        when(myBlogRepository.findByIdAndPublishedTrue("draft1")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> myBlogService.findPublishedArticleById("draft1"));
    }

    @Test
    void test_findArticlePublishedTrue() {
        // Implement your test logic here
        Article article1 = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        Article article2 = new Article("id2", "Title 2", "Content 2", false, null, new Date(), new Date());
        when(myBlogRepository.findByPublishedTrue()).thenReturn(List.of(article1));

        List<Article> result = myBlogService.findArticlePublishedTrue();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("id1", result.getFirst().id());
        assertTrue(result.getFirst().published());
    }

    @Test
    void test_findArticlePublishedFalse() {
        // Implement your test logic here
        Article article1 = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        Article article2 = new Article("id2", "Title 2", "Content 2", false, null, new Date(), new Date());
        when(myBlogRepository.findByPublishedFalse()).thenReturn(List.of(article2));

        List<Article> result = myBlogService.findArticlePublishedFalse();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("id2", result.getFirst().id());
        assertFalse(result.getFirst().published());
    }

    @Test
    void test_submitArticle() {
        // Implement your test logic here
        Article article = new Article("id1", "Title 1", "Content 1", true, null, new Date(), new Date());
        when(myBlogRepository.save(article)).thenReturn(article);

        Article result = myBlogService.submitArticle(article);

        assertNotNull(result);
        assertEquals("id1", result.id());
        assertEquals("Title 1", result.title());
        assertEquals("Content 1", result.content());
        verify(myBlogRepository).save(article);
    }

    @Test
    void updateArticle_createdAtを維持しつつupdatedAtが更新される() {
        // Arrange
        Date createdAt = Date.from(Instant.parse("2026-10-01T00:00:00Z"));
        Date previousUpdatedAt = Date.from(Instant.parse("2026-10-02T00:00:00Z"));
        Article existing = new Article("id1", "旧タイトル", "旧本文", false, "s1", createdAt, previousUpdatedAt);
        Article input = new Article(null, "新タイトル", "新本文", true, "s2", null, null);
        when(myBlogRepository.findById("id1")).thenReturn(Optional.of(existing));
        when(myBlogRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Date beforeUpdate = new Date();

        // Act
        Article result = myBlogService.updateArticle("id1", input);

        // Assert
        Date afterUpdate = new Date();
        ArgumentCaptor<Article> captor = ArgumentCaptor.forClass(Article.class);
        verify(myBlogRepository).save(captor.capture());
        Article saved = captor.getValue();
        assertEquals("id1", result.id());
        assertEquals("新タイトル", saved.title());
        assertEquals("新本文", saved.content());
        assertTrue(saved.published());
        assertEquals("s2", saved.seriesId());
        assertEquals(createdAt, saved.createdAt());
        assertNotNull(saved.updatedAt());
        assertTrue(saved.updatedAt().after(previousUpdatedAt));
        assertFalse(saved.updatedAt().before(beforeUpdate));
        assertFalse(saved.updatedAt().after(afterUpdate));
    }

    @Test
    void updateArticle_既存記事のupdatedAtがnullでもcreatedAtを維持してupdatedAtが設定される() {
        // Arrange
        Date createdAt = Date.from(Instant.parse("2026-10-01T00:00:00Z"));
        Article existing = new Article("id1", "旧タイトル", "旧本文", true, null, createdAt, null);
        Article input = new Article(null, "新タイトル", "新本文", true, null, null, null);
        when(myBlogRepository.findById("id1")).thenReturn(Optional.of(existing));
        when(myBlogRepository.save(any(Article.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Article result = myBlogService.updateArticle("id1", input);

        // Assert
        assertEquals(createdAt, result.createdAt());
        assertNotNull(result.updatedAt());
        assertTrue(result.updatedAt().after(createdAt));
    }

    @Test
    void findArticleById_存在しないID_例外がスローされる() {
        // Arrange
        when(myBlogRepository.findById("notExist")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> myBlogService.findArticleById("notExist"));
        verify(myBlogRepository).findById("notExist");
    }

    @Test
    void findArticlePublishedTrue_記事が存在しない_空リストが返される() {
        // Arrange
        when(myBlogRepository.findByPublishedTrue()).thenReturn(List.of());

        // Act
        List<Article> result = myBlogService.findArticlePublishedTrue();

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(myBlogRepository).findByPublishedTrue();
    }

    @Test
    void findArticlePublishedFalse_記事が存在しない_空リストが返される() {
        // Arrange
        when(myBlogRepository.findByPublishedFalse()).thenReturn(List.of());

        // Act
        List<Article> result = myBlogService.findArticlePublishedFalse();

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(myBlogRepository).findByPublishedFalse();
    }

    @Test
    void deleteArticle_指定IDの記事が削除される() {
        // Arrange
        doNothing().when(myBlogRepository).deleteById("id1");

        // Act
        myBlogService.deleteArticle("id1");

        // Assert
        verify(myBlogRepository).deleteById("id1");
    }
}
