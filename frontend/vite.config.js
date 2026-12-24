import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // During development the API gateway is reached through the Vite proxy.
    proxy: { '/api': process.env.GATEWAY_URL || 'http://localhost:8080' },
  },
});
