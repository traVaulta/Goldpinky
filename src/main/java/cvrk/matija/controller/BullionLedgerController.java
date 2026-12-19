package cvrk.matija.controller;

import cvrk.matija.api.BullionLedgerApi;
import cvrk.matija.model.PlantMassBalanceReport;
import cvrk.matija.service.TelemetryAndLedgerService;
import io.micronaut.http.annotation.Controller;

import java.time.ZonedDateTime;

@Controller
public class BullionLedgerController implements BullionLedgerApi {

    private final TelemetryAndLedgerService telemetryAndLedgerService;

    public BullionLedgerController(TelemetryAndLedgerService telemetryAndLedgerService) {
        this.telemetryAndLedgerService = telemetryAndLedgerService;
    }

    @Override
    public PlantMassBalanceReport getMassBalance(ZonedDateTime from, ZonedDateTime to) {
        return telemetryAndLedgerService.getPlantMassBalance(from, to);
    }
}
