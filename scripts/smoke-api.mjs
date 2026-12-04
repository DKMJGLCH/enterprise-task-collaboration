/**
 * TaskFlow API smoke test.
 *
 * Prerequisites:
 *   - Backend is running and demo data is enabled
 *   - Node.js 20+
 *
 * Usage:
 *   node scripts/smoke-api.mjs
 *   API_BASE=http://localhost:8080/api ADMIN_PASSWORD=Admin@123 node scripts/smoke-api.mjs
 *
 * The script creates a temporary task, runs it through the full lifecycle,
 * uploads and deletes an attachment, then removes the task. It intentionally
 * fails if permission boundaries do not hold.
 */

const API_BASE = process.env.API_BASE || 'http://localhost:8080/api'
const ADMIN_USERNAME = process.env.ADMIN_USERNAME || 'admin'
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD || 'Admin@123'
const DEMO_PASSWORD = process.env.DEMO_PASSWORD || 'Demo@123'

const passed = []
let createdTaskId = null

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

async function call(path, { method = 'GET', token, body } = {}) {
  const isForm = body instanceof FormData
  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers: {
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(body && !isForm ? { 'Content-Type': 'application/json' } : {}),
    },
    body: body ? (isForm ? body : JSON.stringify(body)) : undefined,
  })
  const contentType = response.headers.get('content-type') || ''
  const payload = contentType.includes('application/json')
    ? await response.json()
    : await response.arrayBuffer()
  return { response, payload }
}

async function ok(name, path, options) {
  const { response, payload } = await call(path, options)
  if (!response.ok || (payload && payload.code !== 0)) {
    const body = payload instanceof ArrayBuffer
      ? new TextDecoder().decode(payload)
      : JSON.stringify(payload)
    throw new Error(`${name}: HTTP ${response.status} ${body}`)
  }
  passed.push(name)
  return payload?.data
}

async function expectStatus(name, path, status, options) {
  const { response } = await call(path, options)
  if (response.status !== status) {
    throw new Error(`${name}: expected HTTP ${status}, received ${response.status}`)
  }
  passed.push(name)
}

async function login(username, password) {
  return ok(`login:${username}`, '/auth/login', {
    method: 'POST',
    body: { username, password },
  })
}

async function cleanup(adminToken) {
  if (!createdTaskId || !adminToken) return
  await call(`/tasks/${createdTaskId}`, { method: 'DELETE', token: adminToken })
}

async function main() {
  const admin = await login(ADMIN_USERNAME, ADMIN_PASSWORD)
  if (!admin?.token) throw new Error('Login did not return a token')
  const adminToken = admin.token

  try {
    await ok('current user', '/auth/me', { token: adminToken })
    const dashboard = await ok('dashboard', '/dashboard?refresh=true', { token: adminToken })
    if (!dashboard?.overview || !Array.isArray(dashboard.trend)) {
      throw new Error('Dashboard response shape is invalid')
    }

    const users = await ok('user options', '/users/options', { token: adminToken })
    const assignee = users.find((user) => user.username === 'lina') || users[0]
    if (!assignee) throw new Error('No assignee available; is demo data enabled?')

    const created = await ok('create task', '/tasks', {
      method: 'POST',
      token: adminToken,
      body: {
        title: `Smoke test ${new Date().toISOString()}`,
        description: 'Created by scripts/smoke-api.mjs',
        priority: 'HIGH',
        assigneeId: assignee.id,
        progress: 0,
        dueDate: new Date(Date.now() + 86400000).toISOString().slice(0, 19),
      },
    })
    createdTaskId = created.id

    const detail = await ok('task detail', `/tasks/${createdTaskId}`, { token: adminToken })
    const updated = await ok('update task', `/tasks/${createdTaskId}`, {
      method: 'PUT',
      token: adminToken,
      body: {
        title: `${created.title} updated`,
        description: 'Updated by smoke test',
        priority: 'URGENT',
        assigneeId: assignee.id,
        progress: 25,
        dueDate: new Date(Date.now() + 172800000).toISOString().slice(0, 19),
        version: detail.task.version,
      },
    })
    if (updated.version === detail.task.version) throw new Error('Optimistic lock version did not change')

    await expectStatus('stale update rejected', `/tasks/${createdTaskId}`, 409, {
      method: 'PUT',
      token: adminToken,
      body: {
        title: 'stale write',
        priority: 'LOW',
        assigneeId: assignee.id,
        progress: 0,
        version: updated.version - 1,
      },
    })

    for (const status of ['IN_PROGRESS', 'IN_REVIEW', 'DONE']) {
      await ok(`transition:${status}`, `/tasks/${createdTaskId}/transition`, {
        method: 'POST',
        token: adminToken,
        body: { status },
      })
    }

    const comment = await ok('add comment', `/tasks/${createdTaskId}/comments`, {
      method: 'POST',
      token: adminToken,
      body: { content: 'Smoke test comment' },
    })
    await ok('delete comment', `/tasks/${createdTaskId}/comments/${comment.id}`, {
      method: 'DELETE',
      token: adminToken,
    })

    const form = new FormData()
    form.append('file', new Blob(['TaskFlow attachment'], { type: 'text/plain' }), 'smoke-test.txt')
    form.append('taskId', String(createdTaskId))
    const file = await ok('upload file', '/files', {
      method: 'POST',
      token: adminToken,
      body: form,
    })
    const download = await call(`/files/${file.id}/download`, { token: adminToken })
    if (download.response.status !== 200) throw new Error('File download failed')
    passed.push('download file')
    await ok('delete file', `/files/${file.id}`, { method: 'DELETE', token: adminToken })

    await ok('operation logs', '/logs?page=1&size=5', { token: adminToken })
    await ok('log modules', '/logs/modules', { token: adminToken })
    await ok('user management', '/users?page=1&size=5', { token: adminToken })
    await ok('role dictionary', '/users/roles', { token: adminToken })
  } finally {
    await cleanup(adminToken)
  }

  const member = await login('lina', DEMO_PASSWORD)
  const memberToken = member.token
  await expectStatus('member cannot list users', '/users', 403, { token: memberToken })
  await expectStatus('member cannot read logs', '/logs', 403, { token: memberToken })
  const memberTasks = await ok('member scoped tasks', '/tasks?page=1&size=100', { token: memberToken })
  const leaked = memberTasks.items.find(
    (task) => task.creator?.id !== member.user.id && task.assignee?.id !== member.user.id,
  )
  if (leaked) throw new Error(`Data scope leak: ${leaked.taskNo}`)
  passed.push('member data scope enforced')

  const allTasks = await ok('admin task list for scope check', '/tasks?page=1&size=100', {
    token: adminToken,
  })
  const foreignTask = allTasks.items.find(
    (task) => task.creator?.id !== member.user.id && task.assignee?.id !== member.user.id,
  )
  if (!foreignTask) throw new Error('No inaccessible task available for scope check')
  await expectStatus('member cannot read foreign task detail', `/tasks/${foreignTask.id}`, 403, {
    token: memberToken,
  })

  await expectStatus('logout', '/auth/logout', 200, {
    method: 'POST',
    token: adminToken,
  })

  await sleep(100)
  console.log(`\n✓ API smoke test passed (${passed.length} checks)`)
  for (const item of passed) console.log(`  · ${item}`)
}

main().catch(async (error) => {
  console.error(`\n✗ API smoke test failed\n${error.stack || error}`)
  const admin = await login(ADMIN_USERNAME, ADMIN_PASSWORD).catch(() => null)
  await cleanup(admin?.token)
  process.exit(1)
})
