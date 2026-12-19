package cvrk.matija.controller;

import cvrk.matija.api.IntakeLotsApi;
import cvrk.matija.model.CreateLotRequest;
import cvrk.matija.model.LotStatus;
import cvrk.matija.model.RefiningLot;
import cvrk.matija.service.IntakeAndAssayService;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;

import java.util.List;

@Controller
public class IntakeLotsController implements IntakeLotsApi {

    private final IntakeAndAssayService intakeAndAssayService;

    public IntakeLotsController(IntakeAndAssayService intakeAndAssayService) {
        this.intakeAndAssayService = intakeAndAssayService;
    }

    @Override
    public HttpResponse<RefiningLot> createIntakeLot(CreateLotRequest createLotRequest) {
        RefiningLot created = intakeAndAssayService.registerLot(createLotRequest);
        return HttpResponse.created(created);
    }

    @Override
    public List<RefiningLot> listLots(@Nullable LotStatus status) {
        return intakeAndAssayService.listLots(status);
    }
}
