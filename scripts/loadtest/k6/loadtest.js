// lol-be-api load test — ONE self-contained k6 script.
//
// Two scenarios (selected/sized via __ENV):
//   ws_idle  — hold WS_CONNS raw-STOMP-over-WS connections idle (the dominant
//              "connection/concurrency" load this service actually sees).
//   games    — ramping-arrival-rate of full game lifecycles (room create -> join
//              -> ready -> start -> RANKED draft -> sparse PLAY actions). On multi
//              (nginx round-robin) the same game's players land on different
//              instances whose in-memory state is split -> join_ok / ingame_action_ok
//              drop, which IS the consistency break we measure.
//
// All knobs come from __ENV (see docker-compose.yml k6 service / run.sh).
// No imports beyond k6 builtins.
import http from 'k6/http';
import ws from 'k6/ws';
import crypto from 'k6/crypto';
import encoding from 'k6/encoding';
import { check, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';
import exec from 'k6/execution';

// ---- env knobs -------------------------------------------------------------
const TARGET = __ENV.TARGET || 'http://app1:8080';
const WS_TARGET = __ENV.WS_TARGET || 'ws://app1:8080/ws';
const SECRET = __ENV.JWT_SECRET_KEY || 'loadtest-secret-key-which-is-long-enough-0123456789';
const USER_COUNT = parseInt(__ENV.USER_COUNT || '5000', 10);
const WS_CONNS = parseInt(__ENV.WS_CONNS || '500', 10);
const GAME_RATE = parseInt(__ENV.GAME_RATE || '1', 10);
const GAME_PEAK_RATE = __ENV.GAME_PEAK_RATE ? parseInt(__ENV.GAME_PEAK_RATE, 10) : 0;
const RUN_DURATION = __ENV.RUN_DURATION || '5m';
const PLAY_WINDOW_S = parseInt(__ENV.PLAY_WINDOW_S || '25', 10);

// ---- custom metrics --------------------------------------------------------
const wsConnected = new Counter('ws_connected');
const roomCreated = new Rate('room_created');
const joinOk = new Rate('join_ok');
const gameStarted = new Rate('game_started');
const ingameActionOk = new Rate('ingame_action_ok');
// Phase D: periodic public-state broadcast + game events received over a held WS sub.
const gameBroadcasts = new Counter('game_broadcasts');
// Categorized HTTP outcomes — separate REAL failures (state-split 404 / infra 5xx) from
// EXPECTED business rejections (other 4xx, e.g. duplicate submit). The error rate we report
// is (act_state_miss + act_infra_fail) / total; act_biz_reject is not a failure.
const actOk = new Counter('act_ok');                 // 200
const actStateMiss = new Counter('act_state_miss');  // 404 ROOM/GAME_NOT_FOUND = consistency break
const actInfra = new Counter('act_infra_fail');      // 5xx or network error (status 0)
const actBizReject = new Counter('act_biz_reject');  // other 4xx = expected business rejection

function record(r) {
  const s = r.status;
  if (s === 200) actOk.add(1);
  else if (s === 404) actStateMiss.add(1);
  else if (s === 0 || s >= 500) actInfra.add(1);
  else actBizReject.add(1);
}

// ---- inline helpers --------------------------------------------------------
function b64url(input) {
  // input: ArrayBuffer or string -> base64url (no padding)
  let b64;
  if (typeof input === 'string') {
    b64 = encoding.b64encode(input, 'std');
  } else {
    b64 = encoding.b64encode(input, 'std');
  }
  return b64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

// user index i (1..N) -> deterministic UUID matching seed_users.sql
function uuidForIndex(i) {
  const padded = String(i).padStart(12, '0');
  return '00000000-0000-4000-8000-' + padded;
}

// HS256 JWT: header {"alg":"HS256","typ":"JWT"}, payload {sub,iat,exp}
function token(sub) {
  const header = b64url('{"alg":"HS256","typ":"JWT"}');
  const now = Math.floor(Date.now() / 1000);
  const payload = b64url(JSON.stringify({ sub: sub, iat: now, exp: now + 3600 }));
  const signingInput = header + '.' + payload;
  const sig = crypto.hmac('sha256', SECRET, signingInput, 'base64rawurl');
  return signingInput + '.' + sig;
}

function tokenForIndex(i) {
  return token(uuidForIndex(i));
}

function randInt(lo, hi) {
  // inclusive [lo, hi]
  return lo + Math.floor(Math.random() * (hi - lo + 1));
}

// weighted player count 2..6 with weights 15/20/30/20/15
function weightedP() {
  const r = Math.random() * 100;
  if (r < 15) return 2;
  if (r < 35) return 3;
  if (r < 65) return 4;
  if (r < 85) return 5;
  return 6;
}

function distinctIndices(count) {
  const set = {};
  const out = [];
  while (out.length < count) {
    const i = randInt(1, USER_COUNT);
    if (!set[i]) { set[i] = true; out.push(i); }
  }
  return out;
}

// Disjoint user block per GLOBAL game iteration — guarantees no two concurrent games share a
// user, so ALREADY_IN_GAME/ALREADY_IN_ROOM are not self-inflicted by random reuse. With a large
// USER_COUNT (e.g. 30000) the block does not wrap back within a game's lifetime.
function blockIndices(count) {
  const base = (exec.scenario.iterationInTest * count) % USER_COUNT;
  const out = [];
  for (let k = 0; k < count; k++) out.push(((base + k) % USER_COUNT) + 1);
  return out;
}

function authHeaders(jwt) {
  return { headers: { Authorization: 'Bearer ' + jwt, 'Content-Type': 'application/json' } };
}

function jitterSleep(base) {
  sleep(base + Math.random() * base);
}

// ---- games scenario stages -------------------------------------------------
function buildGameStages() {
  const stages = [
    { target: GAME_RATE, duration: '30s' }, // ramp 0 -> GAME_RATE
  ];
  if (GAME_PEAK_RATE > 0) {
    // hold baseline, then spike to peak and hold
    stages.push({ target: GAME_RATE, duration: '60s' });
    stages.push({ target: GAME_PEAK_RATE, duration: '60s' });
    stages.push({ target: GAME_PEAK_RATE, duration: RUN_DURATION });
  } else {
    stages.push({ target: GAME_RATE, duration: RUN_DURATION });
  }
  return stages;
}

// ---- options ---------------------------------------------------------------
export const options = {
  setupTimeout: '120s',
  scenarios: {
    ws_idle: {
      executor: 'constant-vus',
      exec: 'wsIdle',
      vus: WS_CONNS,
      duration: RUN_DURATION,
    },
    games: {
      executor: 'ramping-arrival-rate',
      exec: 'games',
      startRate: 0,
      timeUnit: '1s',
      preAllocatedVUs: 200,
      maxVUs: 2000,
      stages: buildGameStages(),
    },
  },
  // Observed-only rates; no abort thresholds. The gap between single (~high)
  // and multi (~broken) is the finding, not a pass/fail gate.
  thresholds: {
    join_ok: ['rate>=0'],
    ingame_action_ok: ['rate>=0'],
  },
};

// ---- setup -----------------------------------------------------------------
export function setup() {
  const jwt = tokenForIndex(1);
  const h = authHeaders(jwt);

  const algos = [];
  const algoRes = http.get(`${TARGET}/api/v1/catalog/algorithms`, h);
  try {
    const items = JSON.parse(algoRes.body).data.algorithms || [];
    for (const it of items) algos.push(it.algorithmId);
  } catch (e) { /* leave empty */ }

  let item = null;
  const itemRes = http.get(`${TARGET}/api/v1/catalog/items`, h);
  try {
    const items = JSON.parse(itemRes.body).data.items || [];
    // cheapest item with durationSec > 0
    const usable = items.filter((x) => x.durationSec > 0).sort((a, b) => a.price - b.price);
    if (usable.length > 0) item = usable[0].itemId;
    else if (items.length > 0) item = items.slice().sort((a, b) => a.price - b.price)[0].itemId;
  } catch (e) { /* leave null */ }

  let spell = null;
  const spellRes = http.get(`${TARGET}/api/v1/catalog/spells`, h);
  try {
    const spells = JSON.parse(spellRes.body).data.spells || [];
    const sorted = spells.slice().sort((a, b) => a.price - b.price);
    if (sorted.length > 0) spell = sorted[0].spellId;
  } catch (e) { /* leave null */ }

  return { algos, item, spell };
}

// ---- ws_idle scenario ------------------------------------------------------
export function wsIdle() {
  const idx = randInt(1, USER_COUNT);
  const jwt = tokenForIndex(idx);
  const durationMs = parseDurationMs(RUN_DURATION);

  ws.connect(WS_TARGET, {}, function (socket) {
    socket.on('open', function () {
      wsConnected.add(1);
      // STOMP CONNECT (native Authorization header validated by interceptor)
      const connectFrame =
        'CONNECT\naccept-version:1.2\nheart-beat:10000,10000\n' +
        'Authorization:Bearer ' + jwt + '\n\n ';
      socket.send(connectFrame);
      // SUBSCRIBE to the lobby room-list topic
      const subFrame = 'SUBSCRIBE\nid:sub-0\ndestination:/topic/rooms/list\n\n ';
      socket.send(subFrame);
    });

    socket.on('message', function (msg) {
      // server heart-beat is a lone newline; echo a newline back to keep alive
      if (msg === '\n') socket.send('\n');
    });

    // app-side heartbeat tick (client outbound heart-beat = 10s)
    socket.setInterval(function () {
      socket.send('\n');
    }, 10000);

    socket.setTimeout(function () {
      socket.close();
    }, durationMs);
  });
}

function parseDurationMs(d) {
  const m = String(d).match(/^(\d+)([smh])$/);
  if (!m) return 300000;
  const n = parseInt(m[1], 10);
  if (m[2] === 's') return n * 1000;
  if (m[2] === 'm') return n * 60000;
  return n * 3600000;
}

// ---- games scenario --------------------------------------------------------
export function games(data) {
  const P = weightedP();
  const idxs = blockIndices(P);
  const tokens = idxs.map((i) => tokenForIndex(i));
  const userIds = idxs.map((i) => uuidForIndex(i));
  const ranked = Math.random() < 0.7;
  const gameType = ranked ? 'RANKED' : 'NORMAL';

  // host (player0) creates the room
  const roomName = `g${__VU}_${__ITER}`.slice(0, 30);
  const createRes = http.post(
    `${TARGET}/api/v1/rooms`,
    JSON.stringify({ roomName, gameType, language: 'JAVA', maxPlayers: P }),
    authHeaders(tokens[0])
  );
  const createdOk = createRes.status === 200 || createRes.status === 201;
  roomCreated.add(createdOk);
  check(createRes, { 'room created': () => createdOk });
  if (!createdOk) return;

  let roomId;
  try { roomId = JSON.parse(createRes.body).data.roomId; } catch (e) { return; }
  if (!roomId) return;

  // players 1..P-1 join. A join != 200 (e.g. ROOM_NOT_FOUND on another instance)
  // is the consistency break: record and continue.
  for (let p = 1; p < P; p++) {
    const jr = http.post(`${TARGET}/api/v1/rooms/${roomId}/join`, null, authHeaders(tokens[p]));
    joinOk.add(jr.status === 200); record(jr);
  }

  // all players ready
  for (let p = 0; p < P; p++) {
    http.post(`${TARGET}/api/v1/rooms/${roomId}/ready?ready=true`, null, authHeaders(tokens[p]));
  }

  // host starts -> gameId
  const startRes = http.post(`${TARGET}/api/v1/rooms/${roomId}/start`, null, authHeaders(tokens[0]));
  const started = startRes.status === 200;
  gameStarted.add(started);
  if (!started) return;

  let gameId;
  try { gameId = JSON.parse(startRes.body).data; } catch (e) { return; }
  if (!gameId) return;

  // The scheduler drives LOBBY -> BAN -> PICK -> SHOP -> PLAY; each action is valid
  // ONLY in its own stage, so we wait for the stage before acting. On multi the stage
  // poll / action may land on an instance that doesn't hold this game (GAME_NOT_FOUND)
  // -> recorded via ingame_action_ok: that gap is the consistency break.
  if (ranked) {
    if (waitStage(gameId, tokens[0], 'BAN', 15)) {
      for (let p = 0; p < tokens.length; p++) {
        const [banAlgo] = pickTwoAlgos(data.algos);
        if (banAlgo != null) {
          const r = http.post(`${TARGET}/api/v1/games/${gameId}/ban`,
            JSON.stringify({ algorithmId: banAlgo }), authHeaders(tokens[p]));
          ingameActionOk.add(r.status === 200); record(r); record(r);
        }
      }
    }
    if (waitStage(gameId, tokens[0], 'PICK', 15)) {
      for (let p = 0; p < tokens.length; p++) {
        const [, pickAlgo] = pickTwoAlgos(data.algos);
        if (pickAlgo != null) {
          const r = http.post(`${TARGET}/api/v1/games/${gameId}/pick`,
            JSON.stringify({ algorithmId: pickAlgo }), authHeaders(tokens[p]));
          ingameActionOk.add(r.status === 200); record(r); record(r);
        }
      }
    }
    if (waitStage(gameId, tokens[0], 'SHOP', 15)) {
      const body = { items: [], spells: [] };
      if (data.item != null) body.items.push({ itemId: data.item, quantity: 5 });
      if (data.spell != null) body.spells.push({ spellId: data.spell, quantity: 2 });
      if (body.items.length > 0 || body.spells.length > 0) {
        for (let p = 0; p < tokens.length; p++) {
          const r = http.post(`${TARGET}/api/v1/games/${gameId}/shop/purchase`,
            JSON.stringify(body), authHeaders(tokens[p]));
          ingameActionOk.add(r.status === 200); record(r); record(r);
        }
      }
    }
    // PLAY: sparse item/spell usage (NORMAL has no shop/inventory, so skipped there)
    if (waitStage(gameId, tokens[0], 'PLAY', 20)) {
      runPlayWindow(gameId, tokens, userIds, data);
    }
  }
}

function pickTwoAlgos(algos) {
  if (!algos || algos.length === 0) return [null, null];
  if (algos.length === 1) return [algos[0], algos[0]];
  const a = randInt(0, algos.length - 1);
  let b = randInt(0, algos.length - 1);
  while (b === a) b = randInt(0, algos.length - 1);
  return [algos[a], algos[b]];
}

// Poll the game until it reaches `target` stage. Returns true if reached.
// Non-200 (e.g. GAME_NOT_FOUND when the GET round-robins to an instance that does
// not hold this game), FINISHED, or timeout -> false. This is where the multi-instance
// in-memory split surfaces.
function waitStage(gameId, jwt, target, timeoutS) {
  for (let i = 0; i < timeoutS; i++) {
    const r = http.get(`${TARGET}/api/v1/games/${gameId}`, authHeaders(jwt));
    if (r.status !== 200) return false;
    let st;
    try { st = JSON.parse(r.body).data.stage; } catch (e) { return false; }
    if (st === target) return true;
    if (st === 'FINISHED') return false;
    sleep(1);
  }
  return false;
}

function runPlayWindow(gameId, tokens, userIds, data) {
  // Targeting is by playerId (room/game-scoped public id); userId is no longer exposed.
  // Resolve the live player list from game state. On multi-instance in-memory a GET that
  // round-robins to an instance not holding this game returns non-200 -> empty -> use-item
  // is skipped, which itself reflects the consistency break.
  let playerIds = [];
  const gsRes = http.get(`${TARGET}/api/v1/games/${gameId}`, authHeaders(tokens[0]));
  try { playerIds = (JSON.parse(gsRes.body).data.players || []).map((x) => x.playerId).filter(Boolean); } catch (e) { /* empty */ }

  // 1) sparse item/spell usage (HTTP) — a short burst of ~2-3 rounds.
  const calls = randInt(2, 3);
  for (let c = 0; c < calls; c++) {
    jitterSleep(0.6);
    for (let p = 0; p < tokens.length; p++) {
      if (Math.random() < 0.5 && data.item != null && playerIds.length > 0) {
        // use-item targets a player by playerId (server rejects self-target as a safety)
        const targetPid = playerIds[randInt(0, playerIds.length - 1)];
        const r = http.post(
          `${TARGET}/api/v1/games/${gameId}/use-item`,
          JSON.stringify({ itemId: data.item, targetPlayerId: targetPid }),
          authHeaders(tokens[p])
        );
        ingameActionOk.add(r.status === 200); record(r);
      } else if (data.spell != null) {
        const r = http.post(
          `${TARGET}/api/v1/games/${gameId}/use-spell`,
          JSON.stringify({ spellId: data.spell }),
          authHeaders(tokens[p])
        );
        ingameActionOk.add(r.status === 200); record(r);
      }
    }
  }

  // 2) hold a WS subscription to THIS game's topics for the rest of the PLAY window.
  //    This makes the server's periodic public-state broadcast (every 2s, Phase D) and
  //    game events actually fan out to a real subscriber — load that was missing before.
  //    (One subscriber per active game here; real fan-out is x participant-count.)
  const holdMs = Math.max(4000, PLAY_WINDOW_S * 1000 - calls * 1200);
  ws.connect(WS_TARGET, {}, function (socket) {
    socket.on('open', function () {
      socket.send(
        'CONNECT\naccept-version:1.2\nheart-beat:10000,10000\n' +
        'Authorization:Bearer ' + tokens[0] + '\n\n ');
      socket.send('SUBSCRIBE\nid:g\ndestination:/topic/games/' + gameId + '\n\n ');
      socket.send('SUBSCRIBE\nid:gs\ndestination:/topic/games/' + gameId + '/state\n\n ');
    });
    socket.on('message', function (m) {
      if (m === '\n') socket.send('\n'); else gameBroadcasts.add(1);
    });
    socket.setInterval(function () { socket.send('\n'); }, 10000);
    socket.setTimeout(function () { socket.close(); }, holdMs);
  });
}
