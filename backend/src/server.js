import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { FileDiamondStore } from './store.js';
import { createAppHandler } from './trakteerWebhook.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const port = Number(process.env.PORT || 3000);
const webhookToken = process.env.TRAKTEER_WEBHOOK_TOKEN || '';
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
    store
  })
);

server.listen(port, () => {
  const tokenStatus = webhookToken.trim().length > 0 ? 'configured' : 'missing';
  console.log(`[VelvetChat] Trakteer webhook server listening on port ${port} (token: ${tokenStatus})`);
});

function shutdown() {
  server.close(() => {
    process.exit(0);
  });
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
