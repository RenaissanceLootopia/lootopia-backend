package org.example.lootopiabackend.audit;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    long countByTypeAndUserIdAndOccurredAtAfter(AuditEventType type, UUID userId, Instant since);

    Optional<AuditEvent> findFirstByTypeAndUserIdAndOccurredAtAfterOrderByOccurredAtDesc(
            AuditEventType type, UUID userId, Instant since);
}
