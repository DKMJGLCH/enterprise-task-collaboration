import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const projectRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const tempRoot = path.join(projectRoot, '.tmp')

// Windows 的全局 Temp 可能被杀毒软件或残留句柄短暂锁定，esbuild 删除临时输出时会报 Access is denied。
// 将 TEMP/TMP 固定到项目内，构建和开发服务器都复用这个可写目录。
fs.mkdirSync(tempRoot, { recursive: true })
process.env.TEMP = tempRoot
process.env.TMP = tempRoot
process.env.TMPDIR = tempRoot

const command = process.argv[2] || 'dev'
const vite = await import('vite')

if (command === 'build') {
  await vite.build()
} else if (command === 'dev') {
  const server = await vite.createServer()
  await server.listen()
  server.printUrls()
} else if (command === 'preview') {
  const server = await vite.preview()
  server.printUrls()
} else {
  throw new Error(`Unknown Vite command: ${command}`)
}
