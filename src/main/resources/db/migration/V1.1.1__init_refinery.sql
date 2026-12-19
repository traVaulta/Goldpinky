-- ============================================================================
-- V1__init_refinery.sql
-- Gold Refinery MES, LIMS & Double-Entry Mass-Balance Schema (PostgreSQL)
-- ============================================================================

-- 1. INTAKE LOTS
CREATE TABLE refining_lots (
                               lot_id                      UUID PRIMARY KEY,
                               supplier_id                 VARCHAR(64)    NOT NULL,
                               material_type               VARCHAR(32)    NOT NULL
                                   CHECK (material_type IN ('DORE_BAR', 'JEWELRY_SCRAP', 'E_WASTE', 'SWEEPS_RESIDUE')),
                               gross_weight_grams          NUMERIC(14, 4) NOT NULL CHECK (gross_weight_grams > 0),
                               net_weight_grams            NUMERIC(14, 4) NOT NULL CHECK (net_weight_grams > 0 AND net_weight_grams <= gross_weight_grams),
                               scale_device_id             VARCHAR(64),
                               status                      VARCHAR(32)    NOT NULL DEFAULT 'RECEIVED'
                                   CHECK (status IN ('RECEIVED', 'MELTED_SAMPLED', 'ASSAYED', 'IN_REFINING', 'CLOSED')),
                               theoretical_fine_au_grams   NUMERIC(14, 4) CHECK (theoretical_fine_au_grams >= 0),
                               created_at                  TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
                               updated_at                  TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refining_lots_status ON refining_lots (status);
CREATE INDEX idx_refining_lots_created_at ON refining_lots (created_at);

-- 2. LABORATORY ASSAYS (LIMS)
CREATE TABLE assay_results (
                               assay_id                    UUID PRIMARY KEY,
                               lot_id                      UUID           NOT NULL REFERENCES refining_lots (lot_id) ON DELETE RESTRICT,
                               method                      VARCHAR(32)    NOT NULL
                                   CHECK (method IN ('FIRE_ASSAY', 'XRF', 'ICP_OES')),
                               au_fineness                 NUMERIC(7, 3)  NOT NULL CHECK (au_fineness >= 0 AND au_fineness <= 1000.000),
                               ag_fineness                 NUMERIC(7, 3)  NOT NULL CHECK (ag_fineness >= 0 AND ag_fineness <= 1000.000),
                               assayer_id                  VARCHAR(64)    NOT NULL,
                               calculated_fine_au_grams    NUMERIC(14, 4) NOT NULL CHECK (calculated_fine_au_grams >= 0),
                               recorded_at                 TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
                               CONSTRAINT chk_fineness_sum CHECK (au_fineness + ag_fineness <= 1000.000)
);

CREATE INDEX idx_assay_results_lot_id ON assay_results (lot_id);

-- 3. REFINING PROCESS BATCHES
CREATE TABLE process_batches (
                                 batch_id                        UUID PRIMARY KEY,
                                 reactor_id                      VARCHAR(64)    NOT NULL,
                                 method                          VARCHAR(32)    NOT NULL
                                     CHECK (method IN ('MILLER_CHLORINATION', 'WOHLWILL_ELECTROLYTIC', 'AQUA_REGIA')),
                                 status                          VARCHAR(32)    NOT NULL DEFAULT 'RUNNING'
                                     CHECK (status IN ('RUNNING', 'DISSOLVING', 'PRECIPITATING', 'CASTING', 'COMPLETED', 'HALTED_ALARM')),
                                 target_fineness                 NUMERIC(7, 3)  NOT NULL CHECK (target_fineness > 0 AND target_fineness <= 1000.000),
                                 input_fine_au_grams             NUMERIC(14, 4) NOT NULL CHECK (input_fine_au_grams > 0),
                                 output_bullion_fine_au_grams    NUMERIC(14, 4),
                                 secondary_recovery_au_grams     NUMERIC(14, 4),
                                 unaccounted_variance_grams      NUMERIC(14, 4),
                                 variance_percentage             NUMERIC(8, 4),
                                 within_tolerance                BOOLEAN,
                                 supervisor_approval_ref         VARCHAR(128),
                                 started_at                      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
                                 completed_at                    TIMESTAMPTZ
);

CREATE INDEX idx_process_batches_status ON process_batches (status);
CREATE INDEX idx_process_batches_reactor_id ON process_batches (reactor_id);

-- Junction table linking Lots to a Refining Batch (prevents double-charging a lot)
CREATE TABLE batch_input_lots (
                                  batch_id    UUID NOT NULL REFERENCES process_batches (batch_id) ON DELETE RESTRICT,
                                  lot_id      UUID NOT NULL UNIQUE REFERENCES refining_lots (lot_id) ON DELETE RESTRICT,
                                  PRIMARY KEY (batch_id, lot_id)
);

-- 4. BATCH AUDIT EVENTS (Chemical additions, stage changes, holds)
CREATE TABLE batch_events (
                              event_id        UUID PRIMARY KEY,
                              batch_id        UUID           NOT NULL REFERENCES process_batches (batch_id) ON DELETE RESTRICT,
                              event_type      VARCHAR(32)    NOT NULL
                                  CHECK (event_type IN ('REAGENT_ADDED', 'STAGE_CHANGED', 'SAMPLE_TAKEN', 'EMERGENCY_HOLD')),
                              reagent_name    VARCHAR(64),
                              quantity        NUMERIC(12, 4),
                              unit            VARCHAR(16),
                              notes           TEXT,
                              operator_id     VARCHAR(64)    NOT NULL,
                              occurred_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_batch_events_batch_id ON batch_events (batch_id);

-- 5. SERIALIZED FINISHED BULLION BARS
CREATE TABLE bullion_bars (
                              bar_id              UUID PRIMARY KEY,
                              batch_id            UUID           NOT NULL REFERENCES process_batches (batch_id) ON DELETE RESTRICT,
                              serial_number       VARCHAR(64)    NOT NULL UNIQUE,
                              gross_weight_grams  NUMERIC(14, 4) NOT NULL CHECK (gross_weight_grams > 0),
                              final_au_fineness   NUMERIC(7, 3)  NOT NULL CHECK (final_au_fineness > 0 AND final_au_fineness <= 1000.000),
                              fine_au_grams       NUMERIC(14, 4) NOT NULL CHECK (fine_au_grams > 0),
                              cast_at             TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_bullion_bars_batch_id ON bullion_bars (batch_id);

-- 6. DOUBLE-ENTRY GOLD MASS-BALANCE LEDGER (IMMUTABLE)
-- Tracks every gram of fine gold (Au) across refinery stations:
--   EXTERNAL_SUPPLIER -> INTAKE_VAULT -> WORK_IN_PROGRESS -> FINISHED_BULLION / SECONDARY_RECOVERY / VARIANCE_LOSS_GAIN
CREATE TABLE mass_balance_ledger (
                                     entry_id            UUID PRIMARY KEY,
                                     transaction_group   UUID           NOT NULL, -- Groups balanced debit/credit rows in one atomic event
                                     account_bucket      VARCHAR(32)    NOT NULL
                                         CHECK (account_bucket IN (
                                                                   'EXTERNAL_SUPPLIER',
                                                                   'INTAKE_VAULT',
                                                                   'WORK_IN_PROGRESS',
                                                                   'FINISHED_BULLION',
                                                                   'SECONDARY_RECOVERY',
                                                                   'VARIANCE_LOSS_GAIN'
                                             )),
                                     reference_type      VARCHAR(32)    NOT NULL CHECK (reference_type IN ('LOT', 'BATCH', 'BULLION_BAR')),
                                     reference_id        UUID           NOT NULL,
                                     delta_fine_au_grams NUMERIC(14, 4) NOT NULL CHECK (delta_fine_au_grams <> 0),
                                     recorded_by         VARCHAR(64)    NOT NULL,
                                     recorded_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ledger_tx_group ON mass_balance_ledger (transaction_group);
CREATE INDEX idx_ledger_account_bucket ON mass_balance_ledger (account_bucket);
CREATE INDEX idx_ledger_recorded_at ON mass_balance_ledger (recorded_at);

-- Prevent UPDATE or DELETE on the immutable gold ledger
CREATE OR REPLACE FUNCTION prevent_ledger_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'mass_balance_ledger is append-only; UPDATE and DELETE operations are prohibited';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_immutable_ledger
    BEFORE UPDATE OR DELETE ON mass_balance_ledger
FOR EACH ROW EXECUTE FUNCTION prevent_ledger_mutation();

-- Enforce zero-sum double-entry invariant at transaction commit
CREATE OR REPLACE FUNCTION verify_zero_sum_ledger()
RETURNS TRIGGER AS $$
DECLARE
net_sum NUMERIC(14, 4);
BEGIN
SELECT COALESCE(SUM(delta_fine_au_grams), 0)
INTO net_sum
FROM mass_balance_ledger
WHERE transaction_group = NEW.transaction_group;

IF net_sum <> 0 THEN
        RAISE EXCEPTION 'Unbalanced gold ledger transaction %: net sum is % g (must be 0.0000 g)',
            NEW.transaction_group, net_sum;
END IF;
RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE CONSTRAINT TRIGGER trg_verify_zero_sum_ledger
AFTER INSERT ON mass_balance_ledger
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION verify_zero_sum_ledger();

-- 7. REACTOR & SCRUBBER TELEMETRY (Time-Series)
CREATE TABLE telemetry_readings (
                                    reading_id      BIGSERIAL,
                                    reactor_id      VARCHAR(64)    NOT NULL,
                                    metric_type     VARCHAR(32)    NOT NULL
                                        CHECK (metric_type IN ('FURNACE_TEMP_C', 'SCRUBBER_PH', 'NOX_PPM', 'RECTIFIER_AMPS', 'RECTIFIER_VOLTS')),
                                    value           NUMERIC(12, 4) NOT NULL,
                                    unit            VARCHAR(16)    NOT NULL,
                                    recorded_at     TIMESTAMPTZ    NOT NULL,
                                    PRIMARY KEY (reactor_id, recorded_at, reading_id)
);

CREATE INDEX idx_telemetry_metric_time ON telemetry_readings (reactor_id, metric_type, recorded_at DESC);
