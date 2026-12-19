package cvrk.matija.controller;

import cvrk.matija.api.RefiningBatchesApi;
import cvrk.matija.model.BatchEventRequest;
import cvrk.matija.model.CompleteBatchRequest;
import cvrk.matija.model.CreateBatchRequest;
import cvrk.matija.model.MassReconciliationSummary;
import cvrk.matija.model.ProcessBatch;
import cvrk.matija.service.BatchRefiningService;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;
import io.micronaut.security.utils.SecurityService;

import java.util.UUID;

@Controller
public class RefiningBatchesController implements RefiningBatchesApi {

    private final BatchRefiningService batchRefiningService;
    private final SecurityService securityService;

    public RefiningBatchesController(
            BatchRefiningService batchRefiningService,
            SecurityService securityService
    ) {
        this.batchRefiningService = batchRefiningService;
        this.securityService = securityService;
    }

    @Override
    public HttpResponse<ProcessBatch> createBatch(CreateBatchRequest createBatchRequest) {
        String operatorId = securityService.username().orElse("SYSTEM");
        ProcessBatch created = batchRefiningService.startBatch(createBatchRequest, operatorId);
        return HttpResponse.created(created);
    }

    @Override
    public ProcessBatch addBatchEvent(UUID batchId, BatchEventRequest batchEventRequest) {
        return batchRefiningService.recordBatchEvent(batchId, batchEventRequest);
    }

    @Override
    public MassReconciliationSummary completeBatch(UUID batchId, CompleteBatchRequest completeBatchRequest) {
        String operatorId = securityService.username().orElse("SYSTEM");
        return batchRefiningService.completeBatch(batchId, completeBatchRequest, operatorId);
    }
}
