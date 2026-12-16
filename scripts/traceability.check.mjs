// Tests de scripts/traceability.mjs, lancés par `node --test scripts/traceability.check.mjs`.
// Ce fichier est identique dans lootopia-backend et lootopia-frontend, comme le script.
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { mergeMarkdown, readCahier, scanSource, toMarkdown } from './traceability.mjs'

const tests = (source, file) => scanSource(source, file).entries.map((e) => `${e.id} ${e.test}`)

const JAVA = `
package demo;

import org.junit.jupiter.api.Test;

/** Inscription (EF-001, RG-01). */
class RegisterTest {

    private static final String BODY = """
            { "pseudo": "a}b{" }
            """;

    /** RG-02 : le mot de passe est haché. */
    @Test
    void passwordIsHashed() {
        if (BODY.isEmpty()) {
            return;
        }
        // RG-22 : la date d'acceptation est enregistrée.
        Runnable r = () -> { };
    }

    @ParameterizedTest(name = "RG-26 : {0} trop long")
    @MethodSource("invalidFields")
    void invalidFieldIsRefused(String label) {
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(Arguments.of("RG-03 rôle inconnu"));
    }

    private void helper() {
        // ENF-009 : utilitaire partagé
    }
}
`

test('Java : la Javadoc de classe vaut pour toute la classe', () => {
  const found = tests(JAVA, 'RegisterTest.java')
  assert.ok(found.includes('EF-001 RegisterTest (toute la classe)'))
  assert.ok(found.includes('RG-01 RegisterTest (toute la classe)'))
})

test('Java : un commentaire avant ou dans une méthode de test la désigne, malgré les accolades des chaînes', () => {
  const found = tests(JAVA, 'RegisterTest.java')
  assert.ok(found.includes('RG-02 RegisterTest > passwordIsHashed'))
  assert.ok(found.includes('RG-22 RegisterTest > passwordIsHashed'))
  assert.ok(found.includes('RG-26 RegisterTest > invalidFieldIsRefused'))
})

test('Java : les cas fournis par @MethodSource sont rattachés au test paramétré', () => {
  assert.ok(tests(JAVA, 'RegisterTest.java').includes('RG-03 RegisterTest > invalidFieldIsRefused'))
})

test('Java : une citation hors test est signalée comme utilitaire', () => {
  assert.ok(
    tests(JAVA, 'RegisterTest.java').includes('ENF-009 RegisterTest > helper (méthode utilitaire)'),
  )
})

const TS = `
import { describe, expect, it } from 'vitest'

describe('écran /connexion (EF-002)', () => {
  it('ignore le libellé', async () => {
    await click(getByRole('checkbox', { name: /conditions d'utilisation/ }))
    expect(/RG-99x/.test('x')).toBe(false)
  })

  // RG-24 : le jeton est renouvelé une seule fois.
  it('renouvelle le jeton', () => {})

  it.each([
    [{ retryAfter: 5 }, 'dans 5 secondes'],
  ])('sur un 429, indique quand réessayer (RG-23) : %o', () => {})

  describe("page /confidentialite", () => {
    it("s'ouvre sans être connecté (ENF-012)", () => {})
  })
})
`

test('TypeScript : titres de describe et de it, it.each, commentaire placé avant un test', () => {
  assert.deepEqual(tests(TS, 'LoginPage.test.tsx'), [
    'EF-002 écran /connexion (EF-002) (tout le bloc)',
    'RG-24 écran /connexion (EF-002) > renouvelle le jeton',
    'RG-23 écran /connexion (EF-002) > sur un 429, indique quand réessayer (RG-23) : %o',
    "ENF-012 écran /connexion (EF-002) > page /confidentialite > s'ouvre sans être connecté (ENF-012)",
  ])
})

test('un identifiant mal formé est signalé avec le format attendu, et ne compte pas comme couvert', () => {
  const source = `// RG5, RG-5, RG_05, RG 05, EF-01, RG-016 et ENF-1, mais RG-05 et EF-001 sont justes.`
  const { entries, malformed } = scanSource(source, 'A.java')
  assert.deepEqual(
    malformed.map((m) => `${m.text} ${m.expected}`),
    [
      'RG5 RG-05',
      'RG-5 RG-05',
      'RG_05 RG-05',
      'RG 05 RG-05',
      'EF-01 EF-001',
      'RG-016 RG-016',
      'ENF-1 ENF-001',
    ],
  )
  assert.deepEqual(
    entries.map((e) => e.id),
    ['RG-05', 'EF-001'],
  )
  const markdown = toMarkdown({ repo: 'backend', commit: null, entries, malformed })
  assert.match(markdown, /\| `RG5` \| `RG-05` \| A\.java \| 1 \|/)
})

test('la fusion des deux dépôts liste les exigences du cahier sans test et celles qui lui sont inconnues', () => {
  const cahier = readCahier(
    [
      '| EF-001 | Le Visiteur crée un compte. | M | Web | RG-01 | UC-01 |',
      '| RG-01 | Compte | Le pseudo compte 3 à 20 caractères. | Test API |',
      '| RG-02 | Compte | Le mot de passe est haché. | Test API |',
      '| ENF-004 | Accessibilité | Chaque champ a un libellé. | Audit |',
    ].join('\n'),
  )
  const backend = {
    repo: 'backend',
    commit: 'abcdef1234',
    entries: [{ id: 'RG-01', file: 'src/test/A.java', line: 3, test: 'A > t' }],
    malformed: [],
  }
  const frontend = {
    repo: 'frontend',
    commit: null,
    entries: [{ id: 'RG-99', file: 'src/B.test.tsx', line: 1, test: 'b' }],
    malformed: [{ text: 'RG5', expected: 'RG-05', file: 'src/B.test.tsx', line: 2 }],
  }
  const page = mergeMarkdown([backend, frontend], cahier)
  assert.match(
    page,
    /\| RG-01 \| Le pseudo compte 3 à 20 caractères\. \| A\.java : A > t \| Aucun \|/,
  )
  assert.match(page, /- EF : EF-001/)
  assert.match(page, /- RG : RG-02/)
  assert.match(page, /- ENF : ENF-004/)
  assert.match(page, /absents du cahier : RG-99/)
  assert.match(page, /\| `RG5` \| `RG-05` \| frontend src\/B\.test\.tsx \| 2 \|/)
  assert.match(page, /backend `abcdef1`/)
})
