package com.example.MyBlog.Config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * AgentDiscoveryHeaderFilterは、AI エージェント向けの発見用レスポンスヘッダーを付与するフィルターです。
 * - トップページ(/)に Link ヘッダー(RFC 8288)を付け、sitemap.xml / llms.txt / Markdown 版を案内する
 * - Markdown ネゴシエーション対象のページ(/ と /ViewDescription/{id})に Vary: Accept を付ける
 *   (同じ URL が Accept により HTML / Markdown を返し分けるため、キャッシュが混ざらないようにする)
 * レスポンスの本文や既存の表示には影響しない。
 */
@Component
public class AgentDiscoveryHeaderFilter extends OncePerRequestFilter {

    /**
     * トップページに付ける Link ヘッダーの値。
     * isitagentready の判定は IANA 登録済みの rel(api-catalog / service-desc / service-doc / describedby)を
     * 必要とするため、sitemap と llms.txt は "describedby" で示す("sitemap" は未登録の rel)。
     */
    static final String HOME_LINK_HEADER = "</sitemap.xml>; rel=\"describedby\"; type=\"application/xml\", "
            + "</llms.txt>; rel=\"describedby\"; type=\"text/plain\", "
            + "</>; rel=\"alternate\"; type=\"text/markdown\"";

    static final String ARTICLE_PATH_PREFIX = "/ViewDescription/";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method)) {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            if ("/".equals(path) || path.isEmpty()) {
                response.addHeader(HttpHeaders.LINK, HOME_LINK_HEADER);
                response.addHeader(HttpHeaders.VARY, HttpHeaders.ACCEPT);
            } else if (path.startsWith(ARTICLE_PATH_PREFIX)) {
                response.addHeader(HttpHeaders.VARY, HttpHeaders.ACCEPT);
            }
        }
        filterChain.doFilter(request, response);
    }
}
