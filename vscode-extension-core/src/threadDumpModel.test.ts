// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, test } from 'node:test';
import {
  THREAD_DUMP_COMMAND,
  THREAD_DUMP_SUPPORTED_CONTEXT,
  threadDumpErrorText,
  threadDumpPath,
  threadDumpSessionId,
  threadDumpText,
} from './threadDumpModel';

describe('threadDumpText', () => {
  test('reads the text of the answer', () => {
    assert.equal(threadDumpText({ text: '"main" prio=5\n' }), '"main" prio=5\n');
    assert.equal(threadDumpText({ text: '' }), '');
  });

  test('an answer without text fails', () => {
    for (const body of [undefined, null, {}, { text: 1 }]) {
      assert.throws(() => threadDumpText(body), /the debug adapter sent no thread dump/);
    }
  });
});

describe('threadDumpSessionId', () => {
  test('reads the session of the Call Stack element', () => {
    assert.equal(threadDumpSessionId({ sessionId: 's1' }), 's1');
    assert.equal(threadDumpSessionId({ sessionId: 's1', threadId: 1, frameId: 2 }), 's1');
  });

  test('the Call Stack menu passes the clicked value first and the context second', () => {
    assert.equal(threadDumpSessionId('s2', { sessionId: 's2' }), 's2');
    assert.equal(threadDumpSessionId(7, { sessionId: 's2', threadId: 7 }), 's2');
    assert.equal(threadDumpSessionId('A.java', { sessionId: 's2', threadId: 7, frameId: 3 }), 's2');
  });

  test('a bare string is not a session id', () => {
    assert.equal(threadDumpSessionId('A.java'), undefined);
    assert.equal(threadDumpSessionId('s1', 7), undefined);
  });

  test('the Command Palette passes no session', () => {
    assert.equal(threadDumpSessionId(), undefined);
    assert.equal(threadDumpSessionId(null), undefined);
    assert.equal(threadDumpSessionId(undefined), undefined);
    assert.equal(threadDumpSessionId(''), undefined);
    assert.equal(threadDumpSessionId({ sessionId: 1 }), undefined);
  });
});

describe('threadDumpErrorText', () => {
  test('names the failure', () => {
    assert.equal(
      threadDumpErrorText(new Error('the VM is gone')),
      'Cannot get the thread dump: the VM is gone',
    );
  });

  test('a stopped session shows nothing', () => {
    assert.equal(threadDumpErrorText(new Error('canceled')), undefined);
  });
});

describe('threadDumpPath', () => {
  test('names the session and the local time', () => {
    assert.equal(
      threadDumpPath('Main', new Date(2026, 11, 1, 9, 5, 7)),
      '/Thread Dump of Main at 09:05:07',
    );
  });

  test('a path separator in the session name does not cut the title', () => {
    assert.equal(
      threadDumpPath('app/server\\main', new Date(2026, 11, 1, 23, 59, 0)),
      '/Thread Dump of app-server-main at 23:59:00',
    );
  });
});

interface MenuItem {
  command: string;
  when?: string;
}

interface Manifest {
  contributes: {
    commands?: Array<{ command: string; title?: string }>;
    menus?: Record<string, MenuItem[] | undefined>;
  };
}

const readManifest = (path: string): Manifest =>
  JSON.parse(readFileSync(new URL(path, import.meta.url), 'utf8')) as Manifest;

const menuItem = (path: string, menu: string): MenuItem | undefined =>
  readManifest(path).contributes.menus?.[menu]?.find(
    (entry) => entry.command === THREAD_DUMP_COMMAND,
  );

/** The products whose server runs JVM debug sessions. */
const JVM_PRODUCTS = [
  '../../kotlin-vscode/package.json',
  '../../../intellij-vscode/intellij-server/package.json',
  '../../../intellij-vscode/intellij-server-experimental/package.json',
];

/**
 * `check-metadata-sync.mjs` copies the command into these products too; they run no JVM debug session.
 * Go by GoLand has the command under its own ID: `goland-server/src/manifest.test.ts` checks it.
 */
const OTHER_PRODUCTS = ['../../../intellij-vscode/datagrip-server/package.json'];

describe('"Get Thread Dump" in the product manifests', () => {
  test('every product contributes the command', () => {
    for (const path of [...JVM_PRODUCTS, ...OTHER_PRODUCTS]) {
      const command = readManifest(path).contributes.commands?.find(
        (entry) => entry.command === THREAD_DUMP_COMMAND,
      );
      // The category is the product's brand, which `check-metadata-sync.mjs` writes.
      assert.equal(command?.title, 'Get Thread Dump', path);
    }
  });

  test('a product without JVM debug sessions hides the copied command from the Command Palette', () => {
    for (const path of OTHER_PRODUCTS) {
      assert.equal(menuItem(path, 'commandPalette')?.when, 'false', path);
    }
  });

  test('the Command Palette offers the command while an IntelliJ session that can dump is debugged', () => {
    for (const path of JVM_PRODUCTS) {
      assert.equal(
        menuItem(path, 'commandPalette')?.when,
        `inDebugMode && debugType =~ /^intellij_/ && ${THREAD_DUMP_SUPPORTED_CONTEXT}`,
        path,
      );
    }
  });

  test('the Call Stack context menu offers the command for an IntelliJ session that can dump', () => {
    for (const path of JVM_PRODUCTS) {
      assert.equal(
        menuItem(path, 'debug/callstack/context')?.when,
        `debugType =~ /^intellij_/ && ${THREAD_DUMP_SUPPORTED_CONTEXT}`,
        path,
      );
    }
  });
});
