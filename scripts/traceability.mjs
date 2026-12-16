#!/usr/bin/env node
// Matrice de traçabilité des exigences vers les tests (LOOT-372, ENF-014, ENF-015).
// Ce fichier est identique dans lootopia-backend et lootopia-frontend : le modifier dans les deux dépôts.
//
//   node scripts/traceability.mjs scan --repo backend [--out dossier] src/test
//   node scripts/traceability.mjs scan --repo frontend [--out dossier] src scripts
//   node scripts/traceability.mjs merge --backend b.json --frontend f.json [--cahier 02-cahier-des-charges.md]
//
// scan lit les tests (Java, ou *.test.ts(x) et *.spec.ts(x)), relève les identifiants EF, RG et ENF cités
// et les rattache au test qui les porte. Sans --out, la matrice Markdown sort sur la sortie standard.
// merge regroupe les deux dépôts dans le texte de la page Confluence « Traçabilité des exigences ».
import {
  existsSync,
  mkdirSync,
  readFileSync,
  readdirSync,
  statSync,
  writeFileSync,
  appendFileSync,
} from 'node:fs'
import { join, relative, sep } from 'node:path'
import { pathToFileURL } from 'node:url'

// Format du cahier des charges : EF-001, RG-01, ENF-001.
const DIGITS = { EF: 3, RG: 2, ENF: 3 }
const KIND_ORDER = ['EF', 'RG', 'ENF']
// Tout ce qui ressemble à un identifiant, y compris mal écrit (RG5, RG-5, RG_05, EF 1).
const CANDIDATE = /\b(EF|RG|ENF)(?:[-_ ]?)(\d+)\b/g

export function checkId(prefix, digits) {
  const expected = `${prefix}-${digits.padStart(DIGITS[prefix], '0')}`
  return { expected, valid: digits.length === DIGITS[prefix] }
}

export function compareIds(a, b) {
  const [ka, na] = a.split('-')
  const [kb, nb] = b.split('-')
  return KIND_ORDER.indexOf(ka) - KIND_ORDER.indexOf(kb) || Number(na) - Number(nb)
}

