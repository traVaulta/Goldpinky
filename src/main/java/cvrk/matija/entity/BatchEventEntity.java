package cvrk.matija.entity;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@MappedEntity("batch_events")
public record BatchEventEntity(
        @Id UUID eventId,
        UUID batchId,
        String eventType,
        @Nullable String reagentName,
        @Nullable BigDecimal quantity,
        @Nullable String unit,
        @Nullable String notes,
        String operatorId,
        @DateCreated Instant occurredAt
) {}
