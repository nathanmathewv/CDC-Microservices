package com.cdc.demo.payroll.cdc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CdcEventProcessor {
    private static final Logger log = LoggerFactory.getLogger(CdcEventProcessor.class);

    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_BOLD = "\u001B[1m";
    private static final String ANSI_CDC = "\u001B[95m";
    private static final String ANSI_ACTION = "\u001B[92m";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JdbcTemplate jdbcTemplate;

    public CdcEventProcessor(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Value("${app.topic}")
    private String topic;

    @KafkaListener(topics = "${app.topic}")
    public void onMessage(ConsumerRecord<String, String> record) {
        try {
            String message = record.value();
            if (message == null || message.isBlank()) {
                return;
            }

            JsonNode root = objectMapper.readTree(message);
            JsonNode event = root.has("payload") ? root.path("payload") : root;

            String op = event.path("op").asText("?");
            JsonNode source = event.path("source");
            JsonNode after = event.path("after");
            JsonNode before = event.path("before");

            JsonNode activeRow = switch (op) {
                case "c", "u", "r" -> after;
                case "d" -> before;
                default -> event;
            };

            System.out.println(ANSI_BOLD + ANSI_CDC + "[CDC-CHANGE]" + ANSI_RESET
                    + " topic=" + topic
                    + " op=" + op
                    + " source=" + source.path("db").asText("?") + "." + source.path("table").asText("?")
                    + " binlog=" + source.path("file").asText("?") + ":" + source.path("pos").asLong(-1)
                    + " payload=" + activeRow.toString());

            if ("d".equals(op)) {
                handleDelete(activeRow);
                return;
            }

            if ("c".equals(op) || "u".equals(op) || "r".equals(op)) {
                handleUpsert(activeRow, op, source);
            }
        } catch (Exception ex) {
            log.error("Failed to process CDC event", ex);
        }
    }

    private void handleUpsert(JsonNode row, String op, JsonNode source) {
        long employeeId = row.path("id").asLong();
        String fullName = row.path("full_name").asText();
        String department = row.path("department").asText();
        BigDecimal salary = parseSalary(row.path("salary"));
        if (salary == null) {
            log.warn("Skipping event due to unparsable salary. employeeId={}, op={}, file={}, pos={}",
                    employeeId, op, source.path("file").asText("?"), source.path("pos").asLong(-1));
            return;
        }
        String payrollStatus = salary.compareTo(BigDecimal.valueOf(100000)) >= 0 ? "REVIEW_REQUIRED" : "AUTO_APPROVED";
        String note = "Synced from HR profile via CDC";

        jdbcTemplate.update(
                """
                INSERT INTO payroll_ledger (hr_employee_id, full_name, department, salary, payroll_status, sync_note, last_event_type, deleted_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, NULL)
                ON DUPLICATE KEY UPDATE
                    full_name = VALUES(full_name),
                    department = VALUES(department),
                    salary = VALUES(salary),
                    payroll_status = VALUES(payroll_status),
                    sync_note = VALUES(sync_note),
                    last_event_type = VALUES(last_event_type),
                    deleted_at = NULL
                """,
                employeeId, fullName, department, salary, payrollStatus, note, op
        );

        System.out.println(ANSI_BOLD + ANSI_ACTION + "[PAYROLL-ACTION]" + ANSI_RESET
                + " employeeId=" + employeeId
                + " action=UPSERT_LEDGER"
                + " payrollStatus=" + payrollStatus
                + " salary=" + salary);
    }

    private void handleDelete(JsonNode row) {
        long employeeId = row.path("id").asLong();

        int updated = jdbcTemplate.update(
                """
                UPDATE payroll_ledger
                SET last_event_type = 'd',
                    sync_note = 'Employee removed in HR. Ledger marked historical.',
                    deleted_at = CURRENT_TIMESTAMP
                WHERE hr_employee_id = ?
                """,
                employeeId
        );

        System.out.println(ANSI_BOLD + ANSI_ACTION + "[PAYROLL-ACTION]" + ANSI_RESET
                + " employeeId=" + employeeId
                + " action=MARK_AS_DELETED"
                + " rowsUpdated=" + updated);
    }

    private BigDecimal parseSalary(JsonNode salaryNode) {
        if (salaryNode == null || salaryNode.isNull()) {
            return null;
        }

        if (salaryNode.isNumber()) {
            return salaryNode.decimalValue();
        }

        if (salaryNode.isTextual()) {
            String raw = salaryNode.asText();
            if (raw == null || raw.isBlank()) {
                return null;
            }

            try {
                return new BigDecimal(raw);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        return null;
    }
}
