# ADR 0003 – Rechengrößen hinter einem Repository-Interface

* Status: angenommen
* Datum: 2026-12-04

## Kontext
Beitragssätze, Beitragsbemessungsgrenzen und Grenzen für Minijob/Übergangsbereich ändern sich jährlich,
teils unterjährig. Sie sollen zunächst im Code stehen und später aus Supabase kommen.

## Entscheidung
`payroll-core` definiert `ParameterRepository` mit `SocialInsuranceParameters forMonth(YearMonth)`.
Erste Implementierung: `HardcodedParameterRepository` mit unveränderlichen Werten je Gültigkeitszeitraum
und Quellenangabe. Die Fachlogik kennt nur das Interface.

## Konsequenzen
* Migration zu Supabase = neue Implementierung (z. B. im Backend per JDBC/REST) + Tabellen, die dem Wertobjekt entsprechen.
  Ein Vertragstest prüft, dass beide Implementierungen für alle Monate 2020–2027 dieselben Werte liefern.
* Steuerparameter (Grundfreibetrag usw.) stecken im PAP und werden nicht doppelt gepflegt;
  `YearParameters` in der API liest sie nur zur Anzeige.
