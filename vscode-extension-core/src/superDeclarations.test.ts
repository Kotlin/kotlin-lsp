// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, test } from 'node:test';
import type { Location, TextDocumentPositionParams } from 'vscode-languageclient/node';
import {
  GO_TO_SUPER_COMMAND,
  goToSuper,
  type GoToSuperEditor,
  type SuperDeclarationsEntry,
  type SuperDeclarationsParams,
} from './superDeclarationsModel';

const CIRCLE = 'file:///p/src/shapes/Circle.java';
const SHAPE = 'file:///p/src/shapes/Shape.java';
const NAMED = 'file:///p/src/shapes/Named.kt';

const at = (uri: string, line: number): Location => ({
  uri,
  range: { start: { line, character: 9 }, end: { line, character: 13 } },
});
const caret = (uri: string, line = 6): TextDocumentPositionParams => ({
  textDocument: { uri },
  position: { line, character: 20 },
});
const supers = (...locations: Location[]): SuperDeclarationsEntry[] => [
  { targets: locations.map((location) => ({ location, implements: false })) },
];

interface Shown {
  locations: Location[];
  noResultsMessage: string;
}

function editor(options: {
  active?: TextDocumentPositionParams;
  answer: SuperDeclarationsEntry[] | undefined;
  /** Where the user is once the server has answered; the same place unless set. */
  activeAfterAnswer?: TextDocumentPositionParams;
}) {
  let active = options.active;
  const requests: SuperDeclarationsParams[] = [];
  const shown: Shown[] = [];
  const fake: GoToSuperEditor = {
    activeTarget: () => active,
    superDeclarations: (params) => {
      requests.push(params);
      if (options.activeAfterAnswer) active = options.activeAfterAnswer;
      return Promise.resolve(options.answer);
    },
    showLocations: async (request) => {
      shown.push(request);
    },
  };
  return { goToSuper: () => goToSuper(fake), requests, shown };
}

describe('Go to Super from the editor', () => {
  test('asks the server for the declaration that holds the caret', async () => {
    const e = editor({ active: caret(CIRCLE), answer: supers(at(SHAPE, 3)) });

    await e.goToSuper();

    assert.deepEqual(e.requests, [
      {
        textDocument: { uri: CIRCLE },
        positions: [{ line: 6, character: 20 }],
        enclosing: true,
      },
    ]);
  });

  test('a method with one super method shows it', async () => {
    const e = editor({ active: caret(CIRCLE), answer: supers(at(SHAPE, 3)) });

    await e.goToSuper();

    assert.deepEqual(e.shown, [
      { locations: [at(SHAPE, 3)], noResultsMessage: 'No super declarations found' },
    ]);
  });

  test('a class with several supers shows all of them in the order of the server', async () => {
    const targets = [at(SHAPE, 1), at(NAMED, 2)];
    const e = editor({ active: caret(CIRCLE, 2), answer: supers(...targets) });

    await e.goToSuper();

    assert.deepEqual(e.shown[0]?.locations, targets);
  });

  test('a declaration without supers shows the not-found message', async () => {
    const e = editor({ active: caret(CIRCLE), answer: supers() });

    await e.goToSuper();

    assert.deepEqual(e.shown, [{ locations: [], noResultsMessage: 'No super declarations found' }]);
  });

  test('an answer without an entry shows the not-found message', async () => {
    const e = editor({ active: caret(CIRCLE), answer: [] });

    await e.goToSuper();

    assert.deepEqual(e.shown, [{ locations: [], noResultsMessage: 'No super declarations found' }]);
  });

  test('without an active editor nothing is asked', async () => {
    const e = editor({ answer: supers(at(SHAPE, 3)) });

    await e.goToSuper();

    assert.deepEqual(e.requests, []);
    assert.deepEqual(e.shown, []);
  });

  test('an answer for a document the user has left is dropped', async () => {
    const e = editor({
      active: caret(CIRCLE),
      answer: supers(at(SHAPE, 3)),
      activeAfterAnswer: caret(NAMED),
    });

    await e.goToSuper();

    assert.deepEqual(e.shown, []);
  });

  test('an answer for a caret the user has moved is dropped', async () => {
    const e = editor({
      active: caret(CIRCLE, 6),
      answer: supers(at(SHAPE, 3)),
      activeAfterAnswer: caret(CIRCLE, 9),
    });

    await e.goToSuper();

    assert.deepEqual(e.shown, []);
  });

  test('a request without an answer shows nothing', async () => {
    const e = editor({ active: caret(CIRCLE), answer: undefined });

    await e.goToSuper();

    assert.deepEqual(e.shown, []);
  });
});

interface MenuItem {
  command: string;
  when?: string;
}

interface Manifest {
  contributes: {
    commands?: { command: string; title: string }[];
    menus?: Record<string, MenuItem[] | undefined>;
  };
}

const readManifest = (path: string): Manifest =>
  JSON.parse(readFileSync(new URL(path, import.meta.url), 'utf8')) as Manifest;

const JVM_PRODUCTS = [
  '../../kotlin-vscode/package.json',
  '../../../intellij-vscode/intellij-server/package.json',
  '../../../intellij-vscode/intellij-server-experimental/package.json',
];
/**
 * `check-metadata-sync.mjs` copies the command into these products too.
 * Go by GoLand has the command under its own ID: `goland-server/src/manifest.test.ts` checks it.
 */
const OTHER_PRODUCTS = ['../../../intellij-vscode/datagrip-server/package.json'];

describe('"Go to Super" in the product manifests', () => {
  test('a JVM product shows Go to Super for the languages its server answers', () => {
    for (const path of JVM_PRODUCTS) {
      const languages = path.includes('kotlin-vscode') ? 'kotlin' : '/^(java|kotlin)$/';
      const menus = readManifest(path).contributes.menus;
      for (const menu of ['commandPalette', 'editor/context']) {
        const item = menus?.[menu]?.find((entry) => entry.command === GO_TO_SUPER_COMMAND);
        assert.ok(item?.when?.includes(languages), `${path} ${menu}`);
        assert.ok(!item?.when?.includes('java') || languages !== 'kotlin', `${path} ${menu}`);
      }
    }
  });

  test('another product hides Go to Super', () => {
    for (const path of OTHER_PRODUCTS) {
      const menus = readManifest(path).contributes.menus;
      const item = menus?.commandPalette?.find((entry) => entry.command === GO_TO_SUPER_COMMAND);
      assert.equal(item?.when, 'false', path);
      assert.notEqual(
        menus?.['editor/context']?.some((entry) => entry.command === GO_TO_SUPER_COMMAND),
        true,
        path,
      );
    }
  });
});
