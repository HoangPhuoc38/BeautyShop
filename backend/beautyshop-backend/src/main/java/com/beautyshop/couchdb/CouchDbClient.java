
package com.beautyshop.couchdb;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class CouchDbClient {

    private static final int MANGO_PAGE_SIZE = 500;

    private final RestClient client;
    private final String database;

    public CouchDbClient(
            RestClient couchDbRestClient,
            @Value("${couchdb.database}") String database) {

        this.client = couchDbRestClient;
        this.database = database;
    }

    // =========================================
    // LẤY DOCUMENT THEO ID
    // =========================================

    @SuppressWarnings("unchecked")
    public Map<String, Object> getDocument(String id) {

        try {
            return client.get()
                    .uri("/{db}/{id}", database, id)
                    .retrieve()
                    .body(Map.class);

        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    // =========================================
    // LẤY TOÀN BỘ DOCUMENT
    // =========================================

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllDocuments() {

        Map<String, Object> response = client.get()
                .uri("/{db}/_all_docs?include_docs=true", database)
                .retrieve()
                .body(Map.class);

        List<Map<String, Object>> result = new ArrayList<>();

        if (response == null) {
            return result;
        }

        List<Map<String, Object>> rows =
                (List<Map<String, Object>>) response.get("rows");

        if (rows == null) {
            return result;
        }

        for (Map<String, Object> row : rows) {

            Map<String, Object> document =
                    (Map<String, Object>) row.get("doc");

            if (document != null
                    && !Boolean.TRUE.equals(document.get("_deleted"))) {

                result.add(document);
            }
        }

        return result;
    }

    public List<Map<String, Object>> getDocumentsByType(String type) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Document type không được để trống.");
        }

        return findDocuments(Map.of("type", type));
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> findDocuments(
            Map<String, Object> selector) {

        if (selector == null || selector.isEmpty()) {
            throw new IllegalArgumentException("Mango selector không được để trống.");
        }

        List<Map<String, Object>> documents = new ArrayList<>();
        String bookmark = null;

        while (true) {
            Map<String, Object> query = new LinkedHashMap<>();
            query.put("selector", selector);
            query.put("limit", MANGO_PAGE_SIZE);
            if (bookmark != null) {
                query.put("bookmark", bookmark);
            }

            Map<String, Object> response = client.post()
                    .uri("/{db}/_find", database)
                    .body(query)
                    .retrieve()
                    .body(Map.class);

            if (response == null) {
                throw new IllegalStateException("CouchDB trả về response Mango rỗng.");
            }

            Object rowsValue = response.get("docs");
            if (!(rowsValue instanceof List<?> rows)) {
                throw new IllegalStateException("CouchDB response Mango thiếu danh sách docs.");
            }

            for (Object value : rows) {
                if (value instanceof Map<?, ?> document) {
                    documents.add((Map<String, Object>) document);
                }
            }

            Object nextBookmarkValue = response.get("bookmark");
            String nextBookmark = nextBookmarkValue instanceof String value
                    ? value
                    : null;

            if (rows.size() < MANGO_PAGE_SIZE) {
                return documents;
            }
            if (nextBookmark == null || nextBookmark.isBlank()
                    || nextBookmark.equals(bookmark)) {
                throw new IllegalStateException(
                        "CouchDB Mango pagination không trả bookmark tiến triển."
                );
            }
            bookmark = nextBookmark;
        }
    }

    // =========================================
    // LƯU DOCUMENT
    // =========================================

    @SuppressWarnings("unchecked")
    public Map<String, Object> saveDocument(
            String id,
            Map<String, Object> document) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Document ID không được để trống."
            );
        }

        if (document == null) {
            throw new IllegalArgumentException(
                    "Document không được null."
            );
        }

        document.put("_id", id);

        Map<String, Object> response = client.put()
                .uri("/{db}/{id}", database, id)
                .body(document)
                .retrieve()
                .body(Map.class);

        if (response != null && response.get("rev") != null) {
            document.put("_rev", response.get("rev"));
        }

        return document;
    }

    // =========================================
    // XÓA DOCUMENT THEO REVISION
    // =========================================

    public void deleteDocument(String id, String revision) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Document ID không được để trống."
            );
        }

        if (revision == null || revision.isBlank()) {
            throw new IllegalArgumentException(
                    "Revision không được để trống."
            );
        }

        client.delete()
                .uri("/{db}/{id}?rev={rev}",
                        database, id, revision)
                .retrieve()
                .toBodilessEntity();
    }

    // =========================================
    // KIỂM TRA DOCUMENT TỒN TẠI
    // =========================================

    public boolean documentExists(String id) {
        return getDocument(id) != null;
    }

    // =========================================
    // GHI / XÓA HÀNG LOẠT (_bulk_docs)
    // =========================================

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> bulkDocuments(
            List<Map<String, Object>> documents) {

        if (documents == null || documents.isEmpty()) {
            return List.of();
        }

        List<Map<String, Object>> results = new ArrayList<>();
        int batchSize = 500;

        for (int start = 0; start < documents.size(); start += batchSize) {
            int end = Math.min(start + batchSize, documents.size());
            List<Map<String, Object>> batch = documents.subList(start, end);

            List<Map<String, Object>> response = client.post()
                    .uri("/{db}/_bulk_docs", database)
                    .body(Map.of("docs", batch))
                    .retrieve()
                    .body(List.class);

            if (response != null) {
                results.addAll(response);
            }
        }

        return results;
    }
}
