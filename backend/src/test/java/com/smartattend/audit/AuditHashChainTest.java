package com.smartattend.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class AuditHashChainTest {

    @Test
    void detectsTamperingInHashChain() {
        AuditLogRepository repo = Mockito.mock(AuditLogRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);
        AuditService service = new AuditService(repo, userRepo, new ObjectMapper());

        User actor = new User();
        actor.setId(1L);

        Instant t1 = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        String json1 = service.toCanonicalJson(Map.of("b", 2, "a", 1));
        String h1 = service.computeRecordHash(
                AuditService.GENESIS_PREV_HASH, 1L, 1L, "LOGIN_SUCCESS", "USER", "1", json1, t1);

        AuditLog row1 = new AuditLog();
        row1.setSequenceNo(1L);
        row1.setActorUser(actor);
        row1.setAction("LOGIN_SUCCESS");
        row1.setEntityType("USER");
        row1.setEntityId("1");
        row1.setDetailsJson("{\"a\":1,\"b\":2}");
        row1.setOccurredAt(t1);
        row1.setPrevHash(AuditService.GENESIS_PREV_HASH);
        row1.setRecordHash(h1);

        Instant t2 = t1.plusSeconds(5);
        String json2 = service.toCanonicalJson(Map.of("status", "OPEN"));
        String h2 = service.computeRecordHash(
                h1, 2L, 1L, "SESSION_OPENED", "ATTENDANCE_SESSION", "10", json2, t2);

        AuditLog row2 = new AuditLog();
        row2.setSequenceNo(2L);
        row2.setActorUser(actor);
        row2.setAction("SESSION_OPENED");
        row2.setEntityType("ATTENDANCE_SESSION");
        row2.setEntityId("10");
        row2.setDetailsJson(json2);
        row2.setOccurredAt(t2);
        row2.setPrevHash(h1);
        row2.setRecordHash(h2);

        when(repo.findAllByOrderBySequenceNoAsc()).thenReturn(List.of(row1, row2));
        assertThat(service.verifyChain().valid()).isTrue();

        // Tamper with row2 details_json
        row2.setDetailsJson("{\"status\":\"CANCELLED\"}");
        var broken = service.verifyChain();
        assertThat(broken.valid()).isFalse();
        assertThat(broken.firstBrokenSequenceNo()).isEqualTo(2L);
    }
}
