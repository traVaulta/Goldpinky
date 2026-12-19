package cvrk.matija.service;

import cvrk.matija.entity.*;
import cvrk.matija.model.*;
import cvrk.matija.repository.*;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Singleton
public class BatchRefiningService {

    private static final BigDecimal THOUSAND = new BigDecimal("1000.000");
    private static final BigDecimal HUNDRED = new BigDecimal("100.0000");
    private static final BigDecimal TOLERANCE_THRESHOLD_PERCENT = new BigDecimal("0.0500");

    private final ProcessBatchRepository batchRepository;
    private final RefiningLotRepository lotRepository;
    private final BatchEventRepository eventRepository;
    private final BullionBarRepository barRepository;
    private final MassBalanceLedgerRepository ledgerRepository;

    public BatchRefiningService(
            ProcessBatchRepository batchRepository,
            RefiningLotRepository lotRepository,
            BatchEventRepository eventRepository,
            BullionBarRepository barRepository,
            MassBalanceLedgerRepository ledgerRepository
    ) {
        this.batchRepository = batchRepository;
        this.lotRepository = lotRepository;
        this.eventRepository = eventRepository;
        this.barRepository = barRepository;
        this.ledgerRepository = ledgerRepository;
    }

    @Transactional
    public ProcessBatch startBatch(CreateBatchRequest request, String operatorId) {
        List<UUID> requestedLotIds = request.getInputLotIds();
        List<RefiningLotEntity> lots = lotRepository.findByLotIdIn(requestedLotIds);

        if (lots.size() != requestedLotIds.size()) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "One or more input lots do not exist");
        }

        BigDecimal totalInputFineAu = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
        for (RefiningLotEntity lot : lots) {
            if (!LotStatus.ASSAYED.getValue().equals(lot.status()) || lot.theoreticalFineAuGrams() == null) {
                throw new HttpStatusException(
                        HttpStatus.CONFLICT,
                        "Lot " + lot.lotId() + " must be ASSAYED before refining (current: " + lot.status() + ")"
                );
            }
            totalInputFineAu = totalInputFineAu.add(lot.theoreticalFineAuGrams());
        }

        if (totalInputFineAu.compareTo(BigDecimal.ZERO) <= 0) {
            throw new HttpStatusException(HttpStatus.BAD_REQUEST, "Total fine gold input must be greater than zero");
        }

        UUID batchId = UUID.randomUUID();
        Instant now = Instant.now();

        ProcessBatchEntity batchEntity = new ProcessBatchEntity(
                batchId,
                request.getReactorId(),
                request.getMethod().getValue(),
                ProcessBatchStatus.RUNNING.getValue(),
                request.getTargetFineness().setScale(3, RoundingMode.HALF_EVEN),
                totalInputFineAu,
                null,
                null,
                null,
                null,
                null,
                null,
                now,
                null
        );
        batchRepository.save(batchEntity);

        for (UUID lotId : requestedLotIds) {
            batchRepository.linkInputLot(batchId, lotId);
        }
        lotRepository.updateStatusByLotIds(requestedLotIds, LotStatus.IN_REFINING.getValue());

        // Move gold from INTAKE_VAULT -> WORK_IN_PROGRESS
        UUID txGroup = UUID.randomUUID();
        ledgerRepository.saveAll(List.of(
                new MassBalanceLedgerEntity(
                        UUID.randomUUID(),
                        txGroup,
                        "INTAKE_VAULT",
                        "BATCH",
                        batchId,
                        totalInputFineAu.negate(),
                        operatorId,
                        now
                ),
                new MassBalanceLedgerEntity(
                        UUID.randomUUID(),
                        txGroup,
                        "WORK_IN_PROGRESS",
                        "BATCH",
                        batchId,
                        totalInputFineAu,
                        operatorId,
                        now
                )
        ));

        return toApiModel(batchEntity);
    }

    @Transactional
    public ProcessBatch recordBatchEvent(UUID batchId, BatchEventRequest request) {
        ProcessBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new HttpStatusException(HttpStatus.NOT_FOUND, "Batch not found: " + batchId));

        if (ProcessBatchStatus.COMPLETED.getValue().equals(batch.status())) {
            throw new HttpStatusException(HttpStatus.CONFLICT, "Cannot add events to a COMPLETED batch");
        }

        Instant now = Instant.now();
        BatchEventEntity event = new BatchEventEntity(
                UUID.randomUUID(),
                batchId,
                request.getEventType().getValue(),
                request.getReagentName(),
                request.getQuantity() != null ? request.getQuantity().setScale(4, RoundingMode.HALF_EVEN) : null,
                request.getUnit(),
                request.getNotes(),
                request.getOperatorId(),
                now
        );
        eventRepository.save(event);

        String updatedStatus = batch.status();
        if ("EMERGENCY_HOLD".equals(request.getEventType().getValue())) {
            updatedStatus = ProcessBatchStatus.HALTED_ALARM.getValue();
            batchRepository.updateStatus(batchId, updatedStatus);
        }

        ProcessBatchEntity updated = new ProcessBatchEntity(
                batch.batchId(),
                batch.reactorId(),
                batch.method(),
                updatedStatus,
                batch.targetFineness(),
                batch.inputFineAuGrams(),
                batch.outputBullionFineAuGrams(),
                batch.secondaryRecoveryAuGrams(),
                batch.unaccountedVarianceGrams(),
                batch.variancePercentage(),
                batch.withinTolerance(),
                batch.supervisorApprovalRef(),
                batch.startedAt(),
                batch.completedAt()
        );
        return toApiModel(updated);
    }

    @Transactional
    public MassReconciliationSummary completeBatch(UUID batchId, CompleteBatchRequest request, String operatorId) {
        ProcessBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new HttpStatusException(HttpStatus.NOT_FOUND, "Batch not found: " + batchId));

        if (ProcessBatchStatus.COMPLETED.getValue().equals(batch.status())) {
            throw new HttpStatusException(HttpStatus.CONFLICT, "Batch is already COMPLETED");
        }

        Instant now = Instant.now();
        BigDecimal totalBullionFineAu = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
        List<BullionBarEntity> barsToSave = new ArrayList<>();

        for (var barReq : request.getCastBars()) {
            BigDecimal grossGrams = barReq.getGrossWeightGrams().setScale(4, RoundingMode.HALF_EVEN);
            BigDecimal fineness = barReq.getFinalAuFineness().setScale(3, RoundingMode.HALF_EVEN);
            BigDecimal fineAu = grossGrams.multiply(fineness).divide(THOUSAND, 4, RoundingMode.HALF_EVEN);

            totalBullionFineAu = totalBullionFineAu.add(fineAu);
            barsToSave.add(new BullionBarEntity(
                    UUID.randomUUID(),
                    batchId,
                    barReq.getSerialNumber(),
                    grossGrams,
                    fineness,
                    fineAu,
                    now
            ));
        }
        barRepository.saveAll(barsToSave);

        BigDecimal slagRecoveryAu = request.getSlagRecoveryEstimateGrams().setScale(4, RoundingMode.HALF_EVEN);
        BigDecimal inputFineAu = batch.inputFineAuGrams();

        // Variance = (Output Bullion + Secondary Slag Recovery) - Input Fine Au
        // Negative value indicates unrecovered gold loss
        BigDecimal unaccountedVariance = totalBullionFineAu
                .add(slagRecoveryAu)
                .subtract(inputFineAu)
                .setScale(4, RoundingMode.HALF_EVEN);

        BigDecimal variancePercentage = unaccountedVariance
                .divide(inputFineAu, 6, RoundingMode.HALF_EVEN)
                .multiply(HUNDRED)
                .setScale(4, RoundingMode.HALF_EVEN);

        boolean withinTolerance = variancePercentage.abs().compareTo(TOLERANCE_THRESHOLD_PERCENT) <= 0;

        if (!withinTolerance && (request.getSupervisorApprovalToken() == null || request.getSupervisorApprovalToken().isBlank())) {
            throw new HttpStatusException(
                    HttpStatus.FORBIDDEN,
                    "Variance " + variancePercentage + "% exceeds 0.05% tolerance; valid supervisor approval token required"
            );
        }

        batchRepository.completeBatch(
                batchId,
                totalBullionFineAu,
                slagRecoveryAu,
                unaccountedVariance,
                variancePercentage,
                withinTolerance,
                request.getSupervisorApprovalToken()
        );

        // Close linked intake lots
        List<UUID> linkedLots = batchRepository.findInputLotIds(batchId);
        if (!linkedLots.isEmpty()) {
            lotRepository.updateStatusByLotIds(linkedLots, LotStatus.CLOSED.getValue());
        }
