import type { Notice } from '../../api/types';

/**
 * Hinweise der Berechnung (`NetSalaryResult.notices`). Bekannte Codes bekommen eine verständliche
 * Überschrift und ein Symbol; der Text kommt vom Server (`message`), damit Details wie Jahr oder Betrag stimmen.
 * Unbekannte Codes werden mit „Hinweis“ und der Servermeldung angezeigt.
 */

export type NoticeIcon = 'info' | 'warn' | 'clock' | 'family' | 'map' | 'euro' | 'briefcase';

interface NoticeStyle {
  title: string;
  icon: NoticeIcon;
  /** Ersatztext, falls der Server keine Meldung liefert. */
  fallback: string;
}

export const NOTICE_STYLES: Record<string, NoticeStyle> = {
  PROVISIONAL_PARAMETERS: {
    title: 'Vorläufige Rechengrößen',
    icon: 'clock',
    fallback: 'Einige Rechengrößen dieses Jahres sind noch nicht amtlich verkündet.',
  },
  PARENT_IMPLIED: {
    title: 'Elterneigenschaft angenommen',
    icon: 'family',
    fallback: 'Wegen der Angaben zu Kindern wird kein Kinderlosenzuschlag zur Pflegeversicherung berechnet.',
  },
  LEGAL_AREA_ASSUMED: {
    title: 'Rechtskreis angenommen',
    icon: 'map',
    fallback: 'Der Rechtskreis der Renten- und Arbeitslosenversicherung wurde aus dem Bundesland abgeleitet.',
  },
  PKV_SELF_PAYER: {
    title: 'Private Krankenversicherung',
    icon: 'euro',
    fallback:
      'Die Auszahlung unterstellt, dass der Arbeitgeber die Prämie abführt. Zahlst du selbst, überweist er zusätzlich die volle Prämie (Eigenanteil plus Arbeitgeberzuschuss).',
  },
  MINIJOB: {
    title: 'Minijob',
    icon: 'briefcase',
    fallback:
      'Lohnsteuer in der Regel pauschal über den Arbeitgeber, Rentenversicherung mit Befreiungsmöglichkeit.',
  },
  TRANSITION_ZONE: {
    title: 'Übergangsbereich',
    icon: 'briefcase',
    fallback: 'Reduzierte Arbeitnehmerbeiträge zur Sozialversicherung.',
  },
  YEARLY_WITH_MIDYEAR_CHANGE: {
    title: 'Rechtsänderung im Jahr',
    icon: 'warn',
    fallback:
      'Im gewählten Jahr ändert sich der Rechtsstand. Die Sozialversicherung wurde mit dem Stand des gewählten Monats hochgerechnet.',
  },
};

export function describeNotice(notice: Notice): { title: string; text: string; icon: NoticeIcon } {
  const style = NOTICE_STYLES[notice.code];
  const message = notice.message.trim();
  if (!style) return { title: 'Hinweis', text: message || notice.code, icon: 'info' };
  return { title: style.title, text: message || style.fallback, icon: style.icon };
}

const ICON_PATHS: Record<NoticeIcon, string> = {
  info: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Zm1 15h-2v-6h2v6Zm0-8h-2V7h2v2Z',
  warn: 'M1 21h22L12 2 1 21Zm12-3h-2v-2h2v2Zm0-4h-2v-4h2v4Z',
  clock:
    'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Zm0 18a8 8 0 1 1 0-16 8 8 0 0 1 0 16Zm.5-13H11v6l5.2 3.2.8-1.3-4.5-2.7V7Z',
  family:
    'M8 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6Zm8 0a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM8 13c-2.7 0-8 1.3-8 4v3h16v-3c0-2.7-5.3-4-8-4Zm8 0c-.3 0-.7 0-1.1.1 1.2.9 2.1 2.1 2.1 3.9v3h7v-3c0-2.7-5.3-4-8-4Z',
  map: 'M12 2a7 7 0 0 0-7 7c0 5.3 7 13 7 13s7-7.7 7-13a7 7 0 0 0-7-7Zm0 9.5A2.5 2.5 0 1 1 12 6.5a2.5 2.5 0 0 1 0 5Z',
  euro: 'M15 18.5A6.5 6.5 0 0 1 9.2 15H15v-2H8.6a6.4 6.4 0 0 1 0-2H15V9H9.2A6.5 6.5 0 0 1 15 5.5c1.6 0 3.1.6 4.2 1.6L21 5.3A9 9 0 0 0 6.6 9H3v2h3.1a8.3 8.3 0 0 0 0 2H3v2h3.6A9 9 0 0 0 21 18.7l-1.8-1.8a6.4 6.4 0 0 1-4.2 1.6Z',
  briefcase:
    'M20 6h-4V4c0-1.1-.9-2-2-2h-4c-1.1 0-2 .9-2 2v2H4c-1.1 0-2 .9-2 2v11c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2Zm-6 0h-4V4h4v2Z',
};

export function NoticeList({ notices }: { notices: readonly Notice[] }) {
  if (notices.length === 0) return null;
  return (
    <ul className="notice notice-warn notices" aria-label="Hinweise zur Berechnung">
      {notices.map((n, i) => {
        const { title, text, icon } = describeNotice(n);
        return (
          <li key={`${n.code}-${i}`} data-code={n.code}>
            <svg className="notice-icon" viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
              <path d={ICON_PATHS[icon]} fill="currentColor" />
            </svg>
            <span>
              <b>{title}:</b> {text}
            </span>
          </li>
        );
      })}
    </ul>
  );
}
