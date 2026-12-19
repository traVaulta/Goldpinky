package cvrk.matija.service;

import cvrk.matija.entity.AssayResultEntity;
import cvrk.matija.entity.MassBalanceLedgerEntity;
import cvrk.matija.entity.RefiningLotEntity;
import cvrk.matija.model.*;
import cvrk.matija.repository.AssayResultRepository;
import cvrk.matija.repository.MassBalanceLedgerRepository;
import cvrk.matija.repository.RefiningLotRepository;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Singleton
public class IntakeAndAssayService {

    private static final BigDecimal THOUSAND = new BigDecimal("1000.000");

    private final RefiningLotRepository lotRepository;
    private final AssayResultRepository assayRepository;
    private final MassBalanceLedgerRepository ledgerRepository;

    public IntakeAndAssayService(
            RefiningLotRepository lotRepository,
            AssayResultRepository assayRepository,
            MassBalanceLedgerRepository ledgerRepository
    ) {
        this.lotRepository = lotRepository;
        this.assayRepository = assayRepository;
        this.ledgerRepository = ledgerRepository;
    }

    @Transactional
    public RefiningLot registerLot(CreateLotRequest request) {
        BigDecimal grossWeight = request.getGrossWeightGrams().setScale(4, RoundingMode.HALF_EVEN);
        BigDecimal netWeight = request.getNetWeightGrams().setScale(4, RoundingMode.HALF_EVEN);

        if (netWeight.compareTo(grossWeight) > 0) {
            throw new HttpStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Net weight cannot exceed gross weight"
            );
        }

        UUID lotId = UUID.randomUUID();
        Instant now = Instant.now();

        RefiningLotEntity entity = new RefiningLotEntity(
                lotId,
                request.getSupplierId(),
                request.getMaterialType().getValue(),
                grossWeight,
                netWeight,
                request.getScaleDeviceId(),
                LotStatus.RECEIVED.getValue(),
                null,
                now,
                now
        );

        RefiningLotEntity saved = lotRepository.save(entity);
        return toApiModel(saved);
    }

    public List<RefiningLot> listLots(@Nullable LotStatus status) {
        List<RefiningLotEntity> entities = (status != null)
                ? lotRepository.findByStatusOrderByCreatedAtDesc(status.getValue())
                : lotRepository.findAllOrderByCreatedAtDesc();

        return entities.stream()
                .map(this::toApiModel)
                .toList();
    }

    @Transactional
    public AssayResult recordAssay(UUID lotId, CreateAssayRequest request) {
        RefiningLotEntity lot = lotRepository.findById(lotId)
                .orElseThrow(() -> new HttpStatusException(HttpStatus.NOT_FOUND, "Lot not found: " + lotId));

        if (!LotStatus.RECEIVED.getValue().equals(lot.status())
                && !LotStatus.MELTED_SAMPLED.getValue().equals(lot.status())) {
            throw new HttpStatusException(
                    HttpStatus.CONFLICT,
                    "Lot " + lotId + " cannot be assayed in status: " + lot.status()
            );
        }

        BigDecimal auFineness = request.getAuFineness().setScale(3, RoundingMode.HALF_EVEN);
        BigDecimal agFineness = request.getAgFineness().setScale(3, RoundingMode.HALF_EVEN);

        if (auFineness.add(agFineness).compareTo(THOUSAND) > 0) {
            throw new HttpStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sum of Au and Ag fineness cannot exceed 1000.000 parts per thousand"
            );
        }

        // Pure Au (g) = Net Weight (g) * (Au Fineness / 1000)
        BigDecimal calculatedFineAu = lot.netWeightGrams()
                .multiply(auFineness)
                .divide(THOUSAND, 4, RoundingMode.HALF_EVEN);

        UUID assayId = UUID.randomUUID();
        Instant now = Instant.now();

        AssayResultEntity assayEntity = new AssayResultEntity(
                assayId,
                lotId,
                request.getMethod().getValue(),
                auFineness,
                agFineness,
                request.getAssayerId(),
                calculatedFineAu,
                now
        );
        assayRepository.save(assayEntity);

        // Update lot valuation & status
        lotRepository.updateAssayValuation(lotId, LotStatus.ASSAYED.getValue(), calculatedFineAu);

        // Post balanced double-entry gold movement: EXTERNAL_SUPPLIER -> INTAKE_VAULT
        if (calculatedFineAu.compareTo(BigDecimal.ZERO) > 0) {
            UUID txGroup = UUID.randomUUID();
            ledgerRepository.saveAll(List.of(
                    new MassBalanceLedgerEntity(
                            UUID.randomUUID(),
                            txGroup,
                            "EXTERNAL_SUPPLIER",
                            "LOT",
                            lotId,
                            calculatedFineAu.negate(),
                            request.getAssayerId(),
                            now
                    ),
                    new MassBalanceLedgerEntity(
                            UUID.randomUUID(),
                            txGroup,
                            "INTAKE_VAULT",
                            "LOT",
                            lotId,
                            calculatedFineAu,
                            request.getAssayerId(),
                            now
                    )
            ));
        }

        return toApiModel(assayEntity);
    }

    private RefiningLot toApiModel(RefiningLotEntity e) {
        RefiningLot dto = new RefiningLot(
                e.supplierId(),
                CreateLotRequestMaterialType.fromValue(e.materialType()),
                e.grossWeightGrams(),
                e.netWeightGrams()
        );
        dto.setLotId(e.lotId());
        dto.setScaleDeviceId(e.scaleDeviceId());
        dto.setStatus(LotStatus.fromValue(e.status()));
        dto.setTheoreticalFineAuGrams(e.theoreticalFineAuGrams());
        dto.setCreatedAt(ZonedDateTime.ofInstant(e.createdAt(), ZoneOffset.UTC));
        return dto;
    }

    private AssayResult toApiModel(AssayResultEntity e) {
        AssayResult dto = new AssayResult(
                CreateAssayRequestMethod.fromValue(e.method()),
                e.auFineness(),
                e.agFineness(),
                e.assayerId()
        );
        dto.setAssayId(e.assayId());
        dto.setLotId(e.lotId());
        dto.setCalculatedFineAuGrams(e.calculatedFineAuGrams());
        dto.setRecordedAt(ZonedDateTime.ofInstant(e.recordedAt(), ZoneOffset.UTC));
        return dto;
    }
}
