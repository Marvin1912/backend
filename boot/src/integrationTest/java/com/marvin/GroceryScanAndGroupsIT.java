package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

/** Bon-Scan (Gewichtsware, Artikelnamen mit Summenwoertern, Bildformate) und Loeschen von Artikelgruppen (grocery). */
class GroceryScanAndGroupsIT extends AbstractIntegrationTest {

    /** WebP-Kopf plus Markierung, auf die der Stub anthropic-receipt-ocr-weighed-goods matcht. */
    private static final byte[] WEBP = "RIFF \0\0\0WEBPVP8 it-weighed-goods".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] HEIC = HexFormat.of().parseHex("000000186674797068656963");

    @BeforeEach
    void prepare() {
        truncateDataTables();
        resetWireMockJournal();
    }

    @Test
    void webpScanKeepsAllPositionsIncludingWeighedGoods() {
        final String location = uploadWebp();

        final List<JsonNode> calls = wireMockRequests("/v1/messages");
        assertThat(calls).hasSize(1);
        assertThat(calls.get(0).get("body").asText()).contains("\"media_type\":\"image/webp\"", "weight in kilograms");

        final JsonNode items = getJson(location + "/items");
        assertThat(names(items)).containsExactlyInAnyOrder("Müsli Bar", "Total Reiniger", "Bananen", "Kartoffeln");
        assertThat(byName(items, "Bananen").get("quantity").decimalValue()).isEqualByComparingTo("0.532");
        assertThat(byName(items, "Bananen").get("price").decimalValue()).isEqualByComparingTo("1.06");
        assertThat(byName(items, "Kartoffeln").get("quantity").decimalValue()).isEqualByComparingTo("1.25");
        assertThat(byName(items, "Müsli Bar").get("quantity").toString()).isEqualTo("2");
    }

    @Test
    void weighedItemCanBeEditedAndAppearsInPriceHistory() {
        final String location = uploadWebp();
        final long itemId = byName(getJson(location + "/items"), "Bananen").get("id").asLong();

        final JsonNode updated = parseJson(webTestClient.put().uri(location + "/items/" + itemId)
                .bodyValue(Map.of("name", "Bananen", "quantity", 0.756, "singlePrice", 1.99))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(updated.get("quantity").decimalValue()).isEqualByComparingTo("0.756");
        assertThat(updated.get("price").decimalValue()).isEqualByComparingTo("1.50");

        final long groupId = createGroup("Obst");
        assign(articleId("bananen"), groupId);
        final JsonNode history = getJson("/receipts/groups/" + groupId + "/history");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("quantity").decimalValue()).isEqualByComparingTo("0.756");
        assertThat(history.get(0).get("singlePrice").decimalValue()).isEqualByComparingTo("1.99");
    }

    @Test
    void heicUploadIsRejectedWithoutCallingAnthropic() {
        final JsonNode error = parseJson(upload(HEIC, "receipt.heic")
                .expectStatus().isEqualTo(415)
                .expectBody(String.class).returnResult().getResponseBody());

        assertThat(error.get("message").asText()).contains("Bildformat");
        assertThat(wireMockRequests("/v1/messages")).isEmpty();
        assertThat(count("grocery.receipt")).isZero();
    }

    @Test
    void groupWithSuggestionsInEveryStateCanBeDeleted() {
        uploadWebp();
        final long groupId = createGroup("Vorrat");
        final long accepted = insertSuggestion(articleId("müsli bar"), groupId);
        final long rejected = insertSuggestion(articleId("bananen"), groupId);
        insertSuggestion(articleId("kartoffeln"), groupId);
        webTestClient.post().uri("/articles/matching/suggestions/" + accepted + "/accept").exchange().expectStatus().isOk();
        webTestClient.post().uri("/articles/matching/suggestions/" + rejected + "/reject").exchange().expectStatus().is2xxSuccessful();

        webTestClient.delete().uri("/article-groups/" + groupId).exchange().expectStatus().isNoContent();

        assertThat(count("grocery.article_group")).isZero();
        assertThat(count("grocery.article_group_suggestion")).isZero();
        final JsonNode articles = getJson("/articles");
        assertThat(articles).hasSize(4);
        articles.forEach(article -> assertThat(article.hasNonNull("groupId")).isFalse());

        final long newGroupId = createGroup("Neu");
        assign(articleId("müsli bar"), newGroupId);
    }

    private String uploadWebp() {
        return upload(WEBP, "receipt.webp")
                .expectStatus().isCreated()
                .returnResult(Void.class)
                .getResponseHeaders().getFirst(HttpHeaders.LOCATION);
    }

    private WebTestClient.ResponseSpec upload(final byte[] content, final String filename) {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return filename;
            }
        }).contentType(MediaType.APPLICATION_OCTET_STREAM);
        return webTestClient.post().uri("/receipts")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(body.build()))
                .exchange();
    }

    private JsonNode getJson(final String uri) {
        return parseJson(webTestClient.get().uri(uri).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }

    private long createGroup(final String name) {
        return parseJson(webTestClient.post().uri("/article-groups")
                .bodyValue(Map.of("name", name))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class).returnResult().getResponseBody()).get("id").asLong();
    }

    private void assign(final long articleId, final long groupId) {
        webTestClient.patch().uri("/articles/" + articleId + "/group")
                .bodyValue(Map.of("groupId", groupId))
                .exchange()
                .expectStatus().isOk();
    }

    private long articleId(final String normalizedName) {
        return jdbcTemplate.queryForObject("SELECT id FROM grocery.article WHERE normalized_name = ?", Long.class, normalizedName);
    }

    private long insertSuggestion(final long articleId, final long groupId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO grocery.article_group_suggestion "
                        + "(article_id, suggested_group_id, score, source, status, creation_date, last_modified) "
                        + "VALUES (?, ?, 0.8, 'HEURISTIC', 'PENDING', now(), now()) RETURNING id",
                Long.class, articleId, groupId);
    }

    private long count(final String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }

    private static List<String> names(final JsonNode items) {
        return StreamSupport.stream(items.spliterator(), false).map(item -> item.get("name").asText()).toList();
    }

    private static JsonNode byName(final JsonNode items, final String name) {
        return StreamSupport.stream(items.spliterator(), false)
                .filter(item -> name.equals(item.get("name").asText()))
                .findFirst()
                .orElseThrow();
    }
}
