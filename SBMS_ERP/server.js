const http = require('http');
const https = require('https');
const fs = require('fs');
const path = require('path');
const { URL } = require('url');

const rootDir = __dirname;
const publicDir = path.join(rootDir, 'public');
const port = Number(process.env.PORT || 3000);

const backendBase = normalizeBaseUrl(
  process.env.SBMS_API_BASE_URL || 'http://localhost:8080'
);

const chatbotBase = normalizeBaseUrl(
  process.env.SBMS_CHATBOT_URL || `${backendBase}/api/chatbot`
);
const googleClientId = String(process.env.SBMS_GOOGLE_CLIENT_ID || '').trim();

const mimeTypes = {
  '.css': 'text/css; charset=utf-8',
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.ico': 'image/x-icon',
  '.txt': 'text/plain; charset=utf-8'
};

function normalizeBaseUrl(value) {
  return String(value || '').replace(/\/+$/, '');
}

function contentTypeFor(filePath) {
  return mimeTypes[path.extname(filePath).toLowerCase()] || 'application/octet-stream';
}

function send(res, statusCode, body, headers = {}) {
  res.writeHead(statusCode, {
    'Cache-Control': 'no-store',
    ...headers
  });
  res.end(body);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on('data', chunk => chunks.push(chunk));
    req.on('end', () => resolve(Buffer.concat(chunks)));
    req.on('error', reject);
  });
}


function readSessionToken(req) {
  const cookieHeader = req.headers.cookie || '';
  for (const part of cookieHeader.split(';')) {
    const [name, ...value] = part.trim().split('=');
    if (name === 'sbms_session') return value.join('=');
  }
  return null;
}

function sessionCookie(req, token, maxAge) {
  const forwardedProto = String(req.headers['x-forwarded-proto'] || '').split(',')[0].trim();
  const secure = req.socket.encrypted || forwardedProto === 'https';
  return `sbms_session=${token}; Path=/; Max-Age=${maxAge}; HttpOnly; SameSite=Strict${secure ? '; Secure' : ''}`;
}

function proxyRequest(req, res, targetBase) {
  const target = new URL(req.url, targetBase);
  const client = target.protocol === 'https:' ? https : http;

  const headers = { ...req.headers };
  delete headers.host;
  delete headers.connection;
  delete headers['content-length'];
  delete headers.cookie;
  delete headers.authorization;

  const token = readSessionToken(req);
  if (token) headers.authorization = `Bearer ${token}`;

  const authPath = new URL(req.url, 'http://localhost').pathname;
  const shouldSetSession = req.method === 'POST' &&
    ['/api/auth/login', '/api/auth/register', '/api/auth/google', '/api/subshops/login'].includes(authPath);
  const shouldReadSession = req.method === 'GET' && authPath === '/api/auth/session';

  const upstream = client.request(
    target,
    {
      method: req.method,
      headers
    },
    upstreamRes => {
      const responseHeaders = { ...upstreamRes.headers };
      delete responseHeaders['access-control-allow-origin'];
      delete responseHeaders['access-control-allow-credentials'];
      delete responseHeaders['access-control-allow-headers'];
      delete responseHeaders['access-control-allow-methods'];

      if (shouldReadSession || shouldSetSession) {
        const chunks = [];
        upstreamRes.on('data', chunk => chunks.push(chunk));
        upstreamRes.on('end', () => {
          const body = Buffer.concat(chunks);
          try {
            const payload = JSON.parse(body.toString('utf8'));
            if (shouldReadSession && token && upstreamRes.statusCode === 200 && payload.id) {
              const safeBody = Buffer.from(JSON.stringify(payload));
              responseHeaders['content-length'] = String(safeBody.length);
              delete responseHeaders['transfer-encoding'];
              res.writeHead(upstreamRes.statusCode || 200, responseHeaders);
              res.end(safeBody);
              return;
            }
            if (!shouldReadSession && typeof payload.accessToken === 'string' && payload.accessToken.length > 0) {
              responseHeaders['set-cookie'] = sessionCookie(req, payload.accessToken, 3600);
              delete payload.accessToken;
              const safeBody = Buffer.from(JSON.stringify(payload));
              responseHeaders['content-length'] = String(safeBody.length);
              delete responseHeaders['transfer-encoding'];
              res.writeHead(upstreamRes.statusCode || 502, responseHeaders);
              res.end(safeBody);
              return;
            }
          } catch {
            // Forward non-JSON error responses unchanged.
          }
          res.writeHead(upstreamRes.statusCode || 502, responseHeaders);
          res.end(body);
        });
        return;
      }

      res.writeHead(upstreamRes.statusCode || 502, responseHeaders);
      upstreamRes.pipe(res);
    }
  );

  upstream.on('error', error => {
    send(
      res,
      502,
      JSON.stringify({
        error: 'Upstream request failed',
        message: 'Could not reach the SBMS API'
      }),
      { 'Content-Type': 'application/json; charset=utf-8' }
    );
  });

  if (req.method === 'GET' || req.method === 'HEAD') {
    upstream.end();
    return;
  }

  req.pipe(upstream);
}

function serveFile(res, filePath) {
  fs.readFile(filePath, (error, data) => {
    if (error) {
      send(res, 404, 'Not found', { 'Content-Type': 'text/plain; charset=utf-8' });
      return;
    }

    send(res, 200, data, { 'Content-Type': contentTypeFor(filePath) });
  });
}

function handleRequest(req, res) {
  const requestUrl = new URL(req.url, `http://${req.headers.host || 'localhost'}`);

  if (req.method === 'OPTIONS') {
    send(res, 204, '');
    return;
  }

  if (requestUrl.pathname === '/api/auth/session' && req.method === 'GET') {
    proxyRequest(req, res, backendBase);
    return;
  }

  if (requestUrl.pathname === '/api/logout' && req.method === 'POST') {
    const forwardedProto = String(req.headers['x-forwarded-proto'] || '').split(',')[0].trim();
    const secure = req.socket.encrypted || forwardedProto === 'https';
    send(res, 204, '', {
      'Set-Cookie': `sbms_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict${secure ? '; Secure' : ''}`
    });
    return;
  }

  if (requestUrl.pathname === '/api/config') {
    send(
      res,
      200,
      JSON.stringify({
        backendBase,
        chatbotBase,
        googleClientId
      }),
      { 'Content-Type': 'application/json; charset=utf-8' }
    );
    return;
  }

  if (requestUrl.pathname.startsWith('/api/chatbot/')) {
    proxyRequest(req, res, chatbotBase);
    return;
  }

  if (requestUrl.pathname.startsWith('/api/')) {
    proxyRequest(req, res, backendBase);
    return;
  }

  const safePath = path.normalize(decodeURIComponent(requestUrl.pathname)).replace(/^([.]{2}[\/\\])+/, '');
  const publicPath = safePath === '/' ? 'index.html' : safePath.replace(/^\//, '');
  const filePath = path.join(publicDir, publicPath);

  if (fs.existsSync(filePath) && fs.statSync(filePath).isFile()) {
    serveFile(res, filePath);
    return;
  }

  serveFile(res, path.join(publicDir, 'index.html'));
}

const server = http.createServer(handleRequest);

server.listen(port, () => {
  console.log(`SBMS ERP running on http://localhost:${port}`);
  console.log(`Backend proxy: ${backendBase}`);
  console.log(`Chatbot proxy: ${chatbotBase}`);
});
