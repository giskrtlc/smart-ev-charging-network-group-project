package com.smartev.billing.repository;

import com.smartev.billing.domain.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    Optional<Invoice> findBySessionId(UUID sessionId);

    Optional<Invoice> findBySessionIdAndUserId(UUID sessionId, UUID userId);

    Optional<Invoice> findByIdAndUserId(UUID id, UUID userId);

    List<Invoice> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
