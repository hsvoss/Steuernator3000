import { useId, useRef, type KeyboardEvent, type PointerEvent } from 'react';
import { useSpringCallback } from '../lib/spring';

export interface SegmentOption<T extends string | number> {
  value: T;
  label: string;
  /** Zugänglicher Name, falls `label` abgekürzt ist (z. B. römische Ziffern). */
  ariaLabel?: string;
}

interface SegmentedControlProps<T extends string | number> {
  options: readonly SegmentOption<T>[];
  value: T;
  onChange: (value: T) => void;
  /** Sichtbare Beschriftung wird über `labelledBy` verknüpft, sonst `ariaLabel`. */
  ariaLabel?: string;
  labelledBy?: string;
}

const THUMB_SPRING = { response: 0.3, damping: 0.85 };

/**
 * Segment-Steuerelement im Apple-Stil (Radiogruppe).
 * Tastatur: Pfeiltasten, Pos1/Ende; Zeiger: Tippen oder über die Segmente ziehen.
 */
export function SegmentedControl<T extends string | number>({
  options,
  value,
  onChange,
  ariaLabel,
  labelledBy,
}: SegmentedControlProps<T>) {
  const rootRef = useRef<HTMLDivElement>(null);
  const thumbRef = useRef<HTMLDivElement>(null);
  const buttonRefs = useRef<(HTMLButtonElement | null)[]>([]);
  const dragging = useRef(false);
  const id = useId();
  const index = Math.max(
    0,
    options.findIndex((o) => o.value === value),
  );

  useSpringCallback(
    index,
    (x) => {
      if (thumbRef.current) thumbRef.current.style.transform = `translateX(${x * 100}%)`;
    },
    THUMB_SPRING,
  );

  const select = (i: number, focus = false) => {
    const clamped = Math.max(0, Math.min(options.length - 1, i));
    const option = options[clamped];
    if (!option) return;
    if (option.value !== value) onChange(option.value);
    if (focus) buttonRefs.current[clamped]?.focus();
  };

  const pick = (e: PointerEvent) => {
    const root = rootRef.current;
    if (!root) return;
    const rect = root.getBoundingClientRect();
    if (rect.width <= 0) return;
    select(Math.floor(((e.clientX - rect.left) / rect.width) * options.length));
  };

  const onKeyDown = (e: KeyboardEvent) => {
    const next: Record<string, number> = {
      ArrowRight: index + 1,
      ArrowDown: index + 1,
      ArrowLeft: index - 1,
      ArrowUp: index - 1,
      Home: 0,
      End: options.length - 1,
    };
    const target = next[e.key];
    if (target === undefined) return;
    e.preventDefault();
    select(target, true);
  };

  return (
    <div
      ref={rootRef}
      className="seg"
      role="radiogroup"
      aria-label={labelledBy ? undefined : ariaLabel}
      aria-labelledby={labelledBy}
      style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}
      onKeyDown={onKeyDown}
      onPointerDown={(e) => {
        if (e.pointerType === 'mouse' && e.button !== 0) return;
        dragging.current = true;
        rootRef.current?.setPointerCapture?.(e.pointerId);
        pick(e);
      }}
      onPointerMove={(e) => {
        if (dragging.current) pick(e);
      }}
      onPointerUp={() => (dragging.current = false)}
      onPointerCancel={() => (dragging.current = false)}
    >
      <div
        ref={thumbRef}
        className="thumb"
        aria-hidden="true"
        style={{ width: `calc((100% - 4px) / ${options.length})` }}
      />
      {options.map((option, i) => {
        const checked = i === index;
        return (
          <button
            key={String(option.value)}
            id={`${id}-${i}`}
            ref={(el) => {
              buttonRefs.current[i] = el;
            }}
            type="button"
            role="radio"
            aria-checked={checked}
            aria-label={option.ariaLabel}
            tabIndex={checked ? 0 : -1}
            onClick={() => select(i)}
          >
            {option.label}
          </button>
        );
      })}
    </div>
  );
}
