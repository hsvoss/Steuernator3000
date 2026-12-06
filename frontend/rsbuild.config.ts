import { defineConfig } from '@rsbuild/core';
import { pluginReact } from '@rsbuild/plugin-react';

/**
 * Rsbuild-Konfiguration.
 *
 * * `PUBLIC_*`-Umgebungsvariablen (z. B. `PUBLIC_API_BASE_URL`) landen automatisch in `import.meta.env`.
 * * Im Dev-Server wird `/api` an das Spring-Boot-Backend auf Port 8080 weitergereicht.
 */
export default defineConfig({
  plugins: [pluginReact()],
  source: {
    entry: { index: './src/index.tsx' },
  },
  html: {
    template: './index.html',
    title: 'Brutto-Netto-Rechner',
    meta: {
      description: 'Brutto-Netto-Rechner für Deutschland, Abrechnungsjahre 2020–2027',
      viewport: 'width=device-width, initial-scale=1, viewport-fit=cover',
      'color-scheme': 'light dark',
    },
  },
  server: {
    port: 3000,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
});
