// Bundles the React island for the Angular console into public/react/react-bits.js.
// Run by the build:react script, and before start, build and test.
import { build } from 'esbuild';

await build({
  entryPoints: ['react/entry.tsx'],
  bundle: true,
  format: 'iife',
  jsx: 'automatic',
  minify: true,
  target: 'es2022',
  define: { 'process.env.NODE_ENV': '"production"' },
  outfile: 'public/react/react-bits.js',
  logLevel: 'warning',
});
console.log('React island built: public/react/react-bits.js');
