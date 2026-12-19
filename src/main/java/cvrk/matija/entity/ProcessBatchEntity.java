package cvrk.matija.entity;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@MappedEntity("process_batches")
public record ProcessBatchEntity(
        @Id UUID batchId,
        String reactorId,
        String method,
        String status,
        BigDecimal targetFineness,
        BigDecimal inputFineAuGrams,
        @Nullable BigDecimal outputBullionFineAuGrams,
        @Nullable BigDecimal secondaryRecoveryAuGrams,
        @Nullable BigDecimal unaccountedVarianceGrams,
        @Nullable BigDecimal variancePercentage,
        @Nullable Boolean withinTolerance,
        @Nullable String supervisorApprovalRef,
        @DateCreated Instant startedAt,
        @Nullable Instant completedAt
) {}
