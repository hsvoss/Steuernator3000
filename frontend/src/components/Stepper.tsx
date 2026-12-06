import { useId } from 'react';
import { formatDecimal } from '../lib/format';

interface StepperProps {
  label: string;
  value: number;
  onChange: (value: number) => void;
  min: number;
  max: number;
  step?: number;
}

/** Plus/Minus-Stepper; als `spinbutton` auch per Pfeiltasten bedienbar. */
export function Stepper({ label, value, onChange, min, max, step = 1 }: StepperProps) {
  const id = useId();
  const set = (v: number) => onChange(Math.min(max, Math.max(min, Math.round(v / step) * step)));
  return (
    <div>
      <div className="lab" id={id}>
        <span>{label}</span>
      </div>
      <div className="stepper">
        <button
          type="button"
          tabIndex={-1}
          aria-label={`${label} verringern`}
          disabled={value <= min}
          onClick={() => set(value - step)}
        >
          −
        </button>
        <output
          role="spinbutton"
          tabIndex={0}
          aria-labelledby={id}
          aria-valuemin={min}
          aria-valuemax={max}
          aria-valuenow={value}
          aria-valuetext={formatDecimal(value, 1)}
          onKeyDown={(e) => {
            const delta: Record<string, number> = {
              ArrowUp: step,
              ArrowRight: step,
              ArrowDown: -step,
              ArrowLeft: -step,
            };
            if (e.key === 'Home') set(min);
            else if (e.key === 'End') set(max);
            else if (delta[e.key] !== undefined) set(value + (delta[e.key] ?? 0));
            else return;
            e.preventDefault();
          }}
        >
          {formatDecimal(value, 1)}
        </output>
        <button
          type="button"
          tabIndex={-1}
          aria-label={`${label} erhöhen`}
          disabled={value >= max}
          onClick={() => set(value + step)}
        >
          +
        </button>
      </div>
    </div>
  );
}
