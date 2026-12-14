'use strict';

// OfliSentil sunucusu - hesap + arkadaş sistemi.
// Sadece Node.js'in kendi modüllerini kullanır, "npm install" gerekmez.
//
// Çalıştırma:  node index.js     (varsayılan port: 3000)
//
// Her oyuncu:
//   - name  : oyunda görünen ad (örnek: Mert)
//   - tag   : 4 haneli sayı (örnek: 1234)  -> tam kimlik "Mert#1234"
//   - token : sadece oyuncunun cihazında duran gizli anahtar
// Sunucu token'ın kendisini değil, SHA-256 özetini saklar.

const http = require('node:http');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');

const PORT = Number(process.env.PORT) || 3000;
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, 'data');
const USERS_FILE = path.join(DATA_DIR, 'users.json');
const TRUST_PROXY = process.env.TRUST_PROXY === '1';

const NAME_RE = /^[A-Za-z0-9_]{3,16}$/;
const HANDLE_RE = /^([A-Za-z0-9_]{3,16})#(\d{4})$/;
const MAX_BODY_BYTES = 4096;
const REGISTER_LIMIT = 10; // aynı IP'den saatte en fazla kayıt
const REGISTER_WINDOW_MS = 60 * 60 * 1000;
const ONLINE_MS = 90 * 1000; // son 90 saniyede görüldüyse online
const MAX_FRIENDS = 200;
const MAX_OUTGOING = 50;
const MAX_INCOMING = 100;
const MESSAGE_VALUES = ['friends', 'everyone', 'nobody']; // kim mesaj atabilir
const INVITE_VALUES = ['friends', 'nobody']; // kim davet edebilir

// ---------- Depolama (basit JSON dosyası) ----------

/**
 * anahtar: "mert#1234" (küçük harf) ->
 *   { name, tag, tokenHash, searchable, createdAt, friends[], incoming[], outgoing[] }
 */
let users = {};
/** tokenHash -> kullanıcı anahtarı */
const tokenIndex = new Map();
/** kullanıcı anahtarı -> son görülme (ms). Bellekte tutulur, dosyaya yazılmaz. */
const lastSeen = new Map();

function ensureSocialFields(user) {
  user.friends = user.friends || [];
  user.incoming = user.incoming || [];
  user.outgoing = user.outgoing || [];
  user.messages = user.messages || 'friends';
  user.invites = user.invites || 'friends';
}

function loadUsers() {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  if (!fs.existsSync(USERS_FILE)) return;
  users = JSON.parse(fs.readFileSync(USERS_FILE, 'utf8'));
  for (const [key, user] of Object.entries(users)) {
    ensureSocialFields(user);
    tokenIndex.set(user.tokenHash, key);
  }
}

function saveUsers() {
  const tmp = USERS_FILE + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(users));
  fs.renameSync(tmp, USERS_FILE); // yarım yazılmış dosya kalmasın
}

// ---------- Yardımcılar ----------

function sha256(text) {
  return crypto.createHash('sha256').update(text).digest('hex');
}

function userKey(name, tag) {
  return `${name.toLowerCase()}#${tag}`;
}

/** "Mert#1234" yazısını kullanıcı anahtarına çevirir, biçim yanlışsa null döner. */
function parseHandle(text) {
  const match = HANDLE_RE.exec(typeof text === 'string' ? text.trim() : '');
  return match ? userKey(match[1], match[2]) : null;
}

/** Aynı ada sahip başka kimsede olmayan 4 haneli bir sayı üretir. */
function allocateTag(name) {
  for (let i = 0; i < 50; i++) {
    const tag = String(crypto.randomInt(1, 10000)).padStart(4, '0');
    if (!users[userKey(name, tag)]) return tag;
  }
  for (let n = 1; n < 10000; n++) {
    const tag = String(n).padStart(4, '0');
    if (!users[userKey(name, tag)]) return tag;
  }
  return null; // bu ad için 9999 kişi dolmuş
}

function publicProfile(user) {
  return {
    name: user.name,
    tag: user.tag,
    handle: `${user.name}#${user.tag}`,
    searchable: user.searchable,
    messages: user.messages || 'friends',
    invites: user.invites || 'friends',
  };
}

function isOnline(key) {
  return Date.now() - (lastSeen.get(key) || 0) < ONLINE_MS;
}

function describe(key) {
  const user = users[key];
  return {
    name: user.name,
    tag: user.tag,
    handle: `${user.name}#${user.tag}`,
    online: isOnline(key),
  };
}

