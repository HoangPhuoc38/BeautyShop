package com.beautyshop.employee;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmployeeControllerTest {

    private final Map<String, Object> bootstrapAdmin = Map.of(
            "_id", "bootstrap_employee_admin",
            "employee_id", "AD"
    );

    @Test
    void preventsDowngradingOrDeactivatingBootstrapAdmin() {
        for (Map.Entry<String, String> change : Map.of(
                "role", "staff",
                "status", "inactive"
        ).entrySet()) {
            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> EmployeeController.validateBootstrapAdminUpdate(
                            bootstrapAdmin,
                            change.getKey().equals("role")
                                    ? change.getValue()
                                    : "admin",
                            change.getKey().equals("status")
                                    ? change.getValue()
                                    : "active"
                    )
            );

            assertEquals(403, exception.getStatusCode().value());
        }
    }

    @Test
    void preventsDeletingBootstrapAdmin() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> EmployeeController.validateBootstrapAdminDeletion(
                        bootstrapAdmin
                )
        );

        assertEquals(403, exception.getStatusCode().value());
    }

    @Test
    void allowsChangingNormalEmployeeRoleAndStatus() {
        assertDoesNotThrow(() ->
                EmployeeController.validateBootstrapAdminUpdate(
                        Map.of("_id", "nv01", "employee_id", "NV01"),
                        "admin",
                        "active"
                )
        );
    }
}
