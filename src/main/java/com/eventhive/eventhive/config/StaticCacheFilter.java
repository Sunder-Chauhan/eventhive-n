package com.eventhive.eventhive.config;

import java.io.IOException;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Ensures HTML entry pages and frontend CSS/JS assets always revalidate with
 * the origin instead of serving stale browser/proxy cached versions after deploys.
 */
@Component
public class StaticCacheFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri != null && !uri.startsWith("/api/")) {
            if ("/".equals(uri) || uri.endsWith(".html")) {
                response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
                response.setHeader("Pragma", "no-cache");
                response.setDateHeader("Expires", 0);
            } else if (uri.endsWith(".css") || uri.endsWith(".js")) {
                response.setHeader("Cache-Control", "no-cache, must-revalidate");
            }
        }
        filterChain.doFilter(request, response);
    }
}
