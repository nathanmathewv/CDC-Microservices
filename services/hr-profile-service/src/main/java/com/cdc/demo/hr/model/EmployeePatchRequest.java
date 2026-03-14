package com.cdc.demo.hr.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;

import java.math.BigDecimal;

public record EmployeePatchRequest(
        String fullName,
        @Email String email,
        String department,
        @DecimalMin("0.00") BigDecimal salary,
        String status
) {
    public boolean hasAnyField() {
        return fullName != null || email != null || department != null || salary != null || status != null;
    }
}
