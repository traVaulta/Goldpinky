package cvrk.matija.service;

import cvrk.matija.entity.TelemetryReadingEntity;
import cvrk.matija.model.PlantMassBalanceReport;
import cvrk.matija.model.TelemetryReading;
import cvrk.matija.repository.MassBalanceLedgerRepository;
import cvrk.matija.repository.TelemetryReadingRepository;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class TelemetryAndLedgerService {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryAndLedgerService.class);

    // Sigurnosni pragovi rafinerije
    private static final BigDecimal MAX_FURNACE_TEMP_C = new BigDecimal("1250.0000");
    private static final BigDecimal MIN_SCRUBBER_PH = new BigDecimal("7.5000");
    private static final BigDecimal MAX_NOX_PPM = new BigDecimal("25.0000");

    private final TelemetryReadingRepository telemetryRepository;
    private final MassBalanceLedgerRepository ledgerRepository;

    public TelemetryAndLedgerService(
            TelemetryReadingRepository telemetryRepository,
            MassBalanceLedgerRepository ledgerRepository
    ) {
        this.telemetryRepository = telemetryRepository;
        this.ledgerRepository = ledgerRepository;
    }

    @Transactional
    public void ingestTelemetry(String reactorId, List<TelemetryReading> readings) {
        if (readings == null || readings.isEmpty()) {
            return;
        }

        List<TelemetryReadingEntity> entities = new ArrayList<>(readings.size());

        for (TelemetryReading r : readings) {
            String metricType = r.getMetricType().getValue();
            BigDecimal value = r.getValue().setScale(4, RoundingMode.HALF_EVEN);
            Instant recordedAt = r.getTimestamp().toInstant();

            checkSafetyThresholds(reactorId, metricType, value, r.getUnit());

            entities.add(new TelemetryReadingEntity(
                    null, // Generira PostgreSQL BIGSERIAL
                    reactorId,
                    metricType,
                    value,
                    r.getUnit(),
                    recordedAt
            ));
        }

        telemetryRepository.saveAll(entities);
    }

    public PlantMassBalanceReport getPlantMassBalance(ZonedDateTime periodStart, ZonedDateTime periodEnd) {
        if (periodEnd.isBefore(periodStart)) {
            throw new HttpStatusException(
                    HttpStatus.BAD_REQUEST,
                    "periodEnd must be after periodStart"
            );
        }

        Instant from = periodStart.toInstant();
        Instant to = periodEnd.toInstant();

        // 1. Ukupno zaprimljeno i analizirano zlato u zadanom periodu (ulaz iz EXTERNAL_SUPPLIER)
        BigDecimal totalIntake = ledgerRepository
                .sumNetMovementByBucketAndPeriod("EXTERNAL_SUPPLIER", from, to)
                .negate()
                .setScale(4, RoundingMode.HALF_EVEN);

        // 2. Trenutno stanje zlata u procesu (aktivni reaktori + sekundarni oporavak troske) na kraju perioda
        BigDecimal wipBalance = ledgerRepository.getCurrentBalanceAsOf("WORK_IN_PROGRESS", to);
        BigDecimal secondaryRecoveryBalance = ledgerRepository.getCurrentBalanceAsOf("SECONDARY_RECOVERY", to);
        BigDecimal totalWorkInProgress = wipBalance
                .add(secondaryRecoveryBalance)
                .setScale(4, RoundingMode.HALF_EVEN);

        // 3. Ukupno lijevano čisto zlato u polugama u zadanom periodu
        BigDecimal totalBullionProduced = ledgerRepository
                .sumNetMovementByBucketAndPeriod("FINISHED_BULLION", from, to)
                .setScale(4, RoundingMode.HALF_EVEN);

        // 4. Neto neobračunato odstupanje (negativan broj označava gubitak u procesu)
        BigDecimal netUnaccountedVariance = ledgerRepository
                .sumNetMovementByBucketAndPeriod("VARIANCE_LOSS_GAIN", from, to)
                .negate()
                .setScale(4, RoundingMode.HALF_EVEN);

        return new PlantMassBalanceReport(
                periodStart,
                periodEnd,
                totalIntake,
                totalWorkInProgress,
                totalBullionProduced,
                netUnaccountedVariance
        );
    }

    private void checkSafetyThresholds(String reactorId, String metricType, BigDecimal value, String unit) {
        switch (metricType) {
            case "FURNACE_TEMP_C" -> {
                if (value.compareTo(MAX_FURNACE_TEMP_C) > 0) {
                    LOG.warn("ALARM [{}]: Temperatura peći {} {} premašuje gornji prag ({} C)!",
                            reactorId, value, unit, MAX_FURNACE_TEMP_C);
                }
            }
            case "SCRUBBER_PH" -> {
                if (value.compareTo(MIN_SCRUBBER_PH) < 0) {
                    LOG.warn("ALARM [{}]: pH skrubera pao na {} {} (ispod minimalnih {})!",
                            reactorId, value, unit, MIN_SCRUBBER_PH);
                }
            }
            case "NOX_PPM" -> {
                if (value.compareTo(MAX_NOX_PPM) > 0) {
                    LOG.warn("ALARM [{}]: Koncentracija NOx plinova {} {} premašuje granicu ({} PPM)!",
                            reactorId, value, unit, MAX_NOX_PPM);
                }
            }
            default -> {
                // RECTIFIER_AMPS, RECTIFIER_VOLTS - normalno praćenje
            }
        }
    }
}