function friendsView(key) {
  const me = users[key];
  const list = (keys) =>
    keys
      .filter((k) => users[k])
      .map(describe)
      .sort((a, b) => a.name.localeCompare(b.name));
  return {
    friends: list(me.friends),
    incoming: list(me.incoming),
    outgoing: list(me.outgoing),
  };
}

function pull(array, value) {
  const index = array.indexOf(value);
  if (index >= 0) array.splice(index, 1);
}

function pushUnique(array, value) {
  if (!array.includes(value)) array.push(value);
}

function sendJson(res, status, body) {
  const data = JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(data),
  });
  res.end(data);
}

function fail(status, message) {
  return Object.assign(new Error(message), { status });
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) {
        reject(fail(413, 'İstek çok büyük.'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      if (chunks.length === 0) return resolve({});
      try {
        resolve(JSON.parse(Buffer.concat(chunks).toString('utf8')));
      } catch {
        reject(fail(400, 'Geçersiz JSON.'));
      }
    });
    req.on('error', reject);
  });
}

/** Token'ı doğrular; geçerliyse kullanıcıyı "online" olarak işaretler. */
function authenticate(req) {
  const header = req.headers['authorization'] || '';
  const match = /^Bearer ([0-9a-f]{64})$/.exec(header);
  if (!match) return null;
  const key = tokenIndex.get(sha256(match[1]));
  if (!key) return null;
  lastSeen.set(key, Date.now());
  return { key, user: users[key] };
}

function requireAuth(req) {
  const auth = authenticate(req);
  if (!auth) throw fail(401, 'Geçersiz token.');
  if (!allow(`user:${auth.key}`, 120, 60 * 1000)) {
    throw fail(429, 'Çok hızlı gidiyorsun, biraz bekle.');
  }
  return auth;
}

// Basit hız sınırı: "kova" başına pencere içinde en fazla `limit` istek.
const buckets = new Map();

function allow(bucket, limit, windowMs) {
  const now = Date.now();
  const entry = buckets.get(bucket);
  if (!entry || entry.resetAt < now) {
    buckets.set(bucket, { count: 1, resetAt: now + windowMs });
    return true;
  }
  entry.count += 1;
  return entry.count <= limit;
}

setInterval(() => {
  const now = Date.now();
  for (const [bucket, entry] of buckets) {
    if (entry.resetAt < now) buckets.delete(bucket);
  }
}, 10 * 60 * 1000).unref();

function clientIp(req) {
  if (TRUST_PROXY) {
    const forwarded = req.headers['x-forwarded-for'];
    if (forwarded) return String(forwarded).split(',')[0].trim();
  }
  return req.socket.remoteAddress || 'unknown';
}

// ---------- Rotalar ----------

