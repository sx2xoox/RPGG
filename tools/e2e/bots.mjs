#!/usr/bin/env node
// Multi-bot join test for the Resona test server (HANDOFF §7-1: "여러 명이 접속한 상황을 봇으로 테스트").
//
// The bots are protocol clients (mineflayer), not real clients: they verify that many accounts can
// log in at once, get a session/profile, move and chat without errors, and disconnect cleanly.
// They do NOT create characters or play the tutorial (that needs the real-client harness,
// tools/client/session.py with tools/client/scripts/e2e_first_quest.yml).
//
// Preconditions:
//   - A test server is ALREADY running (this script never boots one). Respect the shared lock:
//     whoever holds /tmp/resona-test-server.lock owns the server; only join a server you started
//     or that the lock holder started for this test.
//   - The server is offline-mode (bots use offline usernames) and the bot names are whitelisted
//     (console: `whitelist add E2EBot1` ... or turn the whitelist off for the run).
//   - ViaVersion/ViaBackwards on the server accept the bot protocol version. Pass --version with
//     the Minecraft version your mineflayer build supports if auto-detection fails.
//   - mineflayer installed next to this script:  cd tools/e2e && npm install mineflayer
//     (not vendored in the repo; needs network once).
//
// Usage:
//   node tools/e2e/bots.mjs [--count 5] [--host localhost] [--port 25565]
//                           [--prefix E2EBot] [--hold 20] [--version 1.21.4]
//
// Exit code 0 only if every bot spawned, chatted and disconnected without a kick/error.

const args = process.argv.slice(2);
const opt = (name, fallback) => {
  const i = args.indexOf(`--${name}`);
  return i >= 0 && args[i + 1] !== undefined ? args[i + 1] : fallback;
};
const count = Number(opt('count', '5'));
const host = opt('host', 'localhost');
const port = Number(opt('port', '25565'));
const prefix = opt('prefix', 'E2EBot');
const holdSeconds = Number(opt('hold', '20'));
const version = opt('version', undefined);

let mineflayer;
try {
  mineflayer = (await import('mineflayer')).default;
} catch {
  console.error('mineflayer is not installed. Run: cd tools/e2e && npm install mineflayer');
  process.exit(2);
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function runBot(index) {
  const username = `${prefix}${index + 1}`;
  const bot = mineflayer.createBot({ host, port, username, auth: 'offline', version });
  const result = { username, spawned: false, chatted: false, error: null };
  try {
    await new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error('spawn timeout (30s)')), 30_000);
      bot.once('spawn', () => { clearTimeout(timer); resolve(); });
      bot.once('kicked', (reason) => { clearTimeout(timer); reject(new Error(`kicked: ${reason}`)); });
      bot.once('error', (err) => { clearTimeout(timer); reject(err); });
    });
    result.spawned = true;
    // Stagger chat/movement so the bots act at the same time, not in lockstep.
    await sleep(index * 300);
    bot.chat(`e2e bot ${index + 1} online`);
    result.chatted = true;
    bot.setControlState('forward', true);
    await sleep(1_500);
    bot.setControlState('forward', false);
    bot.setControlState('jump', true);
    await sleep(400);
    bot.setControlState('jump', false);
    await sleep(Math.max(0, holdSeconds * 1000 - index * 300));
  } catch (err) {
    result.error = String(err && err.message ? err.message : err);
  } finally {
    try { bot.quit('e2e done'); } catch { /* already gone */ }
  }
  console.log(`${result.username}: spawned=${result.spawned} chatted=${result.chatted}` +
    (result.error ? ` error=${result.error}` : ''));
  return result;
}

console.log(`joining ${count} bots to ${host}:${port} as ${prefix}1..${prefix}${count}`);
const results = await Promise.all(Array.from({ length: count }, (_, i) => runBot(i)));
const failed = results.filter((r) => !r.spawned || !r.chatted || r.error);
console.log(failed.length === 0
  ? `OK: ${count}/${count} bots joined, acted and left cleanly`
  : `FAIL: ${failed.length}/${count} bots failed (${failed.map((r) => r.username).join(', ')})`);
process.exit(failed.length === 0 ? 0 : 1);
