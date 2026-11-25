import { readFileSync, writeFileSync } from 'node:fs'

export const versionFiles = ['pom.xml']

const projectVersion = /^(    <version>)([^<]+)(<\/version>)$/m

export function readVersion(read) {
  const version = projectVersion.exec(read('pom.xml'))?.[2]
  if (!version) throw new Error('Version du projet absente de pom.xml.')
  return version
}

export function writeVersion(version) {
  const read = (file) => readFileSync(file, 'utf8')
  readVersion(read)
  writeFileSync('pom.xml', read('pom.xml').replace(projectVersion, (_, opening, current, closing) => `${opening}${version}${closing}`))
}
