package cvrk.matija.entity;

import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@MappedEntity("bullion_bars")
public record BullionBarEntity(
        @Id UUID barId,
        UUID batchId,
        String serialNumber,
        BigDecimal grossWeightGrams,
        BigDecimal finalAuFineness,
        BigDecimal fineAuGrams,
        @DateCreated Instant castAt
) {}
