// Flame Chat Server - zero dependencies, needs only Node.js 16+.
// Run:  node server.js     (PORT env var optional, default 3000)
const http = require('http');
const PORT = process.env.PORT || 3000;
const NAME = /^[A-Za-z0-9_]{3,16}$/;

let nextId = 1;
const msgs = [];            // last 1000 messages
const seen = new Map();     // lowercase name -> { name, ts }
const lastSend = new Map(); // lowercase name -> ts

function reply(res, code, obj) {
  const b = typeof obj === 'string' ? obj : JSON.stringify(obj);
  res.writeHead(code, {
    'Content-Type': typeof obj === 'string' ? 'text/plain; charset=utf-8' : 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(b),
  });
  res.end(b);
}

function readJson(req, cb) {
  let d = '';
  req.on('data', (c) => { d += c; if (d.length > 4096) req.destroy(); });
  req.on('end', () => { try { cb(JSON.parse(d || '{}')); } catch (e) { cb(null); } });
}

function touch(name) { seen.set(name.toLowerCase(), { name, ts: Date.now() }); }

http.createServer((req, res) => {
  const u = new URL(req.url, 'http://x');

  if (req.method === 'GET' && u.pathname === '/') return reply(res, 200, 'Flame Chat Server is running.');

  if (req.method === 'GET' && u.pathname === '/poll') {
    const user = u.searchParams.get('user') || '';
    const since = parseInt(u.searchParams.get('since') || '0', 10) || 0;
    if (!NAME.test(user)) return reply(res, 400, { error: 'bad user' });
    touch(user);
    const lu = user.toLowerCase();
    const out = msgs.filter((m) => m.id > since &&
      (m.to === '' || m.to.toLowerCase() === lu || m.from.toLowerCase() === lu));
    const cutoff = Date.now() - 15000;
    const online = [];
    for (const v of seen.values()) if (v.ts > cutoff) online.push(v.name);
    return reply(res, 200, { last: nextId - 1, msgs: out, online });
  }

  if (req.method === 'POST' && u.pathname === '/send') {
    return readJson(req, (b) => {
      if (!b) return reply(res, 400, { error: 'bad json' });
      const from = String(b.from || ''), to = String(b.to || ''), text = String(b.text || '').trim();
      if (!NAME.test(from) || (to !== '' && !NAME.test(to)) || text.length < 1 || text.length > 300)
        return reply(res, 400, { error: 'invalid' });
      const now = Date.now(), lf = from.toLowerCase();
      if (now - (lastSend.get(lf) || 0) < 300) return reply(res, 429, { error: 'slow down' });
      lastSend.set(lf, now);
      touch(from);
      msgs.push({ id: nextId++, from, to, text, ts: now });
      if (msgs.length > 1000) msgs.splice(0, msgs.length - 1000);
      reply(res, 200, { ok: true });
    });
  }

  reply(res, 404, { error: 'not found' });
}).listen(PORT, () => console.log('Flame Chat Server listening on port ' + PORT));
