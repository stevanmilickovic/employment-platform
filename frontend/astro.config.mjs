import { defineConfig } from 'astro/config';

const proxy = {
  '/api': process.env.BACKEND_ORIGIN ?? 'http://127.0.0.1:8080',
};

export default defineConfig({
  devToolbar: { enabled: false },
  vite: {
    server: { proxy },
    preview: { proxy },
  },
});
