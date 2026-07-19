import http from 'k6/http';
import ws from 'k6/ws';
import crypto from 'k6/crypto';
import encoding from 'k6/encoding';
import { Counter, Rate } from 'k6/metrics';

const TARGET = __ENV.TARGET || 'http://app1:8080';
const WS_TARGET = __ENV.WS_TARGET || 'ws://app1:8080/ws';
const SECRET = __ENV.JWT_SECRET_KEY || 'loadtest-secret-key-which-is-long-enough-0123456789';
const USER_COUNT = parseInt(__ENV.USER_COUNT || '30000', 10);
const USERS = parseInt(__ENV.USERS || '300', 10);
const PLAY_RATIO = parseFloat(__ENV.PLAY_RATIO || '0.5');
const RUN_DURATION = __ENV.RUN_DURATION || '3m';
const GAME_SIZE = parseInt(__ENV.GAME_SIZE || '6', 10);
const START_WAIT_MS = parseInt(__ENV.START_WAIT_MS || '15000', 10);
const STAGGER_SLOTS = parseInt(__ENV.STAGGER_SLOTS || '45', 10);

const NUL = String.fromCharCode(0);

const wsConnected = new Counter('ws_connected');
const lobbyBroadcasts = new Counter('lobby_broadcasts');
const roomCreated = new Rate('room_created');
const joinOk = new Rate('join_ok');
const gameStarted = new Rate('game_started');
const ingameActionOk = new Rate('ingame_action_ok');
const gameBroadcasts = new Counter('game_broadcasts');
const actOk = new Counter('act_ok');
const actStateMiss = new Counter('act_state_miss');
const actInfra = new Counter('act_infra_fail');
const actBizReject = new Counter('act_biz_reject');

function record(r) {
  const s = r.status;
  if (s >= 200 && s < 300) actOk.add(1);
  else if (s === 404) actStateMiss.add(1);
  else if (s === 0 || s >= 500) actInfra.add(1);
  else actBizReject.add(1);
}

