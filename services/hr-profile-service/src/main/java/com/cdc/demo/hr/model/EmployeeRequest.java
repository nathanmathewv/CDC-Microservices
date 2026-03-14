package com.cdc.demo.hr.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

public record EmployeeRequest(
        @NotBlank String fullName,
        @Email @NotBlank String email,
        @NotBlank String department,
        @DecimalMin("0.00") BigDecimal salary
) {
}
