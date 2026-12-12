import { build } from 'esbuild';
import { cp, mkdir, copyFile } from 'node:fs/promises';

await build({ entryPoints: ['src/frontend/renderer.js'], bundle: true, minify: true,
  format: 'iife', platform: 'browser', target: ['es2022'], outfile: 'src/main/resources/static/js/renderer.bundle.js' });
const target = 'src/main/resources/static/vendor/katex';
await mkdir(target, { recursive: true });
await copyFile('node_modules/katex/dist/katex.min.css', `${target}/katex.min.css`);
await cp('node_modules/katex/dist/fonts', `${target}/fonts`, { recursive: true });
