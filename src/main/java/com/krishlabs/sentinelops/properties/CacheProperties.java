package com.krishlabs.sentinelops.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.Map;

@ConfigurationProperties(prefix = "app.cache")
public record CacheProperties (@DefaultValue("10m") Duration defaultTtl,
                               @DefaultValue Map<String, Duration> expires) {
    public CacheProperties {
        if (defaultTtl == null) {
            defaultTtl = Duration.ofMinutes(10);
        }
        expires = (expires != null) ? Map.copyOf(expires) : Map.of();
    }
}
