import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const scriptDir = path.dirname(fileURLToPath(import.meta.url))
const distDir = path.resolve(scriptDir, '..', 'dist')
const webPort = Number(process.env.TASKFLOW_WEB_PORT || 4173)
const backendPort = Number(process.env.TASKFLOW_BACKEND_PORT || 8080)

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.map': 'application/json; charset=utf-8',
}

if (!fs.existsSync(path.join(distDir, 'index.html'))) {
  console.error('Frontend build not found. Run: npm run build')
  process.exit(1)
}

function proxyApi(request, response) {
  const headers = { ...request.headers, host: `127.0.0.1:${backendPort}` }
  // The browser sends an Origin for this local port, while Spring CORS is configured for
  // the Vite dev server. This local same-origin proxy forwards without that header.
  delete headers.origin
  delete headers.referer

  const proxyRequest = http.request(
    {
      host: '127.0.0.1',
      port: backendPort,
      method: request.method,
      path: request.url,
      headers,
    },
    (backendResponse) => {
      response.writeHead(backendResponse.statusCode || 502, backendResponse.headers)
      backendResponse.pipe(response)
    },
  )

  proxyRequest.on('error', (error) => {
    if (response.headersSent) {
      response.destroy(error)
      return
    }
    response.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
    response.end(JSON.stringify({ code: 502, message: '后端服务未启动或无法连接' }))
  })

  request.pipe(proxyRequest)
}

function serveStatic(request, response) {
  let requestPath
  try {
    requestPath = decodeURIComponent((request.url || '/').split('?')[0])
  } catch {
    response.writeHead(400)
    response.end('Bad request')
    return
  }

  let filePath = path.normalize(path.join(distDir, requestPath))
  const relative = path.relative(distDir, filePath)
  if (relative.startsWith('..') || path.isAbsolute(relative)) {
    response.writeHead(403)
    response.end('Forbidden')
    return
  }

  if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
    filePath = path.join(distDir, 'index.html')
  }

  fs.readFile(filePath, (error, content) => {
    if (error) {
      response.writeHead(404)
      response.end('Not found')
      return
    }
    const extension = path.extname(filePath).toLowerCase()
    const isIndex = filePath === path.join(distDir, 'index.html')
    response.writeHead(200, {
      'Content-Type': MIME_TYPES[extension] || 'application/octet-stream',
      'Cache-Control': isIndex ? 'no-store' : 'public, max-age=3600',
    })
    response.end(content)
  })
}

const server = http.createServer((request, response) => {
  const requestUrl = request.url || '/'
  if (requestUrl === '/api' || requestUrl.startsWith('/api/')) {
    proxyApi(request, response)
    return
  }
  serveStatic(request, response)
})

server.listen(webPort, '127.0.0.1', () => {
  console.log(`TaskFlow web preview: http://127.0.0.1:${webPort}`)
  console.log(`API proxy target: http://127.0.0.1:${backendPort}`)
})

function shutdown() {
  server.close(() => process.exit(0))
}

process.on('SIGINT', shutdown)
process.on('SIGTERM', shutdown)
