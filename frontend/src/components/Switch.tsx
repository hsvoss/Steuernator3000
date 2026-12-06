import type { ReactNode } from 'react';

interface SwitchProps {
  label: ReactNode;
  checked: boolean;
  onChange: (checked: boolean) => void;
  hint?: ReactNode;
}

/** iOS-Schalter auf Basis einer nativen Checkbox (`role="switch"`). */
export function Switch({ label, checked, onChange, hint }: SwitchProps) {
  return (
    <div className="field">
      <label className="switch">
        <span>{label}</span>
        <input type="checkbox" role="switch" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      </label>
      {hint && <p className="hint">{hint}</p>}
    </div>
  );
}
