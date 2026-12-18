import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    strictPort: true,
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('react-router') || id.includes('react-dom') || id.includes('/react/')) {
              return 'vendor-react';
            }
            if (id.includes('framer-motion')) return 'vendor-motion';
            if (id.includes('lucide-react')) return 'vendor-icons';
            if (id.includes('axios') || id.includes('@stomp/stompjs') || id.includes('zod')) {
              return 'vendor-network';
            }
          }
          if (id.includes('packages/portal-ui') || id.includes('packages\\portal-ui')) {
            return 'portal-ui';
          }
        },
      },
    },
  },
  test: {
    environment: 'jsdom',
  },
});
