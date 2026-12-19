package cvrk.matija.repository;

import cvrk.matija.entity.ProcessBatchEntity;
import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface ProcessBatchRepository extends CrudRepository<ProcessBatchEntity, UUID> {

    List<ProcessBatchEntity> findByStatusOrderByStartedAtDesc(String status);

    @Query(value = "INSERT INTO batch_input_lots (batch_id, lot_id) VALUES (:batchId, :lotId)", nativeQuery = true)
    void linkInputLot(UUID batchId, UUID lotId);

    @Query(value = "SELECT lot_id FROM batch_input_lots WHERE batch_id = :batchId", nativeQuery = true)
    List<UUID> findInputLotIds(UUID batchId);

    @Query("""
        UPDATE process_batches
           SET status = :status
         WHERE batch_id = :batchId
        """)
    void updateStatus(UUID batchId, String status);

    @Query("""
        UPDATE process_batches
           SET status = 'COMPLETED',
               output_bullion_fine_au_grams = :outputBullionFineAuGrams,
               secondary_recovery_au_grams = :secondaryRecoveryAuGrams,
               unaccounted_variance_grams = :unaccountedVarianceGrams,
               variance_percentage = :variancePercentage,
               within_tolerance = :withinTolerance,
               supervisor_approval_ref = :supervisorApprovalRef,
               completed_at = NOW()
         WHERE batch_id = :batchId
        """)
    void completeBatch(
            UUID batchId,
            BigDecimal outputBullionFineAuGrams,
            BigDecimal secondaryRecoveryAuGrams,
            BigDecimal unaccountedVarianceGrams,
            BigDecimal variancePercentage,
            boolean withinTolerance,
            String supervisorApprovalRef
    );
}
