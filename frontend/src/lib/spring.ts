import { useEffect, useRef, useState, useSyncExternalStore } from 'react';

/**
 * Feder-Animation im Stil von SwiftUI (`response`, `dampingFraction`).
 * Reine Physik in `stepSpring`, React-Anbindung in `useSpring` / `useSpringCallback`.
 */
export interface SpringConfig {
  /** Antwortzeit in Sekunden (Periode der ungedämpften Schwingung). */
  response: number;
  /** Dämpfungsgrad; 1 = kritisch gedämpft, < 1 = leichtes Überschwingen. */
  damping: number;
}

export const DEFAULT_SPRING: SpringConfig = { response: 0.35, damping: 1 };

export interface SpringState {
  position: number;
  velocity: number;
}

/** Ein Integrationsschritt (semi-implizites Euler-Verfahren). `dt` in Sekunden. */
export function stepSpring(
  state: SpringState,
  target: number,
  dt: number,
  config: SpringConfig,
): SpringState {
  const stiffness = ((2 * Math.PI) / config.response) ** 2;
  const friction = (4 * Math.PI * config.damping) / config.response;
  const velocity = state.velocity + (-stiffness * (state.position - target) - friction * state.velocity) * dt;
  return { position: state.position + velocity * dt, velocity };
}

export function isSettled(state: SpringState, target: number, epsilon = 0.01): boolean {
  return Math.abs(state.position - target) < epsilon && Math.abs(state.velocity) < epsilon;
}

// --- prefers-reduced-motion -------------------------------------------------------------------

const REDUCED_MOTION_QUERY = '(prefers-reduced-motion: reduce)';

function reducedMotionList(): MediaQueryList | null {
  return typeof window !== 'undefined' && typeof window.matchMedia === 'function'
    ? window.matchMedia(REDUCED_MOTION_QUERY)
    : null;
}

export function prefersReducedMotion(): boolean {
  return reducedMotionList()?.matches ?? false;
}

export function usePrefersReducedMotion(): boolean {
  return useSyncExternalStore(
    (onChange) => {
      const list = reducedMotionList();
      list?.addEventListener('change', onChange);
      return () => list?.removeEventListener('change', onChange);
    },
    prefersReducedMotion,
    () => false,
  );
}

// --- Hooks -------------------------------------------------------------------------------------

/**
 * Ruft `apply(x)` in jedem Frame auf, bis die Feder `target` erreicht hat – ohne React-Rerender.
 * Ideal für `style.transform`/`style.width`. Bei reduzierter Bewegung wird sofort gesprungen.
 */
export function useSpringCallback(
  target: number,
  apply: (value: number) => void,
  config: SpringConfig = DEFAULT_SPRING,
): void {
  const state = useRef<SpringState | null>(null);
  const applyRef = useRef(apply);
  const configRef = useRef(config);
  useEffect(() => {
    applyRef.current = apply;
    configRef.current = config;
  });

  useEffect(() => {
    if (state.current === null || prefersReducedMotion() || typeof requestAnimationFrame !== 'function') {
      state.current = { position: target, velocity: 0 };
      applyRef.current(target);
      return;
    }
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      const dt = Math.min(0.032, Math.max(0.001, (now - last) / 1000));
      last = now;
      const current = state.current ?? { position: target, velocity: 0 };
      let next = stepSpring(current, target, dt, configRef.current);
      if (isSettled(next, target)) next = { position: target, velocity: 0 };
      state.current = next;
      applyRef.current(next.position);
      if (next.position !== target || next.velocity !== 0) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [target]);
}

/** Wie `useSpringCallback`, liefert den animierten Wert aber als React-State (für Text). */
export function useSpring(target: number, config: SpringConfig = DEFAULT_SPRING): number {
  const [value, setValue] = useState(target);
  useSpringCallback(target, setValue, config);
  return value;
}
