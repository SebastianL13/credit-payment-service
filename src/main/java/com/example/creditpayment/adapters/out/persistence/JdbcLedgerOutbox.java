package com.example.creditpayment.adapters.out.persistence;

import com.example.creditpayment.application.port.LedgerOutbox;
import com.example.creditpayment.domain.model.Allocation;
import com.example.creditpayment.domain.model.PaymentConcept;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
public class JdbcLedgerOutbox implements LedgerOutbox {

    private static final int MAX_ERROR = 300;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final TransactionTemplate transaction;

    public JdbcLedgerOutbox(JdbcTemplate jdbc, ObjectMapper json, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.json = json;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    private static OffsetDateTime ts(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    public void enqueue(UUID paymentId, String reference, String creditNumber, BigDecimal amount,
                        List<Allocation> concepts, Instant now) {
        ArrayNode array = json.createArrayNode();
        concepts.forEach(c -> array.addObject().put("concepto", c.concept().name())
                .put("valor", c.amount().toPlainString()));
        jdbc.update("insert into ledger_outbox (id, payment_id, reference, credit_number, amount, concepts, status, "
                        + "attempts, next_attempt_at, created_at) values (?, ?, ?, ?, ?, ?, 'PENDING', 0, ?, ?)",
                UUID.randomUUID(), paymentId, reference, creditNumber, amount, array.toString(), ts(now), ts(now));
    }

    @Override
    public List<Message> claimDue(int limit, Instant now, Instant leaseUntil) {
        return transaction.execute(status -> {
            List<Message> due = jdbc.query("select id, payment_id, reference, credit_number, amount, concepts, attempts "
                            + "from ledger_outbox where status in ('PENDING', 'SENDING') and next_attempt_at <= ? "
                            + "order by next_attempt_at limit ? for update skip locked",
                    (rs, i) -> toMessage(rs), ts(now), limit);
            List<Message> claimed = new ArrayList<>();
            for (Message m : due) {
                jdbc.update("update ledger_outbox set status = 'SENDING', attempts = attempts + 1, "
                        + "next_attempt_at = ? where id = ?", ts(leaseUntil), m.id());
                claimed.add(new Message(m.id(), m.paymentId(), m.reference(), m.creditNumber(), m.amount(),
                        m.concepts(), m.attempts() + 1));
            }
            return claimed;
        });
    }

    private Message toMessage(ResultSet rs) throws SQLException {
        try {
            List<Allocation> concepts = new ArrayList<>();
            for (JsonNode node : json.readTree(rs.getString("concepts"))) {
                concepts.add(new Allocation(PaymentConcept.valueOf(node.get("concepto").asText()),
                        new BigDecimal(node.get("valor").asText())));
            }
            return new Message(rs.getObject("id", UUID.class), rs.getObject("payment_id", UUID.class),
                    rs.getString("reference"), rs.getString("credit_number"), rs.getBigDecimal("amount"), concepts,
                    rs.getInt("attempts"));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Corrupt outbox concepts", e);
        }
    }

    @Override
    public void markSent(UUID id, String movementId, Instant now) {
        jdbc.update("update ledger_outbox set status = 'SENT', ledger_movement_id = ?, sent_at = ?, last_error = null "
                + "where id = ?", movementId, ts(now), id);
    }

    @Override
    public void reschedule(UUID id, Instant nextAttemptAt, String error) {
        jdbc.update("update ledger_outbox set status = 'PENDING', next_attempt_at = ?, last_error = ? where id = ?",
                ts(nextAttemptAt), truncate(error), id);
    }

    @Override
    public void markFailed(UUID id, String error) {
        jdbc.update("update ledger_outbox set status = 'FAILED', last_error = ? where id = ?", truncate(error), id);
    }

    @Override
    public Map<String, Long> countByStatus() {
        Map<String, Long> counts = new HashMap<>();
        jdbc.query("select status, count(*) c from ledger_outbox group by status",
                rs -> {
                    counts.put(rs.getString("status"), rs.getLong("c"));
                });
        return counts;
    }

    private static String truncate(String error) {
        return error == null ? null : error.substring(0, Math.min(error.length(), MAX_ERROR));
    }
}
