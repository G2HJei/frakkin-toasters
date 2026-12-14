/// <reference types="vite/client" />

// the files of the repository's assets/, by their paths in it (vite.config.ts)
declare module 'virtual:asset-files' {
  const files: string[];
  export default files;
}
