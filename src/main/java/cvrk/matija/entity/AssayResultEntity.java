package cvrk.matija.entity;

import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@MappedEntity("assay_results")
public record AssayResultEntity(
        @Id UUID assayId,
        UUID lotId,
        String method,
        BigDecimal auFineness,
        BigDecimal agFineness,
        String assayerId,
        BigDecimal calculatedFineAuGrams,
        @DateCreated Instant recordedAt
) {}
