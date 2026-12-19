package cvrk.matija.repository;

import cvrk.matija.entity.AssayResultEntity;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface AssayResultRepository extends CrudRepository<AssayResultEntity, UUID> {

    List<AssayResultEntity> findByLotIdOrderByRecordedAtDesc(UUID lotId);

    Optional<AssayResultEntity> findFirstByLotIdOrderByRecordedAtDesc(UUID lotId);
}