// Post balanced double-entry reconciliation out of WORK_IN_PROGRESS
        UUID txGroup = UUID.randomUUID();
        List entries = new ArrayList<>();
// 1. Debit full input from WORK_IN_PROGRESS
        entries.add(new MassBalanceLedgerEntity(
                UUID.randomUUID(),
                txGroup,
                "WORK_IN_PROGRESS",
                "BATCH",
                batchId,
                inputFineAu.negate(),
                operatorId,
                now
        ));
// 2. Credit FINISHED_BULLION
        if (totalBullionFineAu.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(new MassBalanceLedgerEntity(
                    UUID.randomUUID(),
                    txGroup,
                    "FINISHED_BULLION",
                    "BATCH",
                    batchId,
                    totalBullionFineAu,
                    operatorId,
                    now
            ));
        }
// 3. Credit SECONDARY_RECOVERY (slag/spent acid)
        if (slagRecoveryAu.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(new MassBalanceLedgerEntity(
                    UUID.randomUUID(),
                    txGroup,
                    "SECONDARY_RECOVERY",
                    "BATCH",
                    batchId,
                    slagRecoveryAu,
                    operatorId,
                    now
            ));
        }
// 4. Offset exact variance in VARIANCE_LOSS_GAIN so SUM(delta_fine_au_grams) == 0.0000
        if (unaccountedVariance.compareTo(BigDecimal.ZERO) != 0) {
            entries.add(new MassBalanceLedgerEntity(
                    UUID.randomUUID(),
                    txGroup,
                    "VARIANCE_LOSS_GAIN",
                    "BATCH",
                    batchId,
                    unaccountedVariance.negate(),
                    operatorId,
                    now
            ));
        }
        ledgerRepository.saveAll(entries);
        MassReconciliationSummary summary = new MassReconciliationSummary(
                batchId,
                inputFineAu,
                totalBullionFineAu,
                slagRecoveryAu,
                unaccountedVariance,
                variancePercentage,
                withinTolerance
        );
        return summary;
    }

    private ProcessBatch toApiModel(ProcessBatchEntity e) {
        ProcessBatch dto = new ProcessBatch();
        dto.setBatchId(e.batchId());
        dto.setReactorId(e.reactorId());
        dto.setMethod(RefiningMethod.fromValue(e.method()));
        dto.setStatus(ProcessBatchStatus.fromValue(e.status()));
        dto.setInputFineAuGrams(e.inputFineAuGrams());
        dto.setStartedAt(ZonedDateTime.ofInstant(e.startedAt(), ZoneOffset.UTC));
        return dto;
    }

}