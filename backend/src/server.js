import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { FileDiamondStore } from './store.js';
import { createAppHandler } from './trakteerWebhook.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const port = Number(process.env.PORT || 3000);
const webhookToken = process.env.TRAKTEER_WEBHOOK_TOKEN || '';
const adminSecret = process.env.ADMIN_SECRET || '';
const sessionSecret = process.env.SESSION_SECRET || '';
const googleClientId = process.env.GOOGLE_WEB_CLIENT_ID || '';
const dataDir = process.env.LEDGER_DATA_DIR
  ? path.resolve(process.env.LEDGER_DATA_DIR)
  : path.resolve(__dirname, '..', 'data');

const store = new FileDiamondStore({
  baseDir: dataDir,
  fileName: 'trakteer-ledger.json'
});

const server = http.createServer(
  createAppHandler({
    webhookToken,
    adminSecret,
    sessionSecret,
    googleClientId,
    store
  })
);

server.listen(port, () => {
  const webhookStatus = webhookToken.trim().length > 0 ? 'configured' : 'missing';
  const adminStatus = adminSecret.trim().length > 0 ? 'configured' : 'missing';
  console.log(
    `[VelvetChat] Backend listening on port ${port} (webhookToken: ${webhookStatus}, adminSecret: ${adminStatus})`
  );
});

function shutdown() {
  server.close(() => {
    process.exit(0);
  });
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
