// lol-be-api 부하 테스트 — 자립형 k6 스크립트. 모든 노브는 __ENV로 주입 (docker-compose.yml / run.sh 참고).
// 두 시나리오 동시 실행:
//   ws_idle — WS_CONNS개의 유휴 STOMP-over-WS 연결 유지 (평시 동시성 부하).
//   games   — 게임 생명주기 도착률 부하 (생성->입장->레디->시작->드래프트->PLAY).
// 다중(nginx 라운드로빈)에서는 한 게임의 플레이어가 서로 다른 인스턴스에 붙어 인메모리 상태가 갈리고,
// join_ok / ingame_action_ok가 떨어짐 — 이 테스트가 측정하는 상태 분리(consistency break).
import http from 'k6/http';
import ws from 'k6/ws';
import crypto from 'k6/crypto';
import encoding from 'k6/encoding';
import { check, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';
import exec from 'k6/execution';

// ---- 환경 노브 -------------------------------------------------------------
const TARGET = __ENV.TARGET || 'http://app1:8080';
const WS_TARGET = __ENV.WS_TARGET || 'ws://app1:8080/ws';
const SECRET = __ENV.JWT_SECRET_KEY || 'loadtest-secret-key-which-is-long-enough-0123456789';
const USER_COUNT = parseInt(__ENV.USER_COUNT || '5000', 10);
const WS_CONNS = parseInt(__ENV.WS_CONNS || '500', 10);
const GAME_RATE = parseInt(__ENV.GAME_RATE || '1', 10);
const GAME_PEAK_RATE = __ENV.GAME_PEAK_RATE ? parseInt(__ENV.GAME_PEAK_RATE, 10) : 0;
const RUN_DURATION = __ENV.RUN_DURATION || '5m';
const PLAY_WINDOW_S = parseInt(__ENV.PLAY_WINDOW_S || '25', 10);

// ---- 커스텀 메트릭 ---------------------------------------------------------
const wsConnected = new Counter('ws_connected');
const roomCreated = new Rate('room_created');
const joinOk = new Rate('join_ok');
const gameStarted = new Rate('game_started');
const ingameActionOk = new Rate('ingame_action_ok');
// PLAY 윈도우 동안 유지한 WS 구독으로 수신한 게임 토픽 브로드캐스트 + 이벤트 수.
const gameBroadcasts = new Counter('game_broadcasts');
// HTTP 결과 분류: 진짜 실패(404 상태분리 / 5xx 인프라) vs 예상된 4xx 비즈니스 거부.
// 보고 에러율 = (act_state_miss + act_infra_fail) / 전체; act_biz_reject는 실패 아님.
const actOk = new Counter('act_ok');                 // 200
const actStateMiss = new Counter('act_state_miss');  // 404 ROOM/GAME_NOT_FOUND (상태 분리)
const actInfra = new Counter('act_infra_fail');      // 5xx 또는 네트워크 오류(status 0)
const actBizReject = new Counter('act_biz_reject');  // 그 외 4xx (예상된 비즈니스 거부)

function record(r) {
  const s = r.status;
  if (s === 200) actOk.add(1);
  else if (s === 404) actStateMiss.add(1);
  else if (s === 0 || s >= 500) actInfra.add(1);
  else actBizReject.add(1);
}

// ---- 인라인 헬퍼 -----------------------------------------------------------
function b64url(input) {
  // ArrayBuffer|string -> base64url (패딩 없음)
  let b64;
  if (typeof input === 'string') {
    b64 = encoding.b64encode(input, 'std');
  } else {
    b64 = encoding.b64encode(input, 'std');
  }
  return b64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

// 유저 인덱스 i (1..N) -> seed_users.sql과 일치하는 결정적 UUID
function uuidForIndex(i) {
  const padded = String(i).padStart(12, '0');
  return '00000000-0000-4000-8000-' + padded;
}

// HS256 JWT, payload {sub, iat, exp}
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
  // 포함 범위 [lo, hi]
  return lo + Math.floor(Math.random() * (hi - lo + 1));
}

// 플레이어 수 2..6, 가중치 15/20/30/20/15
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

// 게임 이터레이션마다 겹치지 않는 유저 블록 — 고정 stride(최대 블록 크기)로 동시 진행 게임끼리
// 유저를 공유하지 않게 함(자초된 ALREADY_IN_ROOM / ALREADY_IN_GAME 방지).
// USER_COUNT는 블록이 게임 수명 내에 되돌아 겹치지 않을 만큼 커야 함.
function blockIndices(count) {
  const MAX_BLOCK = 6; // weightedP() 상한
  const base = (exec.scenario.iterationInTest * MAX_BLOCK) % USER_COUNT;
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

// ---- games 시나리오 stage --------------------------------------------------
function buildGameStages() {
  const stages = [
    { target: GAME_RATE, duration: '30s' }, // 0 -> GAME_RATE 램프
  ];
  if (GAME_PEAK_RATE > 0) {
    // 기준 유지 -> 피크로 급증 -> 피크 유지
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
  // 관찰 전용; 합격/불합격 게이트 없음. 단일 vs 다중 격차가 결론.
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
  } catch (e) { /* 비워둠 */ }

  let item = null;
  const itemRes = http.get(`${TARGET}/api/v1/catalog/items`, h);
  try {
    const items = JSON.parse(itemRes.body).data.items || [];
    // durationSec > 0 중 최저가 아이템
    const usable = items.filter((x) => x.durationSec > 0).sort((a, b) => a.price - b.price);
    if (usable.length > 0) item = usable[0].itemId;
    else if (items.length > 0) item = items.slice().sort((a, b) => a.price - b.price)[0].itemId;
  } catch (e) { /* null 유지 */ }

  let spell = null;
  const spellRes = http.get(`${TARGET}/api/v1/catalog/spells`, h);
  try {
    const spells = JSON.parse(spellRes.body).data.spells || [];
    const sorted = spells.slice().sort((a, b) => a.price - b.price);
    if (sorted.length > 0) spell = sorted[0].spellId;
  } catch (e) { /* null 유지 */ }

  return { algos, item, spell };
}

// ---- ws_idle 시나리오 ------------------------------------------------------
export function wsIdle() {
  const idx = randInt(1, USER_COUNT);
  const jwt = tokenForIndex(idx);
  const durationMs = parseDurationMs(RUN_DURATION);

  ws.connect(WS_TARGET, {}, function (socket) {
    socket.on('open', function () {
      wsConnected.add(1);
      // STOMP CONNECT (네이티브 Authorization 헤더, 인터셉터가 검증)
      const connectFrame =
        'CONNECT\naccept-version:1.2\nheart-beat:10000,10000\n' +
        'Authorization:Bearer ' + jwt + '\n\n\u0000';
      socket.send(connectFrame);
      // 로비 방목록 토픽 SUBSCRIBE
      const subFrame = 'SUBSCRIBE\nid:sub-0\ndestination:/topic/rooms/list\n\n\u0000';
      socket.send(subFrame);
    });

    socket.on('message', function (msg) {
      // 서버 하트비트는 홑 개행; 되돌려보내 연결 유지
      if (msg === '\n') socket.send('\n');
    });

    // 클라이언트 아웃바운드 하트비트 (10s)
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

// ---- games 시나리오 --------------------------------------------------------
export function games(data) {
  const P = weightedP();
  const idxs = blockIndices(P);
  const tokens = idxs.map((i) => tokenForIndex(i));
  const userIds = idxs.map((i) => uuidForIndex(i));
  const ranked = Math.random() < 0.7;
  const gameType = ranked ? 'RANKED' : 'NORMAL';

  // 호스트(player0)가 방 생성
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

  // 플레이어 1..P-1 입장; 200이 아니면(예: 다른 인스턴스의 ROOM_NOT_FOUND) 상태분리 신호로 기록
  for (let p = 1; p < P; p++) {
    const jr = http.post(`${TARGET}/api/v1/rooms/${roomId}/join`, null, authHeaders(tokens[p]));
    joinOk.add(jr.status === 200); record(jr);
  }

  // 전원 레디
  for (let p = 0; p < P; p++) {
    http.post(`${TARGET}/api/v1/rooms/${roomId}/ready?ready=true`, null, authHeaders(tokens[p]));
  }

  // 호스트가 시작 -> gameId
  const startRes = http.post(`${TARGET}/api/v1/rooms/${roomId}/start`, null, authHeaders(tokens[0]));
  const started = startRes.status === 200;
  gameStarted.add(started);
  if (!started) return;

  let gameId;
  try { gameId = JSON.parse(startRes.body).data; } catch (e) { return; }
  if (!gameId) return;

  // 스케줄러가 LOBBY->BAN->PICK->SHOP->PLAY 전이; 각 스테이지에서만 액션.
  // 다중에서는 폴링/액션이 이 게임을 갖지 않은 인스턴스로 갈 수 있음(GAME_NOT_FOUND) -> ingame_action_ok 하락.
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
    // PLAY: 산발적 아이템/스펠 사용 (NORMAL은 상점/인벤토리 없음)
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

// game이 target 스테이지에 도달할 때까지 폴링(true). 200이 아니거나(다중 상태분리) FINISHED거나 타임아웃 -> false.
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
  // 게임 상태에서 라이브 플레이어 목록(playerId) 조회. 다중에서 잘못 라우팅된 GET -> 빈 목록 -> use-item 스킵.
  let playerIds = [];
  const gsRes = http.get(`${TARGET}/api/v1/games/${gameId}`, authHeaders(tokens[0]));
  try { playerIds = (JSON.parse(gsRes.body).data.players || []).map((x) => x.playerId).filter(Boolean); } catch (e) { /* 빈 목록 */ }

  // 1) ~2-3 라운드에 걸친 산발적 아이템/스펠 사용
  const calls = randInt(2, 3);
  for (let c = 0; c < calls; c++) {
    jitterSleep(0.6);
    for (let p = 0; p < tokens.length; p++) {
      if (Math.random() < 0.5 && data.item != null && playerIds.length > 0) {
        // use-item은 다른 플레이어를 playerId로 대상 지정(서버가 자기 대상은 거부)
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

  // 2) PLAY 윈도우 남은 시간 동안 이 게임 토픽에 WS 구독 유지 — 서버의 주기적 상태
  //    브로드캐스트 + 게임 이벤트가 실제 구독자에게 전달되도록.
  const holdMs = Math.max(4000, PLAY_WINDOW_S * 1000 - calls * 1200);
  ws.connect(WS_TARGET, {}, function (socket) {
    socket.on('open', function () {
      socket.send(
        'CONNECT\naccept-version:1.2\nheart-beat:10000,10000\n' +
        'Authorization:Bearer ' + tokens[0] + '\n\n\u0000');
      socket.send('SUBSCRIBE\nid:g\ndestination:/topic/games/' + gameId + '\n\n\u0000');
      socket.send('SUBSCRIBE\nid:gs\ndestination:/topic/games/' + gameId + '/state\n\n\u0000');
    });
    socket.on('message', function (m) {
      if (m === '\n') socket.send('\n'); else gameBroadcasts.add(1);
    });
    socket.setInterval(function () { socket.send('\n'); }, 10000);
    socket.setTimeout(function () { socket.close(); }, holdMs);
  });
}
