package com.beautyshop.employee;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmployeeCodeGenerationTest {

    @Test
    void startsAtNv01WhenThereAreNoNumberedEmployeeCodes() {
        assertEquals(
                "NV01",
                EmployeeController.nextEmployeeCode(List.of(
                        Map.of("employee_id", "AD"),
                        Map.of("employee_id", "SAMPLE-EMP-001")
                ))
        );
    }

    @Test
    void incrementsAfterHighestNvCodeAndIgnoresOtherCodeFormats() {
        assertEquals(
                "NV12",
                EmployeeController.nextEmployeeCode(List.of(
                        Map.of("employee_id", "AD"),
                        Map.of("employee_id", "NV02"),
                        Map.of("employee_id", "nv11"),
                        Map.of("employee_id", "EMP999")
                ))
        );
    }

    @Test
    void continuesWithThreeDigitsAfterNv99() {
        assertEquals(
                "NV100",
                EmployeeController.nextEmployeeCode(List.of(
                        Map.of("employee_id", "NV99")
                ))
        );
    }
}