// Une barre oblique ouvre une expression régulière quand elle ne peut pas être une division.
function startsRegex(out, i) {
  let j = i - 1
  while (j >= 0 && /\s/.test(out[j])) j--
  return (
    j < 0 ||
    /[(,=:[!&|?{};]/.test(out[j]) ||
    /\breturn$/.test(out.slice(Math.max(0, j - 5), j + 1).join(''))
  )
}

// Remplace commentaires, chaînes et caractères par des espaces en gardant les positions et les retours à
// la ligne : la structure (accolades, parenthèses) se lit alors sans être trompée par un JSON dans une chaîne.
export function blank(source) {
  const out = source.split('')
  const fill = (from, to) => {
    for (let i = from; i < to; i++) if (out[i] !== '\n') out[i] = ' '
  }
  let i = 0
  while (i < source.length) {
    const c = source[i]
    const next = source[i + 1]
    let end = -1
    if (c === '/' && next === '/') {
      end = source.indexOf('\n', i)
      if (end === -1) end = source.length
    } else if (c === '/' && next === '*') {
      end = source.indexOf('*/', i + 2)
      end = end === -1 ? source.length : end + 2
    } else if (source.startsWith('"""', i)) {
      end = source.indexOf('"""', i + 3)
      end = end === -1 ? source.length : end + 3
    } else if (c === '/' && startsRegex(out, i)) {
      // Expression régulière littérale : une apostrophe dedans (/conditions d'utilisation/) n'ouvre pas de chaîne.
      let inClass = false
      end = i + 1
      while (end < source.length && source[end] !== '\n' && (inClass || source[end] !== '/')) {
        if (source[end] === '\\') end++
        else if (source[end] === '[') inClass = true
        else if (source[end] === ']') inClass = false
        end++
      }
      end = Math.min(end + 1, source.length)
    } else if (c === '"' || c === "'" || c === '`') {
      end = i + 1
      while (end < source.length && source[end] !== c) {
        if (source[end] === '\\') end++
        else if (source[end] === '\n' && c !== '`') break
        end++
      }
      end = Math.min(end + 1, source.length)
    }
    if (end === -1) {
      i++
    } else {
      fill(i, end)
      i = end
    }
  }
  return out.join('')
}

// Position de la parenthèse ou de l'accolade qui ferme celle ouverte en `open`, dans un texte déjà vidé.
function closing(blanked, open) {
  const pairs = { '(': ')', '{': '}', '[': ']' }
  const stack = []
  for (let i = open; i < blanked.length; i++) {
    const c = blanked[i]
    if (pairs[c]) stack.push(pairs[c])
    else if (c === ')' || c === '}' || c === ']') {
      stack.pop()
      if (stack.length === 0) return i
    }
  }
  return blanked.length - 1
}

const TEST_ANNOTATION = /@(Test|ParameterizedTest|RepeatedTest|TestFactory|TestTemplate)\b/
const CONTROL = new Set([
  'if',
  'for',
  'while',
  'switch',
  'catch',
  'synchronized',
  'try',
  'do',
  'else',
  'return',
  'new',
])

// Écarte `if (...) {`, `new Foo() {` et `x = bar() {` : seule une déclaration de méthode ouvre une méthode.
function isDeclaration(code, method) {
  return !CONTROL.has(method[1]) && !/(?:\bnew|=|->)\s*$/.test(code.slice(0, method.index))
}

// Classes et méthodes d'un fichier Java. L'en-tête d'une unité (Javadoc, annotations) commence après le
// `;`, `{` ou `}` qui la précède : un commentaire placé juste avant une méthode lui est donc rattaché.
export function javaUnits(source) {
  const blanked = blank(source)
  const units = []
  const stack = []
  let headerStart = 0
  for (let i = 0; i < blanked.length; i++) {
    const c = blanked[i]
    if (c === ';') headerStart = i + 1
    else if (c === '}') {
      const unit = stack.pop()
      if (unit) unit.end = i
      headerStart = i + 1
    } else if (c === '{') {
      const parent = stack.findLast((u) => u.kind !== 'block')
      const header = source.slice(headerStart, i)
      const code = blanked.slice(headerStart, i)
      const type = /\b(?:class|record|interface|enum)\s+(\w+)/.exec(code)
      const method = /(\w+)\s*\([^()]*\)\s*(?:throws\s+[\w.,\s]+)?$/.exec(code.trim())
      let unit
      if (type) {
        unit = { kind: 'class', name: type[1] }
      } else if (parent?.kind === 'class' && method && isDeclaration(code.trim(), method)) {
        const sources = [
          ...header.matchAll(/@MethodSource\(\s*(?:value\s*=\s*)?\{?([^)]*)\)/g),
        ].flatMap((m) => [...m[1].matchAll(/"([^"]+)"/g)].map((s) => s[1]))
        unit = {
          kind: 'method',
          name: method[1],
          isTest: TEST_ANNOTATION.test(header),
          // Sans nom, @MethodSource cherche une méthode du même nom que le test.
          methodSources: /@MethodSource\b(?!\s*\()/.test(header) ? [method[1]] : sources,
        }
      } else {
        unit = { kind: 'block' }
      }
      Object.assign(unit, { headerStart, start: i, end: blanked.length, parent })
      stack.push(unit)
      if (unit.kind !== 'block') units.push(unit)
      headerStart = i + 1
    }
  }
  return units
}

const TEST_CALL = /(?<![.\w$])(describe|it|test)\b((?:\.\w+)*)\s*\(/g

// Blocs describe et tests (it, test) d'un fichier TypeScript, avec leur titre. `it.each([...])('titre')` est
// reconnu. L'en-tête d'un bloc remonte sur les lignes de commentaire qui le précèdent.
export function tsUnits(source) {
  const blanked = blank(source)
  const units = []
  for (const match of blanked.matchAll(TEST_CALL)) {
    let open = match.index + match[0].length - 1
    if (match[2].includes('.each')) {
      open = blanked.indexOf('(', closing(blanked, open) + 1)
      if (open === -1) continue
    }
    const quote = /^\(\s*(['"`])/.exec(source.slice(open))
    if (!quote) continue
    const titleStart = open + quote[0].length
    let titleEnd = titleStart
    while (titleEnd < source.length && source[titleEnd] !== quote[1]) {
      if (source[titleEnd] === '\\') titleEnd++
      titleEnd++
    }
    let headerStart = match.index
    while (headerStart > 0 && /\s/.test(blanked[headerStart - 1])) headerStart--
    headerStart = blanked.indexOf('\n', headerStart - 1) + 1
    units.push({
      kind: match[1] === 'describe' ? 'describe' : 'test',
      name: source.slice(titleStart, titleEnd).replace(/\\(.)/g, '$1'),
      headerStart: Math.min(headerStart, match.index),
      start: match.index,
      end: closing(blanked, open),
    })
  }
  for (const unit of units) {
    unit.parent = units
      .filter((u) => u !== unit && u.start < unit.start && u.end >= unit.end)
      .reduce((best, u) => (!best || u.start > best.start ? u : best), undefined)
  }
  return units
}

function chain(unit) {
  const names = []
  for (let u = unit; u; u = u.parent) if (u.kind !== 'block') names.unshift(u.name)
  return names.join(' > ')
}

// Nom du test qui porte une citation, selon l'unité la plus profonde qui la contient.
function testNames(unit, units) {
  if (!unit) return ['(hors test)']
  if (unit.kind === 'class') return [`${chain(unit)} (toute la classe)`]
  if (unit.kind === 'describe') return [`${chain(unit)} (tout le bloc)`]
  if (unit.kind === 'test' || unit.isTest) return [chain(unit)]
  // Méthode Java qui fournit les cas d'un test paramétré : la citation vaut pour ce test.
  const users = units.filter(
    (u) => u.isTest && u.parent === unit.parent && u.methodSources.includes(unit.name),
  )
  return users.length ? users.map(chain) : [`${chain(unit)} (méthode utilitaire)`]
}

function lineOf(source, offset) {
  let line = 1
  for (let i = 0; i < offset; i++) if (source[i] === '\n') line++
  return line
}

export function scanSource(source, file) {
  const units = file.endsWith('.java') ? javaUnits(source) : tsUnits(source)
  const entries = []
  const malformed = []
  for (const match of source.matchAll(CANDIDATE)) {
    const line = lineOf(source, match.index)
    const { expected, valid } = checkId(match[1], match[2])
    if (match[0] !== expected || !valid) {
      malformed.push({ text: match[0], expected, file, line })
      continue
    }
    const owner = units
      .filter((u) => u.headerStart <= match.index && match.index <= u.end)
      .reduce((best, u) => (!best || u.headerStart >= best.headerStart ? u : best), undefined)
    for (const test of testNames(owner, units)) entries.push({ id: expected, file, line, test })
  }
  return { entries, malformed }
}

function isTestFile(path) {
  return path.endsWith('.java') || /\.(test|spec)\.tsx?$/.test(path)
}

function listFiles(dir) {
  return readdirSync(dir)
    .filter((name) => name !== 'node_modules' && !name.startsWith('.'))
    .flatMap((name) => {
      const path = join(dir, name)
      return statSync(path).isDirectory() ? listFiles(path) : isTestFile(path) ? [path] : []
    })
}

export function scan(roots, repo, cwd = process.cwd()) {
  const result = { repo, commit: process.env.GITHUB_SHA ?? null, entries: [], malformed: [] }
  for (const path of roots.flatMap((root) => listFiles(join(cwd, root))).sort()) {
    const file = relative(cwd, path).split(sep).join('/')
    const found = scanSource(readFileSync(path, 'utf8'), file)
    result.entries.push(...found.entries)
    result.malformed.push(...found.malformed)
  }
  return result
}

// Une ligne par exigence, fichier et test : une citation répétée dans le même test ne compte qu'une fois.
function rows(entries) {
  const seen = new Map()
  for (const e of entries) {
    const key = `${e.id}|${e.file}|${e.test}`
    if (!seen.has(key)) seen.set(key, e)
  }
  return [...seen.values()].sort(
    (a, b) => compareIds(a.id, b.id) || a.file.localeCompare(b.file) || a.line - b.line,
  )
}

const cell = (text) => String(text).replaceAll('|', '\\|').replaceAll('\n', ' ')

function malformedSection(malformed) {
  if (malformed.length === 0) return ['Aucun identifiant mal formé.']
  return [
    '| Trouvé | Format attendu | Fichier | Ligne |',
    '| --- | --- | --- | --- |',
    ...malformed.map(
      (m) => `| \`${cell(m.text)}\` | \`${m.expected}\` | ${cell(m.file)} | ${m.line} |`,
    ),
  ]
}

export function toMarkdown(result) {
  const table = rows(result.entries)
  const ids = [...new Set(table.map((r) => r.id))]
  return [
    `## Matrice de traçabilité (${result.repo})`,
    '',
    `${ids.length} exigences citées dans ${new Set(table.map((r) => r.file)).size} fichiers de test` +
      (result.commit ? `, commit \`${result.commit.slice(0, 7)}\`.` : '.'),
    '',
    '| Exigence | Fichier de test | Test |',
    '| --- | --- | --- |',
    ...table.map((r) => `| ${r.id} | ${cell(r.file)} | ${cell(r.test)} |`),
    '',
    '### Identifiants mal formés',
    '',
    ...malformedSection(result.malformed),
    '',
  ].join('\n')
}

// Identifiants et libellés du cahier des charges local (fichier ignoré par git). Le libellé est la colonne
// de description : la deuxième pour les EF, la troisième pour les RG et les ENF (après la catégorie).
export function readCahier(text) {
  const requirements = new Map()
  for (const line of text.split('\n')) {
    const match = /^\|\s*((EF|RG|ENF)-\d+)\s*\|/.exec(line)
    if (!match) continue
    const columns = line.split('|').map((c) => c.trim())
    const label = columns[match[2] === 'EF' ? 2 : 3] ?? ''
    requirements.set(match[1], label.length > 90 ? `${label.slice(0, 89).trimEnd()}…` : label)
  }
  return requirements
}

export function mergeMarkdown(results, cahier) {
  const byId = new Map()
  for (const result of results) {
    for (const r of rows(result.entries)) {
      if (!byId.has(r.id)) byId.set(r.id, new Map(results.map((x) => [x.repo, []])))
      byId
        .get(r.id)
        .get(result.repo)
        .push(`${r.file.split('/').pop()} : ${r.test}`)
    }
  }
  const ids = [...new Set([...byId.keys(), ...(cahier?.keys() ?? [])])].sort(compareIds)
  const covered = ids.filter((id) => byId.has(id))
  const header = [
    'Exigence',
    ...(cahier ? ['Libellé'] : []),
    ...results.map((r) => `Tests ${r.repo}`),
  ]
  const lines = [
    'Page générée par `scripts/traceability.mjs merge` (LOOT-372) à partir des artefacts « tracabilite » de la CI ' +
      'des deux dépôts. Ne pas la modifier à la main : la régénérer (README backend, section « Matrice de traçabilité »).',
    '',
    `Sources : ${results.map((r) => `${r.repo} ${r.commit ? `\`${r.commit.slice(0, 7)}\`` : '(commit inconnu)'}`).join(', ')}.`,
    '',
    cahier
      ? `${covered.filter((id) => cahier.has(id)).length} exigences du cahier sur ${cahier.size} sont citées par au moins un test.`
      : `${covered.length} exigences citées par au moins un test. Cahier des charges absent : les exigences non couvertes ne sont pas listées.`,
    '',
    '## Couverture par exigence',
    '',
    `| ${header.join(' | ')} |`,
    `| ${header.map(() => '---').join(' | ')} |`,
  ]
  for (const id of covered) {
    const tests = results.map((r) => cell(byId.get(id).get(r.repo).join(' ; ') || 'Aucun'))
    lines.push(
      `| ${[id, ...(cahier ? [cell(cahier.get(id) ?? '(absent du cahier)')] : []), ...tests].join(' | ')} |`,
    )
  }
  if (cahier) {
    lines.push('', '## Exigences sans test', '')
    for (const kind of KIND_ORDER) {
      const missing = ids.filter((id) => id.startsWith(`${kind}-`) && !byId.has(id))
      lines.push(`- ${kind} : ${missing.length ? missing.join(', ') : 'aucune'}`)
    }
    const unknown = covered.filter((id) => !cahier.has(id))
    if (unknown.length)
      lines.push('', `Cités dans les tests mais absents du cahier : ${unknown.join(', ')}.`)
  }
  lines.push('', '## Identifiants mal formés', '')
  const malformed = results.flatMap((r) =>
    r.malformed.map((m) => ({ ...m, file: `${r.repo} ${m.file}` })),
  )
  lines.push(...malformedSection(malformed), '')
  return lines.join('\n')
}

function options(args) {
  const named = {}
  const positional = []
  for (let i = 0; i < args.length; i++) {
    if (args[i].startsWith('--')) named[args[i].slice(2)] = args[++i]
    else positional.push(args[i])
  }
  return { named, positional }
}

function main([command, ...args]) {
  const { named, positional } = options(args)
  if (command === 'scan' && named.repo && positional.length) {
    const result = scan(positional, named.repo)
    const markdown = toMarkdown(result)
    for (const m of result.malformed) {
      // Annotation GitHub Actions : l'identifiant apparaît sur la ligne du fichier dans la pull request.
      if (process.env.GITHUB_ACTIONS) {
        console.log(
          `::warning file=${m.file},line=${m.line}::Identifiant mal formé ${m.text}, format attendu ${m.expected}`,
        )
      } else
        console.error(
          `${m.file}:${m.line} identifiant mal formé ${m.text}, format attendu ${m.expected}`,
        )
    }
    if (named.out) {
      mkdirSync(named.out, { recursive: true })
      writeFileSync(join(named.out, 'tracabilite.md'), markdown)
      writeFileSync(join(named.out, 'tracabilite.json'), `${JSON.stringify(result, null, 2)}\n`)
    } else process.stdout.write(markdown)
    if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, markdown)
    return 0
  }
  if (command === 'merge' && named.backend && named.frontend) {
    const results = [named.backend, named.frontend].map((path) =>
      JSON.parse(readFileSync(path, 'utf8')),
    )
    const cahier =
      named.cahier && existsSync(named.cahier)
        ? readCahier(readFileSync(named.cahier, 'utf8'))
        : null
    const markdown = mergeMarkdown(results, cahier)
    if (named.out) writeFileSync(named.out, markdown)
    else process.stdout.write(markdown)
    return 0
  }
  console.error(
    'Usage :\n' +
      '  node scripts/traceability.mjs scan --repo <nom> [--out <dossier>] <dossier de tests>...\n' +
      '  node scripts/traceability.mjs merge --backend <json> --frontend <json> [--cahier <md>] [--out <fichier>]',
  )
  return 2
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href)
  process.exitCode = main(process.argv.slice(2))
