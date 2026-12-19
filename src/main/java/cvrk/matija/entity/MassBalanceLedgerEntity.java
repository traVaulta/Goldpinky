package cvrk.matija.entity;

import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@MappedEntity("mass_balance_ledger")
public record MassBalanceLedgerEntity(
        @Id UUID entryId,
        UUID transactionGroup,
        String accountBucket,
        String referenceType,
        UUID referenceId,
        BigDecimal deltaFineAuGrams,
        String recordedBy,
        @DateCreated Instant recordedAt
) {}
