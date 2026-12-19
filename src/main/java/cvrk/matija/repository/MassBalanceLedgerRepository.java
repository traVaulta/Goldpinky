package cvrk.matija.repository;

import cvrk.matija.entity.MassBalanceLedgerEntity;
import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface MassBalanceLedgerRepository extends CrudRepository<MassBalanceLedgerEntity, UUID> {

    List<MassBalanceLedgerEntity> findByTransactionGroup(UUID transactionGroup);

    @Query("""
        SELECT COALESCE(SUM(delta_fine_au_grams), 0.0000)
          FROM mass_balance_ledger
         WHERE account_bucket = :accountBucket
           AND recorded_at >= :from
           AND recorded_at <= :to
        """)
    BigDecimal sumNetMovementByBucketAndPeriod(String accountBucket, Instant from, Instant to);

    @Query("""
        SELECT COALESCE(SUM(delta_fine_au_grams), 0.0000)
          FROM mass_balance_ledger
         WHERE account_bucket = :accountBucket
           AND recorded_at <= :asOf
        """)
    BigDecimal getCurrentBalanceAsOf(String accountBucket, Instant asOf);
}
