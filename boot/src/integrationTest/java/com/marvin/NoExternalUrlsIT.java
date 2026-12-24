package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;

/** Stellt sicher, dass kein konfigurierter Endpunkt und kein gespeicherter Feed auf einen externen Host zeigt. */
class NoExternalUrlsIT extends AbstractIntegrationTest {

    private static final List<String> EXPLICIT_URL_PROPERTIES = List.of(
            "spring.datasource.url",
            "influxdb.url",
            "grocery.claude.base-url",
            "nutrition.claude.base-url",
            "nutrition.openfoodfacts.base-url",
            "climate.openweathermap.base-url",
            "climate.met-no.base-url",
            "vocabulary.deepl.url");

    @Autowired
    private ConfigurableEnvironment environment;

    @Test
    void explicitlyListedUrlPropertiesPointToLocalhost() {
        for (final String key : EXPLICIT_URL_PROPERTIES) {
            final String value = environment.getProperty(key);
            assertThat(value).as("property %s must be set", key).isNotBlank();
            assertThat(hostOf(value)).as("host of %s=%s", key, value).isEqualTo("localhost");
        }
    }

    @Test
    void allBaseUrlAndUrlPropertiesInTheEnvironmentPointToLocalhost() {
        final Map<String, String> urls = new LinkedHashMap<>();
        for (final PropertySource<?> source : environment.getPropertySources()) {
            if (source instanceof EnumerablePropertySource<?> enumerable && !isSystemSource(source)) {
                for (final String key : enumerable.getPropertyNames()) {
                    if (key.endsWith("base-url") || key.endsWith(".url")) {
                        urls.put(key, environment.getProperty(key));
                    }
                }
            }
        }
        assertThat(urls).as("url-like properties found in application property sources").isNotEmpty();
        final List<String> external = new ArrayList<>();
        urls.forEach((key, value) -> {
            if (value != null && !value.isBlank() && !"localhost".equals(hostOf(value))) {
                external.add(key + "=" + value);
            }
        });
        assertThat(external).as("url properties pointing to non-localhost hosts").isEmpty();
    }

    @Test
    void allFeedConfigUrlsPointToLocalhost() {
        final List<String> urls = jdbcTemplate.queryForList("SELECT url FROM it_news.feed_config", String.class);
        assertThat(urls).isNotEmpty();
        assertThat(urls).allSatisfy(url -> assertThat(hostOf(url)).as("host of feed %s", url).isEqualTo("localhost"));
    }

    private static boolean isSystemSource(final PropertySource<?> source) {
        final String name = source.getName();
        return StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME.equals(name)
                || StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME.equals(name);
    }

    private static String hostOf(final String url) {
        final String normalized = url.startsWith("jdbc:") ? url.substring("jdbc:".length()) : url;
        final String host = URI.create(normalized).getHost();
        return host == null ? "" : host;
    }
}
