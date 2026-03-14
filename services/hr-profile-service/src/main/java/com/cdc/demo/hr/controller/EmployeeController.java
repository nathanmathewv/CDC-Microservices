package com.cdc.demo.hr.controller;

import com.cdc.demo.hr.model.EmployeePatchRequest;
import com.cdc.demo.hr.model.EmployeeRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {
    private static final Logger log = LoggerFactory.getLogger(EmployeeController.class);

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert insertEmployee;

    public EmployeeController(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.insertEmployee = new SimpleJdbcInsert(dataSource)
                .withTableName("employee_profile")
                .usingGeneratedKeyColumns("id");
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "hr-profile-service");
    }

    @PostMapping
    public ResponseEntity<?> createEmployee(@Valid @RequestBody EmployeeRequest request) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("full_name", request.fullName());
        payload.put("email", request.email());
        payload.put("department", request.department());
        payload.put("salary", request.salary());
        payload.put("status", "ACTIVE");

        Number employeeId = insertEmployee.executeAndReturnKey(payload);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT id, full_name, email, department, salary, status, updated_at FROM employee_profile WHERE id = ?",
                employeeId.longValue()
        );

        log.info("[HR-API] Employee profile created: id={}, department={}, salary={}", row.get("id"), row.get("department"), row.get("salary"));
        return ResponseEntity.status(HttpStatus.CREATED).body(row);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<?> patchEmployee(@PathVariable long id, @Valid @RequestBody EmployeePatchRequest request) {
        if (!request.hasAnyField()) {
            return ResponseEntity.badRequest().body(Map.of("error", "At least one field is required for patch"));
        }

        StringBuilder sql = new StringBuilder("UPDATE employee_profile SET ");
        Map<Integer, Object> params = new LinkedHashMap<>();
        int index = 1;

        if (request.fullName() != null) {
            sql.append("full_name = ?, ");
            params.put(index++, request.fullName());
        }
        if (request.email() != null) {
            sql.append("email = ?, ");
            params.put(index++, request.email());
        }
        if (request.department() != null) {
            sql.append("department = ?, ");
            params.put(index++, request.department());
        }
        if (request.salary() != null) {
            sql.append("salary = ?, ");
            params.put(index++, request.salary());
        }
        if (request.status() != null) {
            sql.append("status = ?, ");
            params.put(index++, request.status());
        }

        sql.append("updated_at = CURRENT_TIMESTAMP WHERE id = ?");
        params.put(index, id);

        int updated = jdbcTemplate.update(sql.toString(), params.values().toArray());
        if (updated == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Employee not found"));
        }

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT id, full_name, email, department, salary, status, updated_at FROM employee_profile WHERE id = ?",
                id
        );

        log.info("[HR-API] Employee profile updated: id={}, department={}, salary={}, status={}", row.get("id"), row.get("department"), row.get("salary"), row.get("status"));
        return ResponseEntity.ok(row);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteEmployee(@PathVariable long id) {
        int deleted = jdbcTemplate.update("DELETE FROM employee_profile WHERE id = ?", id);
        if (deleted == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Employee not found"));
        }

        log.info("[HR-API] Employee profile deleted: id={}", id);
        return ResponseEntity.ok(Map.of("deletedId", id));
    }
}
