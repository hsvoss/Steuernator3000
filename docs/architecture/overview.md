# Architekturüberblick

```mermaid
flowchart LR
  subgraph Frontend [frontend · React + Rsbuild]
    UI[Rechner-UI] --> Client[API-Client<br/>generiert aus openapi.yaml]
  end
  Client -- JSON / HTTP --> API
  subgraph Backend [backend · Spring Boot]
    API[Controller<br/>implementiert generierte Interfaces] --> Mapper[DTO ↔ Domain]
  end
  Mapper --> Core
  subgraph Core [payroll-core]
    Calc[NetSalaryCalculator] --> SV[SocialInsuranceCalculator]
    Calc --> KiSt[ChurchTax]
    Calc --> Params[(ParameterRepository<br/>Hardcoded → später Supabase)]
    SV --> Params
  end
  Calc --> Tax
  subgraph Tax [tax-engine]
    Facade[LohnsteuerEngine] --> Registry[PapRegistry<br/>YearMonth → PAP]
    Registry --> Gen[Generierte Klassen<br/>Lohnsteuer2020 … 2026]
  end
  XML[(BMF-PAP-XML)] -. pap-codegen beim Build .-> Gen
  Spec[(api/openapi.yaml)] -. openapi-generator .-> API
  Spec -. openapi-typescript .-> Client
```

## Berechnungsablauf (ein Lohnzahlungszeitraum)

1. **Eingabe normalisieren:** Monat oder Jahr, Brutto in Cent, geldwerter Vorteil addieren → steuer- und SV-pflichtiges Brutto.
2. **Rechengrößen laden:** `ParameterRepository.forMonth(YearMonth)`.
3. **Sozialversicherung (Arbeitnehmer + Arbeitgeber):** Beschäftigungsart (Minijob / Übergangsbereich / regulär) bestimmen,
   beitragspflichtige Einnahme nach BBG bzw. § 20 Abs. 2a SGB IV, Beiträge je Zweig auf Cent runden.
4. **Lohnsteuer:** PAP-Eingaben belegen (`LZZ`, `RE4`, `STKL`, `ZKF`, `KRV`, `KVZ`, `PKV`, `PVS`, `PVZ`, `PVA`, `ALV`, …),
   generierte PAP-Klasse ausführen → `LSTLZZ`, `SOLZLZZ`, `BK`.
5. **Kirchensteuer:** `BK × Satz` (8 % BY/BW, sonst 9 %), Rundung nach Landesrecht (abrunden auf Cent).
6. **Netto / Auszahlung:** Brutto − Steuern − AN-Sozialabgaben; Auszahlung = Netto − Sachbezug.

## Entscheidungen

Siehe `docs/architecture/adr/`.
