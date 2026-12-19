package cvrk.matija.repository;

import cvrk.matija.entity.BatchEventEntity;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface BatchEventRepository extends CrudRepository<BatchEventEntity, UUID> {

    List<BatchEventEntity> findByBatchIdOrderByOccurredAtAsc(UUID batchId);
}
