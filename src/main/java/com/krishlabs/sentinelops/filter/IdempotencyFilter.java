package com.krishlabs.sentinelops.filter;


import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER_IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final String IDEMPOTENCY_PREFIX = "idempotency:";
    private static final String IN_PROGRESS_MARKER = "__IN_PROGRESS__";
    private static final Duration KEY_TTL = Duration.ofHours(24);
    private static final Duration LOCK_TTL = Duration.ofSeconds(30);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || !isApiPath(request)
                || !StringUtils.hasText(request.getHeader(HEADER_IDEMPOTENCY_KEY));
    }

    private boolean isApiPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length())
                : uri;
        return path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        String key = request.getHeader(HEADER_IDEMPOTENCY_KEY).strip();
        String redisKey = IDEMPOTENCY_PREFIX + key;

        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(redisKey, IN_PROGRESS_MARKER, LOCK_TTL);

        if (Boolean.FALSE.equals(acquired)) {
            String existingValue = redisTemplate.opsForValue().get(redisKey);

            if (IN_PROGRESS_MARKER.equals(existingValue)) {
                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                        HttpStatus.CONFLICT,
                        "A request with this Idempotency-Key is already in flight."
                );
                problem.setTitle("Idempotency Conflict");

                response.setStatus(HttpStatus.CONFLICT.value());
                response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                response.getWriter().write(objectMapper.writeValueAsString(problem));
                return;
            }

            if (existingValue != null) {
                CachedResponse cached = objectMapper.readValue(existingValue, CachedResponse.class);
                response.setStatus(cached.status());
                response.setContentType(cached.contentType());
                response.getOutputStream().write(cached.body().getBytes(StandardCharsets.UTF_8));
                return;
            }
        }

        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);

        try {
            filterChain.doFilter(request, wrappedResponse);

            int status = wrappedResponse.getStatus();
            if (status >= 200 && status < 500) {
                byte[] responseBody = wrappedResponse.getContentAsByteArray();
                String bodyStr = new String(responseBody, StandardCharsets.UTF_8);

                CachedResponse cachedResponse = new CachedResponse(
                        status,
                        wrappedResponse.getContentType() != null ? wrappedResponse.getContentType() : MediaType.APPLICATION_JSON_VALUE,
                        bodyStr
                );

                redisTemplate.opsForValue().set(
                        redisKey,
                        objectMapper.writeValueAsString(cachedResponse),
                        KEY_TTL
                );
            } else {
                redisTemplate.delete(redisKey);
            }

            wrappedResponse.copyBodyToResponse();
        } catch (Exception ex) {
            redisTemplate.delete(redisKey);
            throw ex;
        }
    }

    public record CachedResponse(int status, String contentType, String body) {}
}
