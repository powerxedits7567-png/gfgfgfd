import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import path from 'path';
import fs from 'fs';
import { defineConfig, Plugin } from 'vite';

function downloadHeadersPlugin(): Plugin {
  return {
    name: 'download-headers-plugin',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const url = req.url || '';
        
        // Handle JAR download with explicit attachment headers to fix Chrome blocking
        if (url.includes('SecurityCraft-Paper') && url.endsWith('.jar') || url.includes('/api/download/jar')) {
          const jarPath = path.resolve(__dirname, 'public/SecurityCraft-Paper-2.0.0-CROSSPLAY.jar');
          if (fs.existsSync(jarPath)) {
            const stat = fs.statSync(jarPath);
            res.setHeader('Content-Type', 'application/octet-stream');
            res.setHeader('Content-Disposition', 'attachment; filename="SecurityCraft-Paper-2.0.0-CROSSPLAY.jar"');
            res.setHeader('Content-Length', stat.size);
            res.setHeader('Access-Control-Allow-Origin', '*');
            res.setHeader('Cache-Control', 'no-cache');
            const stream = fs.createReadStream(jarPath);
            return stream.pipe(res);
          }
        }

        // Handle Safe ZIP download
        if (url.includes('PLUGIN.zip') || url.includes('/api/download/zip')) {
          const zipPath = path.resolve(__dirname, 'public/SecurityCraft-Paper-v2.0.0-PLUGIN.zip');
          if (fs.existsSync(zipPath)) {
            const stat = fs.statSync(zipPath);
            res.setHeader('Content-Type', 'application/zip');
            res.setHeader('Content-Disposition', 'attachment; filename="SecurityCraft-Paper-v2.0.0-PLUGIN.zip"');
            res.setHeader('Content-Length', stat.size);
            res.setHeader('Access-Control-Allow-Origin', '*');
            res.setHeader('Cache-Control', 'no-cache');
            const stream = fs.createReadStream(zipPath);
            return stream.pipe(res);
          }
        }

        // Handle Forge-Style Java + ViaVersion Resource Pack download
        if (url.includes('/api/download/pack-java') || url.includes('SecurityCraft-Java-ViaVer-Pack.zip')) {
          const filePath = path.resolve(__dirname, 'public/SecurityCraft-Java-ViaVer-Pack.zip');
          if (fs.existsSync(filePath)) {
            const stat = fs.statSync(filePath);
            res.setHeader('Content-Type', 'application/zip');
            res.setHeader('Content-Disposition', 'attachment; filename="SecurityCraft-Java-ViaVer-Pack.zip"');
            res.setHeader('Content-Length', stat.size);
            res.setHeader('Access-Control-Allow-Origin', '*');
            res.setHeader('Cache-Control', 'no-cache');
            return fs.createReadStream(filePath).pipe(res);
          }
        }

        // Handle Bedrock .mcpack Resource Pack download
        if (url.includes('/api/download/pack-bedrock') || url.includes('SecurityCraft-Bedrock-Pack.mcpack')) {
          const filePath = path.resolve(__dirname, 'public/SecurityCraft-Bedrock-Pack.mcpack');
          if (fs.existsSync(filePath)) {
            const stat = fs.statSync(filePath);
            res.setHeader('Content-Type', 'application/octet-stream');
            res.setHeader('Content-Disposition', 'attachment; filename="SecurityCraft-Bedrock-Pack.mcpack"');
            res.setHeader('Content-Length', stat.size);
            res.setHeader('Access-Control-Allow-Origin', '*');
            res.setHeader('Cache-Control', 'no-cache');
            return fs.createReadStream(filePath).pipe(res);
          }
        }

        // Handle Crossplay Resource Pack Bundle (Java + ViaVersion + Bedrock + Geyser Mappings)
        if (url.includes('/api/download/pack-bundle') || url.includes('SecurityCraft-Crossplay-Packs.zip')) {
          const filePath = path.resolve(__dirname, 'public/SecurityCraft-Crossplay-Packs.zip');
          if (fs.existsSync(filePath)) {
            const stat = fs.statSync(filePath);
            res.setHeader('Content-Type', 'application/zip');
            res.setHeader('Content-Disposition', 'attachment; filename="SecurityCraft-Crossplay-Packs.zip"');
            res.setHeader('Content-Length', stat.size);
            res.setHeader('Access-Control-Allow-Origin', '*');
            res.setHeader('Cache-Control', 'no-cache');
            return fs.createReadStream(filePath).pipe(res);
          }
        }

        next();
      });
    },
  };
}

export default defineConfig(() => {
  return {
    plugins: [react(), tailwindcss(), downloadHeadersPlugin()],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, '.'),
      },
    },
    server: {
      // HMR is disabled in AI Studio via DISABLE_HMR env var.
      // Do not modify—file watching is disabled to prevent flickering during agent edits.
      hmr: process.env.DISABLE_HMR !== 'true',
      // Disable file watching when DISABLE_HMR is true to save CPU during agent edits.
      watch: process.env.DISABLE_HMR === 'true' ? null : {},
    },
  };
});
