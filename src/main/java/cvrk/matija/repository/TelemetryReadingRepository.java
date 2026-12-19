package cvrk.matija.repository;

import cvrk.matija.entity.TelemetryReadingEntity;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface TelemetryReadingRepository extends CrudRepository<TelemetryReadingEntity, Long> {

    List<TelemetryReadingEntity> findByReactorIdAndMetricTypeAndRecordedAtBetweenOrderByRecordedAtAsc(
            String reactorId,
            String metricType,
            Instant from,
            Instant to
    );

    Optional<TelemetryReadingEntity> findFirstByReactorIdAndMetricTypeOrderByRecordedAtDesc(
            String reactorId,
            String metricType
    );
}
