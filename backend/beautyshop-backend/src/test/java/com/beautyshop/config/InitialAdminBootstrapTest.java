package com.beautyshop.config;

import com.beautyshop.couchdb.CouchDbClient;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InitialAdminBootstrapTest {

    @Test
    void createsInitialAdminOnlyWhenDatabaseHasNoUsers() {
        CouchDbClient couchDb = mock(CouchDbClient.class);
        when(couchDb.getDocumentsByType("user")).thenReturn(List.of());
        when(couchDb.getDocument(anyString())).thenReturn(null);
        when(couchDb.saveDocument(anyString(), anyMap()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        new InitialAdminBootstrap(couchDb, "demo.admin", "StrongPass123")
                .run(null);

        verify(couchDb).saveDocument(
                org.mockito.ArgumentMatchers.eq("bootstrap_employee_admin"),
                org.mockito.ArgumentMatchers.argThat(
                        doc -> "employee".equals(doc.get("type"))
                                && "AD".equals(doc.get("employee_id"))
                )
        );
        verify(couchDb).saveDocument(
                org.mockito.ArgumentMatchers.eq("bootstrap_admin_demo.admin"),
                org.mockito.ArgumentMatchers.argThat(doc ->
                        "admin".equals(doc.get("role"))
                                && "AD".equals(doc.get("employee_id"))
                                && Boolean.TRUE.equals(doc.get("must_change_password"))
                                && new BCryptPasswordEncoder().matches(
                                "StrongPass123",
                                String.valueOf(doc.get("password_hash"))
                        )
                )
        );
    }

    @Test
    void skipsBootstrapWhenAnAccountAlreadyExists() {
        CouchDbClient couchDb = mock(CouchDbClient.class);
        when(couchDb.getDocumentsByType("user"))
                .thenReturn(List.of(Map.of("_id", "user:existing")));

        new InitialAdminBootstrap(couchDb, "demo.admin", "StrongPass123")
                .run(null);

        verify(couchDb, never()).saveDocument(anyString(), anyMap());
    }

    @Test
    void rejectsWeakBootstrapPassword() {
        CouchDbClient couchDb = mock(CouchDbClient.class);
        when(couchDb.getDocumentsByType("user")).thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> new InitialAdminBootstrap(couchDb, "demo.admin", "weakpass")
                        .run(null)
        );
    }
}
