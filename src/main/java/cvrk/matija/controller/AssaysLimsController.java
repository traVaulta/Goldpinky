package cvrk.matija.controller;

import cvrk.matija.api.AssaysLimsApi;
import cvrk.matija.model.AssayResult;
import cvrk.matija.model.CreateAssayRequest;
import cvrk.matija.service.IntakeAndAssayService;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;

import java.util.UUID;

@Controller
public class AssaysLimsController implements AssaysLimsApi {

    private final IntakeAndAssayService intakeAndAssayService;

    public AssaysLimsController(IntakeAndAssayService intakeAndAssayService) {
        this.intakeAndAssayService = intakeAndAssayService;
    }

    @Override
    public HttpResponse<AssayResult> recordAssay(UUID lotId, CreateAssayRequest createAssayRequest) {
        AssayResult result = intakeAndAssayService.recordAssay(lotId, createAssayRequest);
        return HttpResponse.created(result);
    }
}
