package com.commafeed.backend.urlprovider;

import jakarta.inject.Singleton;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Resolve public Tensorust research samples (custom JSON, not JSON Feed) to their RSS representation. */
@Singleton
public class TensorustFeedURLProvider implements FeedURLProvider {

    private static final String PREFIX = "https://tools.tensorust.com/research-feeds/";

    @Override
    public List<String> get(String url, String urlContent) {
        if (url == null || !url.startsWith(PREFIX)) {
            return List.of();
        }

        try {
            URI uri = URI.create(url);
            if (uri.getRawFragment() != null || uri.getRawQuery() == null) {
                return List.of();
            }
            Map<String, String> fields = new HashMap<>();
            for (String pair : uri.getRawQuery().split("&")) {
                String[] parts = pair.split("=", 2);
                if (parts.length != 2 || fields.putIfAbsent(parts[0], parts[1]) != null) {
                    return List.of();
                }
            }
            if (!"json".equals(fields.remove("format"))) {
                return List.of();
            }
            fields.remove("channel");

            return switch (uri.getRawPath()) {
                case "/research-feeds/instagram-posts" -> rss("instagram-posts", fields, "target");
                case "/research-feeds/linkedin-jobs" -> rss("linkedin-jobs", fields, "keywords", "location");
                default -> List.of();
            };
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }

    private static List<String> rss(String product, Map<String, String> fields, String... keys) {
        if (!fields.keySet().equals(Set.of(keys))) {
            return List.of();
        }
        StringBuilder feed = new StringBuilder(PREFIX).append(product).append('?');
        for (String key : keys) {
            String value = URLDecoder.decode(fields.get(key), StandardCharsets.UTF_8);
            if (value.isBlank() || value.length() > 100 || value.chars().anyMatch(Character::isISOControl)) {
                return List.of();
            }
            if ("target".equals(key) && !value.matches("@?[A-Za-z0-9_.]{1,30}")) {
                return List.of();
            }
            feed.append(key).append('=').append(URLEncoder.encode(value, StandardCharsets.UTF_8)).append('&');
        }
        return List.of(feed.append("channel=commafeed").toString());
    }
}
