/// <reference types="@rsbuild/core/types" />

interface ImportMetaEnv {
  /** Basis-URL der API, z. B. `https://api.example.org/`. Standard: relativ zur Seite (`/`). */
  readonly PUBLIC_API_BASE_URL?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
