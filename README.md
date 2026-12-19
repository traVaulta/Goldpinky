# Goldpinky

🌍 **Languages:** **English** | [Hrvatski](README.hr_HR.md)

> *Sample playground application that helps Goldpinky manage his gold refinery in Switzerland using Micronaut, Java Framework.*

## Application Concept

The Goldpinky application is a Manufacturing Execution System (MES) and a double-entry gold mass accounting system (Mass-Balance API) designed for a precious metals refining facility.
The core concept of the application is the strict tracking of every single gram of gold from raw material intake to the finished bullion bar, combined with real-time monitoring of chemical and physical processes to prevent losses, theft, or production accidents.

## 1. Core Business Problem Solved

In a gold refinery, raw materials arrive at unknown purities (scrap jewelry, electronic waste, doré bars), undergo aggressive chemical or electrolytic processes, and exit as pure gold (e.g., 999.9 fineness). Because the material is exceptionally valuable, the system must know at all times:
* How much fine gold has entered the facility.
* Where it is currently located (in the intake vault, in acid solution, in residue/slag, or in a finished bullion bar).
* Whether there is an unaccounted variance that exceeds the permitted tolerance threshold (e.g., above 0.05%).

## 2. Process Workflow Across 5 API Modules

| #  | Process Stage                   | API Module                                                           | What Happens in the System                                                                                                                                                                                             |
|:---|:--------------------------------|:---------------------------------------------------------------------|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1. | Raw Material Intake             | Intake Lots (`/lots`)                                                | Registers the incoming shipment (supplier, scrap/material type) along with gross and net weights from the intake scale (`SCALE-INTAKE-02`).                                                                  |
| 2. | Laboratory Analysis             | Assays (LIMS) (`/lots/{lotId}/assays`)                               | A lab technician enters assay results (XRF, Fire Assay, ICP-OES). Based on the purity (fineness in parts per thousand) and net weight, the system automatically calculates the theoretical mass of fine gold. |
| 3. | Refining (Chemical Process)     | Refining Batches (`/batches`)                                        | Raw lots are combined into a production batch and charged into a reactor. The refining method is selected (Miller chlorination, Wohlwill electrolysis, or Aqua Regia). Every reagent addition and stage change is logged. |
| 4. | Machinery & Safety Monitoring   | Telemetry (`/reactors/{reactorId}/telemetry`)                        | Real-time sensors transmit furnace temperatures, gas scrubber pH levels, rectifier amperage, and toxic gas levels ($NO_x$). If values breach safety thresholds, an alarm is triggered.                           |
| 5. | Bullion Casting & Reconciliation| Bullion & Ledger (`/batches/{batchId}/complete`, `/ledger/mass-balance`) | Refined gold is cast into serialized bullion bars. The system compares input gold against the resulting bars and estimated gold trapped in slag/waste. Closing a batch requires a supervisor's digital approval token. |

## 3. Key Technical and Business Features

* **Precision Without Rounding Errors:** All weights and fineness values are transmitted as decimal strings (`format: decimal`), utilizing Java's `BigDecimal` data type on the backend to prevent losing fractions of a gram due to standard `float`/`double` floating-point inaccuracies.

* **Double-Entry Mass Accounting (Mass-Balance):** Every gram of gold that leaves the intake vault must be accounted for—either inside an active reactor (Work In Progress), in a finished bullion bar, or routed to secondary recovery (slag/filters).

* **Security and Audit Trail:** Every step requires operator identification (`operatorId`, `assayerId`), while final batch closure and acceptance of any gold variance require a dedicated shift supervisor authorization token (`supervisorApprovalToken`).

---

**Tags:** `#gold-refining` `#mes` `#mass-balance` `#openapi` `#java` `#micronaut`

---

## License

- [GNU AGPL Version 3](./LICENSE)

## Author

- [Matija Čvrk](https://www.linkedin.com/in/matijacvrk)
