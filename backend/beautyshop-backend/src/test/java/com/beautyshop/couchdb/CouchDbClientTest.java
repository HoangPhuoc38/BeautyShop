package com.beautyshop.couchdb;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CouchDbClientTest {

    @Test
    void findDocumentsUsesMangoSelector() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:5984");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CouchDbClient couchDb = new CouchDbClient(builder.build(), "beauty_shop");

        server.expect(requestTo("http://localhost:5984/beauty_shop/_find"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"selector":{"type":"product"},"limit":500}
                        """))
                .andRespond(withSuccess("""
                        {"docs":[{"_id":"prd001","type":"product"}],"bookmark":"bookmark-1"}
                        """, MediaType.APPLICATION_JSON));

        List<Map<String, Object>> products =
                couchDb.getDocumentsByType("product");

        assertEquals(1, products.size());
        assertEquals("prd001", products.get(0).get("_id"));
        server.verify();
    }

    @Test
    void rejectsEmptyMangoSelector() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:5984");
        CouchDbClient couchDb = new CouchDbClient(builder.build(), "beauty_shop");

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> couchDb.findDocuments(Map.of())
        );
    }

    @Test
    void findDocumentsFollowsBookmarksUntilTheFinalPage() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:5984");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CouchDbClient couchDb = new CouchDbClient(builder.build(), "beauty_shop");

        StringBuilder firstPage = new StringBuilder("{\"docs\":[");
        for (int i = 0; i < 500; i++) {
            if (i > 0) {
                firstPage.append(',');
            }
            firstPage.append("{\"_id\":\"prd").append(i).append("\"}");
        }
        firstPage.append("],\"bookmark\":\"bookmark-1\"}");

        server.expect(requestTo("http://localhost:5984/beauty_shop/_find"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"selector":{"type":"product"},"limit":500}
                        """))
                .andRespond(withSuccess(firstPage.toString(), MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost:5984/beauty_shop/_find"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"selector":{"type":"product"},"limit":500,"bookmark":"bookmark-1"}
                        """))
                .andRespond(withSuccess("""
                        {"docs":[{"_id":"prd500"}],"bookmark":"bookmark-2"}
                        """, MediaType.APPLICATION_JSON));

        List<Map<String, Object>> products =
                couchDb.getDocumentsByType("product");

        assertEquals(501, products.size());
        assertEquals("prd500", products.get(500).get("_id"));
        server.verify();
    }
}
