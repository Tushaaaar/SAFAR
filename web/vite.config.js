import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const BACKEND = process.env.SAFAR_BACKEND_URL || 'http://127.0.0.1:8080';

export default defineConfig({
  plugins: [react()],
  define: {
    global: 'globalThis',
  },
  server: {
    host: true,
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': BACKEND,
      '/actuator': BACKEND,
      '/ws': {
        target: BACKEND.replace(/^http/, 'ws'),
        ws: true,
      },
    },
  },
});