async function handle(req, res) {
  const url = new URL(req.url, 'http://localhost');
  const route = `${req.method} ${url.pathname}`;

  if (route === 'GET /health') {
    return sendJson(res, 200, { ok: true });
  }

  if (route === 'POST /register') {
    if (!allow(`reg:${clientIp(req)}`, REGISTER_LIMIT, REGISTER_WINDOW_MS)) {
      return sendJson(res, 429, { error: 'Çok fazla kayıt denemesi, sonra tekrar dene.' });
    }
    const body = await readJsonBody(req);
    const name = typeof body.name === 'string' ? body.name.trim() : '';
    if (!NAME_RE.test(name)) {
      return sendJson(res, 400, {
        error: 'Ad 3-16 karakter olmalı (harf, rakam, alt çizgi).',
      });
    }
    const tag = allocateTag(name);
    if (!tag) {
      return sendJson(res, 409, { error: 'Bu ad için boş numara kalmadı.' });
    }
    const token = crypto.randomBytes(32).toString('hex');
    const user = {
      name,
      tag,
      tokenHash: sha256(token),
      searchable: true,
      messages: 'friends',
      invites: 'friends',
      createdAt: Date.now(),
      friends: [],
      incoming: [],
      outgoing: [],
    };
    const key = userKey(name, tag);
    users[key] = user;
    tokenIndex.set(user.tokenHash, key);
    lastSeen.set(key, Date.now());
    saveUsers();
    // Token sadece bu cevapta bir kez gönderilir.
    return sendJson(res, 201, { ...publicProfile(user), token });
  }

  if (route === 'GET /me') {
    const { user } = requireAuth(req);
    return sendJson(res, 200, publicProfile(user));
  }

  if (route === 'POST /settings') {
    const { user } = requireAuth(req);
    const body = await readJsonBody(req);
    const has = (key) => Object.prototype.hasOwnProperty.call(body, key);
    if (!has('searchable') && !has('messages') && !has('invites')) {
      throw fail(400, 'Değiştirilecek bir ayar yok.');
    }
    if (has('searchable') && typeof body.searchable !== 'boolean') {
      throw fail(400, '"searchable" true ya da false olmalı.');
    }
    if (has('messages') && !MESSAGE_VALUES.includes(body.messages)) {
      throw fail(400, 'Geçersiz mesaj ayarı.');
    }
    if (has('invites') && !INVITE_VALUES.includes(body.invites)) {
      throw fail(400, 'Geçersiz davet ayarı.');
    }
    if (has('searchable')) user.searchable = body.searchable;
    if (has('messages')) user.messages = body.messages;
    if (has('invites')) user.invites = body.invites;
    saveUsers();
    return sendJson(res, 200, publicProfile(user));
  }

  // --- Arkadaşlar ---

  if (route === 'GET /friends') {
    const { key } = requireAuth(req);
    return sendJson(res, 200, friendsView(key));
  }

  if (route === 'POST /friends/request') {
    const { key, user: me } = requireAuth(req);
    const body = await readJsonBody(req);
    const targetKey = parseHandle(body.handle);
    if (!targetKey) throw fail(400, 'Şu biçimde yaz: Ad#1234');
    const target = users[targetKey];
    if (!target) throw fail(404, 'Böyle bir kullanıcı bulunamadı.');
    if (targetKey === key) throw fail(400, 'Kendini ekleyemezsin.');
    if (me.friends.includes(targetKey)) throw fail(409, 'Zaten arkadaşsınız.');
    if (me.outgoing.includes(targetKey)) throw fail(409, 'İstek zaten gönderildi.');

    if (me.incoming.includes(targetKey)) {
      // Karşı taraf zaten sana istek atmış: direkt arkadaş ol.
      if (me.friends.length >= MAX_FRIENDS || target.friends.length >= MAX_FRIENDS) {
        throw fail(409, 'Arkadaş listesi dolu.');
      }
      pull(me.incoming, targetKey);
      pull(target.outgoing, key);
      pushUnique(me.friends, targetKey);
      pushUnique(target.friends, key);
    } else {
      if (me.outgoing.length >= MAX_OUTGOING) {
        throw fail(429, 'Çok fazla bekleyen isteğin var.');
      }
      if (target.incoming.length >= MAX_INCOMING) {
        throw fail(429, 'Bu kullanıcının istek kutusu dolu.');
      }
      pushUnique(me.outgoing, targetKey);
      pushUnique(target.incoming, key);
    }
    saveUsers();
    return sendJson(res, 200, friendsView(key));
  }

  if (route === 'POST /friends/accept') {
    const { key, user: me } = requireAuth(req);
    const body = await readJsonBody(req);
    const targetKey = parseHandle(body.handle);
    if (!targetKey || !me.incoming.includes(targetKey)) {
      throw fail(404, 'Bu kişiden bir istek yok.');
    }
    const target = users[targetKey];
    if (!target) throw fail(404, 'Böyle bir kullanıcı bulunamadı.');
    if (me.friends.length >= MAX_FRIENDS || target.friends.length >= MAX_FRIENDS) {
      throw fail(409, 'Arkadaş listesi dolu.');
    }
    pull(me.incoming, targetKey);
    pull(target.outgoing, key);
    pushUnique(me.friends, targetKey);
    pushUnique(target.friends, key);
    saveUsers();
    return sendJson(res, 200, friendsView(key));
  }

  // Arkadaşlıktan çıkar, gelen isteği reddet ya da gönderdiğin isteği iptal et.
  if (route === 'POST /friends/remove') {
    const { key, user: me } = requireAuth(req);
    const body = await readJsonBody(req);
    const targetKey = parseHandle(body.handle);
    const target = targetKey && users[targetKey];
    if (!target) throw fail(404, 'Böyle bir kullanıcı bulunamadı.');
    pull(me.friends, targetKey);
    pull(me.incoming, targetKey);
    pull(me.outgoing, targetKey);
    pull(target.friends, key);
    pull(target.incoming, key);
    pull(target.outgoing, key);
    saveUsers();
    return sendJson(res, 200, friendsView(key));
  }

  return sendJson(res, 404, { error: 'Bulunamadı.' });
}

loadUsers();

http
  .createServer((req, res) => {
    handle(req, res).catch((err) => {
      const status = err.status || 500;
      if (status === 500) console.error(err);
      if (!res.headersSent) {
        sendJson(res, status, { error: status === 500 ? 'Sunucu hatası.' : err.message });
      }
    });
  })
  .listen(PORT, () => {
    console.log(`OfliSentil sunucusu çalışıyor: http://localhost:${PORT}`);
  });
