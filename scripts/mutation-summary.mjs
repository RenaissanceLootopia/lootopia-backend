#!/usr/bin/env node
// Résumé Markdown d'un rapport PIT (target/pit-reports/mutations.xml) : score de mutation global et par classe,
// puis la liste des mutants survivants. Utilisé par le workflow « Tests de mutation » (LOOT-376).
// Usage : node scripts/mutation-summary.mjs [chemin/vers/mutations.xml]
import { readFileSync } from 'node:fs';

const path = process.argv[2] ?? 'target/pit-reports/mutations.xml';
const xml = readFileSync(path, 'utf8');

const field = (block, name) => {
  const match = block.match(new RegExp(`<${name}>([\\s\\S]*?)</${name}>`));
  return match ? decode(match[1].trim()) : '';
};
const decode = (text) =>
  text
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&');

const mutations = [...xml.matchAll(/<mutation\b([^>]*)>([\s\S]*?)<\/mutation>/g)].map(([, attributes, body]) => ({
  detected: /detected=['"]true['"]/.test(attributes),
  status: attributes.match(/status=['"](\w+)['"]/)?.[1] ?? 'UNKNOWN',
  className: field(body, 'mutatedClass').split('.').pop(),
  method: field(body, 'mutatedMethod'),
  line: Number(field(body, 'lineNumber')),
  description: field(body, 'description'),
}));

const percent = (part, total) => (total === 0 ? 'sans objet' : `${((100 * part) / total).toFixed(1).replace('.', ',')} %`);
const killed = (list) => list.filter((m) => m.detected).length;

const lines = ['## Tests de mutation (PIT)', ''];
if (mutations.length === 0) {
  lines.push('Aucune mutation dans le rapport.');
} else {
  lines.push(
    `Score de mutation : **${percent(killed(mutations), mutations.length)}** (${killed(mutations)} mutants tués sur ${mutations.length}).`,
    '',
    '| Classe | Mutants | Tués | Survivants | Sans test | Score |',
    '| --- | ---: | ---: | ---: | ---: | ---: |',
  );
  const byClass = new Map();
  for (const m of mutations) {
    byClass.set(m.className, [...(byClass.get(m.className) ?? []), m]);
  }
  for (const [name, list] of [...byClass].sort(([a], [b]) => a.localeCompare(b))) {
    const survived = list.filter((m) => m.status === 'SURVIVED').length;
    const noCoverage = list.filter((m) => m.status === 'NO_COVERAGE').length;
    lines.push(`| ${name} | ${list.length} | ${killed(list)} | ${survived} | ${noCoverage} | ${percent(killed(list), list.length)} |`);
  }
  const alive = mutations
    .filter((m) => !m.detected)
    .sort((a, b) => a.className.localeCompare(b.className) || a.line - b.line);
  lines.push('');
  if (alive.length === 0) {
    lines.push('Aucun mutant survivant.');
  } else {
    lines.push('Mutants non détectés :', '');
    for (const m of alive) {
      lines.push(`- ${m.className}.${m.method}, ligne ${m.line} (${m.status}) : ${m.description}`);
    }
  }
}
console.log(lines.join('\n'));
