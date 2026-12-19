package cvrk.matija.repository;

import cvrk.matija.entity.BullionBarEntity;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface BullionBarRepository extends CrudRepository<BullionBarEntity, UUID> {

    List<BullionBarEntity> findByBatchIdOrderBySerialNumberAsc(UUID batchId);

    Optional<BullionBarEntity> findBySerialNumber(String serialNumber);
}
