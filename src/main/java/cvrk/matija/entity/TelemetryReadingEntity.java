package cvrk.matija.entity;

import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.math.BigDecimal;
import java.time.Instant;

@MappedEntity("telemetry_readings")
public record TelemetryReadingEntity(
        @Id @GeneratedValue Long readingId,
        String reactorId,
        String metricType,
        BigDecimal value,
        String unit,
        Instant recordedAt
) {}
