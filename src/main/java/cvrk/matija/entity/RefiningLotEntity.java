package cvrk.matija.entity;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.DateUpdated;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@MappedEntity("refining_lots")
public record RefiningLotEntity(
        @Id UUID lotId,
        String supplierId,
        String materialType,
        BigDecimal grossWeightGrams,
        BigDecimal netWeightGrams,
        @Nullable String scaleDeviceId,
        String status,
        @Nullable BigDecimal theoreticalFineAuGrams,
        @DateCreated Instant createdAt,
        @DateUpdated Instant updatedAt
) {}
