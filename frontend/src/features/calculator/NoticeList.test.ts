import { describe, expect, it } from 'vitest';

import { describeNotice, NOTICE_STYLES } from './NoticeList';

// QA-Review: Ersatztexte müssen zur Spec passen (api/openapi.yaml, NetSalaryResult.payoutCents).
describe('describeNotice', () => {
  it('nutzt die Servermeldung, wenn vorhanden', () => {
    const d = describeNotice({ code: 'MINIJOB', message: '  Text vom Server  ' });
    expect(d.title).toBe('Minijob');
    expect(d.text).toBe('Text vom Server');
  });

  it('fällt bei leerer Meldung auf den Ersatztext zurück', () => {
    const d = describeNotice({ code: 'TRANSITION_ZONE', message: '   ' });
    expect(d.text).toBe(NOTICE_STYLES.TRANSITION_ZONE?.fallback);
  });

  it('unbekannte Codes: Titel „Hinweis“, Code als Text, wenn keine Meldung', () => {
    expect(describeNotice({ code: 'NEW_CODE', message: '' })).toEqual({
      title: 'Hinweis',
      text: 'NEW_CODE',
      icon: 'info',
    });
  });

  it('PKV_SELF_PAYER: Selbstzahler erhalten die volle Prämie (Eigenanteil + Zuschuss), nicht nur den Eigenanteil', () => {
    const text = describeNotice({ code: 'PKV_SELF_PAYER', message: '' }).text;
    expect(text).toContain('volle Prämie');
    expect(text).not.toMatch(/überweist er den Eigenanteil zusätzlich/);
  });

  it('kennt alle in der Spec genannten Hinweis-Codes', () => {
    for (const code of [
      'PROVISIONAL_PARAMETERS',
      'PARENT_IMPLIED',
      'LEGAL_AREA_ASSUMED',
      'PKV_SELF_PAYER',
      'MINIJOB',
      'TRANSITION_ZONE',
      'YEARLY_WITH_MIDYEAR_CHANGE',
    ]) {
      expect(NOTICE_STYLES[code], code).toBeDefined();
    }
  });
});
