import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import semanticRelease from 'semantic-release'
import { preset } from './policy.mjs'
import { readVersion, writeVersion, versionFiles } from './version.mjs'

const require = createRequire(import.meta.url)
const changelog = 'CHANGELOG.md'
const baseline = 'v0.1.0'
const production = process.env.FIRST_PRODUCTION === 'true'
// Description OpenAPI produite par le job verify (ADR-010).
const openapi = process.env.OPENAPI_SPEC

function git(...args) {
  return execFileSync('git', args, { encoding: 'utf8' }).trim()
}

function latestTag(commit) {
  return git('tag', '--merged', commit, '--sort=-version:refname')
    .split('\n')
    .find((tag) => /^v\d+\.\d+\.\d+$/.test(tag))
}

// La description ne décrit que la révision vérifiée : on la joint à sa release, ou à celle de son
// commit de version, jamais à une release plus ancienne reprise après un échec.
function assetsFor(tag, verified) {
  if (!openapi || !existsSync(openapi)) return []
  const tagged = git('rev-parse', `${tag}^{commit}`)
  const describesVerified = tagged === verified || git('rev-parse', `${tagged}^`) === verified
  return describesVerified ? [openapi] : []
}

function publish(tag, assets = []) {
  try {
    execFileSync('gh', ['release', 'view', tag], { stdio: 'ignore' })
    return
  } catch (error) {
    if (error.status !== 1) throw error
  }

  const version = tag.slice(1)
  const log = git('show', `${tag}:${changelog}`)
  const section = log.split(/^## /m).find((part) => part.startsWith(`${version}\n`))
  if (!section) throw new Error(`Notes absentes du journal pour ${tag}.`)
  const notes = section.slice(version.length).trim()
  execFileSync(
    'gh',
    ['release', 'create', tag, ...assets, '--verify-tag', '--title', tag, '--notes-file', '-'],
    { input: notes, stdio: ['pipe', 'inherit', 'inherit'] },
  )
}

async function release() {
  git('fetch', 'origin', '+refs/heads/main:refs/remotes/origin/main', '--tags')
  const remoteMain = git('rev-parse', 'origin/main')
  const tag = latestTag(remoteMain)
  const head = git('rev-parse', 'HEAD')
  if (tag) publish(tag, assetsFor(tag, head))

  if (head !== remoteMain) {
    if (production && (tag !== 'v1.0.0' || git('rev-parse', 'v1.0.0^') !== head)) {
      throw new Error('main a changé. Relancer depuis sa dernière révision.')
    }
    console.log('La révision vérifiée a déjà été remplacée sur main.')
    return
  }

  if (!tag) {
    const anchor = git('log', '--first-parent', '--diff-filter=A', '-1', '--format=%H', '--', changelog)
    if (!anchor || readVersion((file) => git('show', `${anchor}:${file}`)) !== '0.1.0') {
      throw new Error('Impossible de trouver le commit de départ à la version 0.1.0.')
    }
    git('tag', baseline, anchor)
    git('push', 'origin', `refs/tags/${baseline}`)
    publish(baseline)
  }

  const result = await semanticRelease({
    branches: ['main'],
    tagFormat: 'v${version}',
    dryRun: true,
    ci: false,
    plugins: [
      [fileURLToPath(new URL('./policy.mjs', import.meta.url)), { production }],
      [
        require.resolve('@semantic-release/release-notes-generator'),
        {
          preset,
          presetConfig: {
            types: [
              { type: 'feat', section: 'Fonctionnalités' },
              { type: 'fix', section: 'Corrections' },
              { type: 'perf', section: 'Performances' },
            ],
          },
        },
      ],
    ],
  })
  if (!result) return

  const { version, notes } = result.nextRelease
  const previousLog = readFileSync(changelog, 'utf8')
  const firstNewline = previousLog.indexOf('\n')
  const heading = previousLog.slice(0, firstNewline)
  const history = previousLog.slice(firstNewline).trimStart()
  const details = notes.replace(/^#{1,2} [^\n]*\n/, '').trim()
  const section = details || (production ? 'Première livraison de production.' : 'Livraison.')
  writeVersion(version)
  writeFileSync(changelog, `${heading}\n\n## ${version}\n\n${section}\n\n${history}`)

  git('config', 'user.name', 'github-actions[bot]')
  git('config', 'user.email', '41898282+github-actions[bot]@users.noreply.github.com')
  git('add', '--', changelog, ...versionFiles)
  git('commit', '-m', `chore(release): publier ${version} LOOT-352`)
  const newTag = `v${version}`
  git('tag', newTag)
  git('push', '--atomic', 'origin', 'HEAD:refs/heads/main', `refs/tags/${newTag}`)
  publish(newTag, assetsFor(newTag, head))
}

await release()
