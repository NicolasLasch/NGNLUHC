// Starts every mini-game with two real clients (mineflayer) on the test server, plays a little and ends it.
// Usage: node minigame-test.js [host] [port]   (NgnlBot must be op: the smoke test runs "op NgnlBot")
// The mini-games are started with "/ngnl minigame <TYPE> NgnlBot NgnlBot2" (test mode: no hearts lost).
// The plugin exceptions are caught by the log check of smoke-test.sh; here we check the clients stay connected.
const mineflayer = require('mineflayer');

const HOST = process.argv[2] || 'localhost';
const PORT = parseInt(process.argv[3] || '25599', 10);
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const failures = [];
const check = (name, ok, detail = '') => {
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? '  -> ' + detail : ''}`);
  if (!ok) failures.push(name);
};

const ALL_TYPES = ['SPLEEF', 'TNT_RUN', 'PARKOUR', 'BLOC_PARTY', 'SUMO', 'SPLEGG', 'FLOOR_IS_LAVA', 'DES_A_COUDRE',
  'ANVIL_RAIN', 'WORD_CHAIN_BATTLE', 'LOGICAL_DEDUCTION', 'MENTAL_CHESS', 'MEMORY_GAME'];
// MINIGAMES=MENTAL_CHESS,SPLEEF restricts the run (handy to debug one game)
const TYPES = process.env.MINIGAMES ? process.env.MINIGAMES.split(',') : ALL_TYPES;
const WORDS = { e: 'eclair', t: 'table', n: 'neige', u: 'usine', r: 'rouge' };

function makeBot(username) {
  const bot = mineflayer.createBot({ host: HOST, port: PORT, username, version: '1.21.4', auth: 'offline' });
  bot.chatLog = [];
  bot.kickedReason = null;
  bot.on('messagestr', (message) => bot.chatLog.push(message));
  bot.on('kicked', (reason) => { bot.kickedReason = reason; console.log('KICKED', username, JSON.stringify(reason)); });
  bot.on('error', (error) => console.log('ERROR', username, error.message));
  bot.on('resourcePack', () => bot.acceptResourcePack());
  return bot;
}

const first = makeBot('NgnlBot');
const second = makeBot('NgnlBot2');
const connected = (bot) => bot.entity !== undefined && bot.kickedReason === null;

/** Extra interactions for the mini-games that need a click, a throw or a chat message. */
async function play(type) {
  if (type === 'MENTAL_CHESS') {
    const boardOpen = () => !!first.currentWindow && /Mental Chess/.test(JSON.stringify(first.currentWindow.title));
    for (let i = 0; i < 40 && !boardOpen(); i++) await sleep(1000);
    check('chess board opens', boardOpen());
    if (first.currentWindow) {
      await first.clickWindow(1, 0, 0);      // white pawn on a2
      await sleep(400);
      await first.clickWindow(2, 0, 0);      // one square forward
      await sleep(1500);
      check('chess move was played (it is black to move)', first.chatLog.some((line) => /Waiting|Selected|Pièce sélectionnée|waiting/i.test(line)));
    }
  } else if (type === 'SPLEGG') {
    first.setQuickBarSlot(0);
    for (let i = 0; i < 4; i++) { first.activateItem(); await sleep(400); }
  } else if (type === 'WORD_CHAIN_BATTLE') {
    const lines = () => [...first.chatLog, ...second.chatLog];
    for (let i = 0; i < 45 && !lines().some((line) => /Mot de départ/.test(line)); i++) await sleep(1000);
    await sleep(8000);   // the 5 second countdown before the first turn
    const start = lines().find((line) => /Mot de départ/.test(line));
    check('word chain announces a starting word', !!start);
    const last = start ? start.trim().slice(-1).toLowerCase() : 'e';
    first.chat(last + 'zqxwv');      // right letter, not a word
    second.chat(last + 'zqxwv');
    for (let i = 0; i < 10 && !lines().some((line) => /n'existe pas dans le dictionnaire/.test(line)); i++) await sleep(1000);
    check('a made-up word is refused by the dictionary', lines().some((line) => /n'existe pas dans le dictionnaire/.test(line)));
    first.chat(WORDS[last] || 'eclair');
    second.chat(WORDS[last] || 'eclair');
    await sleep(2000);
    check('a real word is accepted', lines().some((line) => /✓|accepted|accepté|Next|Prochain/i.test(line)));
  }
}

(async () => {
  await Promise.all([new Promise((r) => first.once('spawn', r)), new Promise((r) => second.once('spawn', r))]);
  first.physicsEnabled = false;
  second.physicsEnabled = false;
  console.log('both bots spawned');
  await sleep(3000);

  first.chat('/ngnl start');
  for (let i = 0; i < 150 && !first.chatLog.some((line) => /begun|commenc|commencé/i.test(line)); i++) await sleep(1000);
  await sleep(10000);   // roles revealed, cards open
  for (const bot of [first, second]) { if (bot.currentWindow) bot.closeWindow(bot.currentWindow); }
  check('both bots are in the game', connected(first) && connected(second));

  for (const type of TYPES) {
    first.chat(`/ngnl minigame ${type} NgnlBot NgnlBot2`);
    await sleep(14000);
    const before = failures.length;
    await play(type);
    if (failures.length > before) {
      console.log(`--- chat of NgnlBot during ${type} ---\n` + first.chatLog.slice(-25).join('\n'));
      console.log(`--- chat of NgnlBot2 during ${type} ---\n` + second.chatLog.slice(-10).join('\n'));
    }
    check(`${type}: clients stay connected`, connected(first) && connected(second));
    first.chat('/ngnl minigame end NgnlBot');
    await sleep(4000);
    for (const bot of [first, second]) { if (bot.currentWindow) bot.closeWindow(bot.currentWindow); }
  }

  first.chat('/ngnl stop');
  await sleep(8000);
})().then(() => {
  console.log(failures.length ? `MINIGAME TEST FAILED (${failures.length}): ${failures.join('; ')}` : 'MINIGAME TEST PASSED');
  first.quit(); second.quit();
  setTimeout(() => process.exit(failures.length ? 1 : 0), 1000);
}).catch((error) => { console.log('MINIGAME TEST CRASHED', error); process.exit(2); });
setTimeout(() => { console.log('MINIGAME TEST TIMEOUT'); process.exit(3); }, 900000);
