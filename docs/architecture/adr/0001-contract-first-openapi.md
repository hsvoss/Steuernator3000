# ADR 0001 – Contract First mit OpenAPI

* Status: angenommen
* Datum: 2026-12-04

## Kontext
Backend (Spring Boot) und Frontend (React) sollen dieselbe Schnittstelle typsicher nutzen.

## Entscheidung
`api/openapi.yaml` ist die einzige Quelle. Daraus werden generiert:
* Backend: `openapi-generator` (Generator `spring`, `interfaceOnly=true`, `useSpringBoot3=true`, `useTags=true`) in `backend/build/generated`.
* Frontend: `openapi-typescript` (Typen) + `openapi-fetch` (typsicherer Client) in `frontend/src/api/generated`.

Generierter Code wird nicht eingecheckt.

## Konsequenzen
* API-Änderungen sind immer Spec-Änderungen und fallen im Review auf.
* Geld als `int64` Cent vermeidet Gleitkomma- und Rundungsdiskussionen an der Schnittstelle.
* `openapi-typescript` statt `openapi-generator` im Frontend, weil es ohne JVM läuft und schlanke Typen erzeugt.
