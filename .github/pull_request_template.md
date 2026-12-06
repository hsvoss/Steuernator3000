## Worum geht es?

<!-- Kurzbeschreibung der Änderung und Motivation. Verweis auf Anforderung/Issue. -->

## Art der Änderung

- [ ] Fachlogik (Steuer / Sozialversicherung / Rechengrößen)
- [ ] API-Contract (`api/openapi.yaml`)
- [ ] Backend / Frontend ohne Fachänderung
- [ ] Build, CI, Container
- [ ] Dokumentation

## Definition of Done

- [ ] PR-Titel ist ein Conventional Commit (`typ(bereich): beschreibung`)
- [ ] `./gradlew build` grün
- [ ] Frontend: `npm run typecheck`, `npm run lint`, `npm test`, `npm run build` grün (falls betroffen)
- [ ] `make lint-api` grün (falls `api/openapi.yaml` geändert)
- [ ] Referenzfälle unter `docs/testing/` ergänzt/aktualisiert (bei Fachänderungen)
- [ ] Neue Rechengrößen mit Quellenangabe (Gesetz, Verordnung, BMF-Schreiben)
- [ ] ADR angelegt (bei Architekturentscheidungen)
- [ ] Kein `double`/`float` für Geldbeträge, keine handgeschriebenen Steuerformeln
- [ ] Dokumentation aktualisiert

## Rechtsgrundlage / Quellen

<!-- Bei Fachänderungen: Paragraf, Verordnung, PAP-Version, Link. -->

## Hinweise für Review

<!-- Was soll besonders geprüft werden? Offene Fragen? -->
