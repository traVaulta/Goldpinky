# Goldpinky

🌍 **Jezici / Languages:** [English](README.md) | **Hrvatski**

> *Primjer ogledne aplikacije koja pomaže Goldpinkyju upravljati njegovom rafinerijom zlata u Švicarskoj koristeći Micronaut, Java framework.*

## Ideja aplikacije

Aplikacija Goldpinky predstavlja MES (Manufacturing Execution System) i sustav dvojnog knjigovodstva mase zlata (Mass-Balance API) za pogon za rafiniranje plemenitih metala.
Glavna ideja aplikacije je strogo praćenje svakog grama zlata od ulaza sirovine do gotove zlatne poluge, uz istovremeni nadzor kemijskih i fizičkih procesa u realnom vremenu kako bi se spriječili gubici, krađe ili nesreće u proizvodnji.

## 1. Glavni poslovni problem koji aplikacija rješava

U rafineriji zlata sirovina ulazi u nepoznatoj čistoći (lomljeno zlato, elektronički otpad, sirove poluge), prolazi kroz agresivne kemijske/elektrolitičke procese i izlazi kao čisto zlato (npr. 999.9). Budući da je materijal iznimno vrijedan, sustav mora u svakom trenutku znati:
• Koliko je čistog zlata ušlo u pogon.
• Gdje se ono trenutno nalazi (u trezoru, u kiselini, u talogu/šljaci ili u gotovoj poluzi).
• Postoji li neobjašnjiv manjak (unaccounted variance) koji prelazi dopuštenu toleranciju (npr. iznad 0.05%).

## 2. Kako teče proces kroz 5 modula aplikacije

| #  | Faza procesa                  | Modul u API-ju                                                       | Što se događa u sustavu                                                                                                                                                                                              |
|:---|:------------------------------|:---------------------------------------------------------------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1. | Prijem sirovine               | Intake Lots (/lots)                                                  | Registrira se ulazna pošiljka (dobavljač, vrsta otpada/sirovine) te bruto i neto težina s vage (SCALE-INTAKE-02).                                                                                                    |
| 2. | Laboratorijska analiza        | Assays (LIMS) (/lots/{lotId}/assays)                                 | Laborant unosi rezultate analize (XRF, Fire Assay, ICP-OES). Sustav na temelju čistoće (promila) i neto težine automatski izračunava teorijsku masu čistog zlata.                                                    |
| 3. | Rafiniranje (Kemijski proces) | Refining Batches (/batches)                                          | Sirovine se spajaju u proizvodnu šaržu (batch) i ubacuju u reaktor. Odabire se metoda (Miller kloriranje, Wohlwill elektroliza ili Zlatotopka / Aqua Regia). Bilježi se svako dodavanje kemikalija i promjena faze.  |
| 4. | Nadzor strojeva i sigurnosti  | Telemetry (/reactors/{reactorId}/telemetry)                          | Senzori u realnom vremenu šalju temperaturu peći, pH vrijednost pročišćivača plinova (scrubber), struju ispravljača i razinu otrovnih plinova (\(NO_{x}\)). Ako vrijednosti pređu granicu, pali se alarm.            |
| 5. | Lijevanje poluga i obračun    | Bullion & Ledger (/batches/{batchId}/complete, /ledger/mass-balance) | Rafinirano zlato se lijeva u poluge sa serijskim brojem. Sustav uspoređuje ulazno zlato s dobivenim polugama i procjenom zlata zaostalog u otpadu/šljaci. Za zatvaranje šarže nužan je digitalni potpis supervizora. |


## 3. Ključne tehničke i poslovne značajke koncepta

• Preciznost bez grešaka zaokruživanja: Sve težine i čistoće prenose se kao tekstualni decimalni brojevi (format: decimal), odnosno korištenje Java BigDecimal tipa podataka u pozadini kako se zbog standardnih float/double pogrešaka ne bi izgubili djelići grama zlata.

• Dvojno knjigovodstvo mase (Mass-Balance): Svaki gram zlata koji napusti ulazni trezor mora se pojaviti ili u reaktoru (Work In Progress), ili u gotovoj poluzi, ili u sekundarnom oporavku (šljaka/filteri).

• Sigurnost i revizija (Audit Trail): Svaki korak zahtijeva identifikaciju operatera (operatorId, assayerId), a konačno zatvaranje šarže i prihvaćanje eventualnog manjka zlata zahtijeva posebni token voditelja smjene (supervisorApprovalToken).

---

**Tags:** `#gold-refining` `#mes` `#mass-balance` `#openapi` `#java` `#micronaut`

---

## License

- [GNU AGPL Version 3](./LICENSE)

## Author

- [Matija Čvrk](https://www.linkedin.com/in/matijacvrk)
