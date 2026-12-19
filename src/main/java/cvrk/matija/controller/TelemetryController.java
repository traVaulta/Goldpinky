package cvrk.matija.controller;

import cvrk.matija.api.TelemetryApi;
import cvrk.matija.model.TelemetryReading;
import cvrk.matija.service.TelemetryAndLedgerService;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;

import java.util.List;

@Controller
public class TelemetryController implements TelemetryApi {

    private final TelemetryAndLedgerService telemetryAndLedgerService;

    public TelemetryController(TelemetryAndLedgerService telemetryAndLedgerService) {
        this.telemetryAndLedgerService = telemetryAndLedgerService;
    }

    @Override
    public HttpResponse<Void> ingestTelemetry(String reactorId, List<TelemetryReading> telemetryReading) {
        telemetryAndLedgerService.ingestTelemetry(reactorId, telemetryReading);
        return HttpResponse.accepted();
    }
}
