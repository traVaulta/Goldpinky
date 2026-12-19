package cvrk.matija.repository;

import cvrk.matija.entity.RefiningLotEntity;
import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface RefiningLotRepository extends CrudRepository<RefiningLotEntity, UUID> {

    List<RefiningLotEntity> findByStatusOrderByCreatedAtDesc(String status);

    List<RefiningLotEntity> findAllOrderByCreatedAtDesc();

    List<RefiningLotEntity> findByLotIdIn(List<UUID> lotIds);

    @Query("""
        UPDATE refining_lots
           SET status = :status,
               theoretical_fine_au_grams = :theoreticalFineAuGrams,
               updated_at = NOW()
         WHERE lot_id = :lotId
        """)
    void updateAssayValuation(UUID lotId, String status, BigDecimal theoreticalFineAuGrams);

    @Query("""
        UPDATE refining_lots
           SET status = :status,
               updated_at = NOW()
         WHERE lot_id IN (:lotIds)
        """)
    void updateStatusByLotIds(List<UUID> lotIds, String status);
}
