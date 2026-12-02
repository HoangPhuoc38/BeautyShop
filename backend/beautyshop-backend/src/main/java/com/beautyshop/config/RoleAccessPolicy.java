package com.beautyshop.config;

import java.util.Locale;

public final class RoleAccessPolicy {

    public boolean isAllowed(
            String roleValue,
            String methodValue,
            String path,
            String paymentMethod) {

        String role = normalize(roleValue).replaceFirst("^role_", "");
        String method = methodValue == null
            ? ""
            : methodValue.trim().toUpperCase(Locale.ROOT);

        if ("admin".equals(role)) {
            return true;
        }

        if (!"staff".equals(role)) {
            return false;
        }

        if (path.startsWith("/api/users")) {
            return false;
        }

        if (path.startsWith("/api/employees")) {
            return "GET".equals(method);
        }

        if (path.startsWith("/api/products")
                || path.startsWith("/api/services")) {
            return !isBackupPath(path) && "GET".equals(method);
        }

        if (path.startsWith("/api/customers")) {
            if (isBackupPath(path)) {
                return false;
            }

            if ("GET".equals(method)
                    || "POST".equals(method)
                    || "PUT".equals(method)) {
                return true;
            }
            return false;
        }

        if (path.startsWith("/api/appointments")) {
            if ("GET".equals(method)
                    || "POST".equals(method)
                    || "PUT".equals(method)) {
                return true;
            }

            return false;
        }

        if (path.startsWith("/api/invoices")) {
            if ("/api/invoices/statistics".equals(path)) {
                return false;
            }

            return "GET".equals(method) || "POST".equals(method);
        }

        if (path.startsWith("/api/payments")) {
            if ("/api/payments/statistics".equals(path)) {
                return false;
            }

            if (path.matches("/api/payments/invoices/[^/]+/confirm")
                    && "POST".equals(method)) {
                return "cash".equals(normalize(paymentMethod));
            }

            if (path.matches("/api/payments/invoices/[^/]+/cancel")
                    && "POST".equals(method)) {
                return false;
            }

            return "GET".equals(method);
        }

        if (path.startsWith("/api/loyalty")) {
            return false;
        }

        if (path.startsWith("/api/data")) {
            return false;
        }

        return path.startsWith("/api/auth/")
                && "POST".equals(method)
                && "/api/auth/change-password".equals(path);
    }

    private boolean isBackupPath(String path) {
        return path.endsWith("/backup");
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}