function b64url(s) {
  return encoding.b64encode(s, 'std').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
function uuidForIndex(i) {
  return '00000000-0000-4000-8000-' + String(i).padStart(12, '0');
}
function tokenForIndex(i) {
  const header = b64url('{"alg":"HS256","typ":"JWT"}');
  const now = Math.floor(Date.now() / 1000);
  const payload = b64url(JSON.stringify({ sub: uuidForIndex(i), iat: now, exp: now + 7200 }));
  const si = header + '.' + payload;
  return si + '.' + crypto.hmac('sha256', SECRET, si, 'base64rawurl');
}
function randInt(lo, hi) { return lo + Math.floor(Math.random() * (hi - lo + 1)); }
function authHeaders(jwt) { return { headers: { Authorization: 'Bearer ' + jwt, 'Content-Type': 'application/json' } }; }
function parseDurationMs(d) {
  const m = String(d).match(/^(\d+)([smh])$/);
  if (!m) return 180000;
  const n = parseInt(m[1], 10);
  return m[2] === 's' ? n * 1000 : m[2] === 'm' ? n * 60000 : n * 3600000;
}

function stompConnect(socket, jwt) {
  socket.send('CONNECT\naccept-version:1.2\nheart-beat:10000,10000\nAuthorization:Bearer ' + jwt + '\n\n' + NUL);
}
function subscribe(socket, id, dest) {
  socket.send('SUBSCRIBE\nid:' + id + '\ndestination:' + dest + '\n\n' + NUL);
}
function unsubscribe(socket, id) {
  socket.send('UNSUBSCRIBE\nid:' + id + '\n\n' + NUL);
}
function parseFrame(m) {
  const sep = m.indexOf('\n\n');
  if (sep < 0) return null;
  const lines = m.slice(0, sep).split('\n');
  const headers = {};
  for (let i = 1; i < lines.length; i++) {
    const c = lines[i].indexOf(':');
    if (c > 0) headers[lines[i].slice(0, c)] = lines[i].slice(c + 1);
  }
  return { command: lines[0], dest: headers.destination, body: m.slice(sep + 2).replace(/ $/, '') };
}

export const options = {
  setupTimeout: '120s',
  scenarios: {
    users: {
      executor: 'ramping-vus',
      exec: 'user',
      startVUs: 0,
      stages: [
        { target: USERS, duration: '30s' },
        { target: USERS, duration: RUN_DURATION },
        { target: 0, duration: '10s' },
      ],
      gracefulRampDown: '10s',
    },
  },
  thresholds: { join_ok: ['rate>=0'], ingame_action_ok: ['rate>=0'] },
};

export function setup() {
  const h = authHeaders(tokenForIndex(1));
  const algos = [];
  let item = null, spell = null;
  try {
    const items = JSON.parse(http.get(`${TARGET}/api/v1/catalog/algorithms`, h).body).data.algorithms || [];
    for (const it of items) algos.push(it.algorithmId);
  } catch (e) {}
  try {
    const items = (JSON.parse(http.get(`${TARGET}/api/v1/catalog/items`, h).body).data.items || [])
      .filter((x) => x.durationSec > 0).sort((a, b) => a.price - b.price);
    if (items.length > 0) item = items[0].itemId;
  } catch (e) {}
  try {
    const spells = (JSON.parse(http.get(`${TARGET}/api/v1/catalog/spells`, h).body).data.spells || [])
      .sort((a, b) => a.price - b.price);
    if (spells.length > 0) spell = spells[0].spellId;
  } catch (e) {}
  return { algos, item, spell };
}

export function user(data) {
  const uidx = ((__VU - 1) % USER_COUNT) + 1;
  const jwt = tokenForIndex(uidx);
  const h = authHeaders(jwt);
  const durationMs = parseDurationMs(RUN_DURATION) + 60000;
  const endAt = Date.now() + durationMs;

  const idleCount = Math.round(USERS * (1 - PLAY_RATIO));
  const totalPlayers = USERS - idleCount;
  const isIdle = __VU <= idleCount;
  const pIndex = __VU - idleCount - 1;
  const groupId = isIdle ? -1 : Math.floor(pIndex / GAME_SIZE);
  const isHost = !isIdle && pIndex % GAME_SIZE === 0;
  const groupExpected = isIdle ? 0 : Math.min(GAME_SIZE, totalPlayers - groupId * GAME_SIZE);
  const isPlayer = !isIdle && groupExpected >= 2;
  const roomName = 'g' + groupId;
  const startDelayMs = isPlayer ? (groupId % STAGGER_SLOTS) * 1000 + (isHost ? 0 : 1500) : 0;
  const discoverSize = Math.min(Math.ceil(totalPlayers / GAME_SIZE) + 20, 500);

  ws.connect(WS_TARGET, {}, function (socket) {
    const ctx = { phase: isHost ? 'create' : 'seek', roomId: null, gameId: null, roomAt: 0, joined: 0, startTries: 0, actedStage: '', boughtItem: false, boughtSpell: false, nextActAt: 0, endAt };
    let gameSubscribed = false;

    function subGame(gid) {
      if (gameSubscribed) return;
      gameSubscribed = true;
      subscribe(socket, 'game', '/topic/games/' + gid);
      subscribe(socket, 'gamestate', '/topic/games/' + gid + '/state');
    }
    function enterRoom(rid) {
      ctx.roomId = rid; ctx.roomAt = Date.now();
      subscribe(socket, 'rlobby', '/topic/rooms/' + rid + '/lobby');
      http.post(`${TARGET}/api/v1/rooms/${rid}/ready?ready=true`, null, h);
    }
    function resetCycle() {
      if (ctx.roomId) http.post(`${TARGET}/api/v1/rooms/${ctx.roomId}/leave`, null, h);
      unsubscribe(socket, 'rlobby'); unsubscribe(socket, 'game'); unsubscribe(socket, 'gamestate');
      ctx.roomId = null; ctx.gameId = null; ctx.joined = 0; ctx.startTries = 0; ctx.actedStage = ''; ctx.boughtItem = false; ctx.boughtSpell = false; gameSubscribed = false;
      ctx.phase = isHost ? 'create' : 'seek';
      ctx.nextActAt = Date.now() + randInt(3000, 6000);
    }

    socket.on('open', function () {
      wsConnected.add(1);
      stompConnect(socket, jwt);
    });

    socket.on('message', function (m) {
      if (m === '\n') { socket.send('\n'); return; }
      const f = parseFrame(m);
      if (!f) return;
      if (f.command === 'CONNECTED') {
        if (isIdle) subscribe(socket, 'lobby', '/topic/rooms/list');
        if (isPlayer) {
          ctx.nextActAt = Date.now() + startDelayMs;
          socket.setInterval(function () { tick(); }, 1000);
        }
        return;
      }
      if (f.command !== 'MESSAGE' || !f.dest) return;
      if (f.dest === '/topic/rooms/list') { lobbyBroadcasts.add(1); return; }
      if (f.dest.indexOf('/topic/games/') === 0) { gameBroadcasts.add(1); return; }
      if (!ctx.roomId || f.dest !== '/topic/rooms/' + ctx.roomId + '/lobby') return;
      let env;
      try { env = JSON.parse(f.body); } catch (e) { return; }
      if (env.type === 'ROOM_PLAYER_JOINED' && isHost && ctx.phase === 'hosting') { ctx.joined++; return; }
      if (env.type === 'ROOM_GAME_STARTED' && env.data && env.data.gameId && ctx.phase === 'waiting_start') {
        ctx.gameId = env.data.gameId; ctx.phase = 'ingame'; subGame(ctx.gameId);
      }
    });

    socket.setInterval(function () { socket.send('\n'); }, 10000);
    socket.setTimeout(function () { socket.close(); }, durationMs);

    function tick() {
      const now = Date.now();
      if (now > ctx.endAt - 8000) return;
      if (now < ctx.nextActAt) return;
      if (ctx.phase === 'create') hostCreate(now);
      else if (ctx.phase === 'hosting') hostStart(now);
      else if (ctx.phase === 'seek') joinerSeek(now);
      else if (ctx.phase === 'waiting_start') { if (now - ctx.roomAt > 25000) resetCycle(); }
      else if (ctx.phase === 'ingame') ingameAct();
    }

    function hostCreate(now) {
      const cr = http.post(`${TARGET}/api/v1/rooms`,
        JSON.stringify({ roomName: roomName, gameType: 'RANKED', language: 'JAVA', maxPlayers: GAME_SIZE }), h);
      roomCreated.add(cr.status === 200 || cr.status === 201); record(cr);
      let rid = null;
      try { rid = JSON.parse(cr.body).data.roomId; } catch (e) {}
      if (rid) {
        enterRoom(rid); ctx.joined = 1; ctx.startTries = 0; ctx.phase = 'hosting';
      } else {
        ctx.nextActAt = now + randInt(2000, 4000);
      }
    }

    function hostStart(now) {
      if (ctx.joined < groupExpected && now - ctx.roomAt < START_WAIT_MS) return;
      const sr = http.post(`${TARGET}/api/v1/rooms/${ctx.roomId}/start`, null, h);
      ctx.startTries++;
      if (sr.status === 200) {
        gameStarted.add(true);
        let gid = null;
        try { gid = JSON.parse(sr.body).data; } catch (e) {}
        if (gid) { ctx.gameId = gid; ctx.phase = 'ingame'; subGame(gid); } else resetCycle();
      } else if (ctx.startTries >= 6) {
        gameStarted.add(false); resetCycle();
      } else {
        ctx.nextActAt = now + 1000;
      }
    }

    function joinerSeek(now) {
      const lr = http.get(`${TARGET}/api/v1/rooms?size=${discoverSize}`, h);
      let rooms = [];
      try { rooms = JSON.parse(lr.body).data.rooms || []; } catch (e) {}
      let target = null;
      for (let i = 0; i < rooms.length; i++) {
        const r = rooms[i];
        if (r.roomName === roomName && r.joinable && r.currentPlayers < r.maxPlayers) { target = r; break; }
      }
      if (!target) { ctx.nextActAt = now + randInt(1500, 2500); return; }
      const jr = http.post(`${TARGET}/api/v1/rooms/${target.roomId}/join`, null, h);
      joinOk.add(jr.status === 200); record(jr);
      if (jr.status === 200) {
        enterRoom(target.roomId); ctx.phase = 'waiting_start';
      } else {
        ctx.nextActAt = now + randInt(2000, 4000);
      }
    }

    function ingameAct() {
      const gr = http.get(`${TARGET}/api/v1/games/${ctx.gameId}`, h);
      if (gr.status !== 200) { resetCycle(); return; }
      let stage = '', players = [], remainingMs = 0;
      try {
        const d = JSON.parse(gr.body).data;
        stage = d.stage; remainingMs = d.remainingMs || 0;
        players = (d.players || []).map((x) => x.playerId).filter(Boolean);
      } catch (e) {}
      if (stage === 'FINISHED') { resetCycle(); return; }
      if (stage === ctx.actedStage) return;
      if (remainingMs > 0 && remainingMs < 2500) return;
      ctx.actedStage = stage;
      if (stage === 'BAN' && data.algos.length > 0) {
        const r = http.post(`${TARGET}/api/v1/games/${ctx.gameId}/ban`, JSON.stringify({ algorithmId: data.algos[randInt(0, data.algos.length - 1)] }), h);
        ingameActionOk.add(r.status === 200); record(r);
      } else if (stage === 'PICK' && data.algos.length > 0) {
        const r = http.post(`${TARGET}/api/v1/games/${ctx.gameId}/pick`, JSON.stringify({ algorithmId: data.algos[randInt(0, data.algos.length - 1)] }), h);
        ingameActionOk.add(r.status === 200); record(r);
      } else if (stage === 'SHOP') {
        const body = { items: [], spells: [] };
        if (data.item) body.items.push({ itemId: data.item, quantity: 5 });
        if (data.spell) body.spells.push({ spellId: data.spell, quantity: 2 });
        const r = http.post(`${TARGET}/api/v1/games/${ctx.gameId}/shop/purchase`, JSON.stringify(body), h);
        ingameActionOk.add(r.status === 200); record(r);
        if (r.status === 200) { ctx.boughtItem = !!data.item; ctx.boughtSpell = !!data.spell; }
      } else if (stage === 'PLAY') {
        if (ctx.boughtItem && players.length > 1) {
          const r = http.post(`${TARGET}/api/v1/games/${ctx.gameId}/use-item`, JSON.stringify({ itemId: data.item, targetPlayerId: players[randInt(0, players.length - 1)] }), h);
          ingameActionOk.add(r.status === 200); record(r);
        }
        if (ctx.boughtSpell) {
          const r = http.post(`${TARGET}/api/v1/games/${ctx.gameId}/use-spell`, JSON.stringify({ spellId: data.spell }), h);
          ingameActionOk.add(r.status === 200); record(r);
        }
      }
    }
  });
}
