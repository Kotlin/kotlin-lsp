// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { DapCapabilitySessions } from './dapCapabilities';

const HOT_SWAP = 'supportsHotSwapRequest';

describe('DapCapabilitySessions', () => {
  const initialize = (body: unknown, success = true) => ({
    type: 'response',
    command: 'initialize',
    success,
    body,
  });
  const session = (id: string) => ({ id });

  test('reads the capability it was made for from the initialize response', () => {
    const read = (message: unknown) => {
      const sessions = new DapCapabilitySessions(HOT_SWAP);
      return sessions.read(session('a'), message) ? sessions.supports('a') : undefined;
    };
    assert.equal(read(initialize({ supportsHotSwapRequest: true })), true);
    assert.equal(read(initialize({ supportsHotSwapRequest: false })), false);
    // An older server has no such capability: the session is known and cannot reload.
    assert.equal(read(initialize({ supportsThreadDumpRequest: true })), false);
    assert.equal(read(initialize(undefined)), false);
    assert.equal(read(initialize({ supportsHotSwapRequest: true }, false)), false);
  });

  test('every other message says nothing', () => {
    const sessions = new DapCapabilitySessions(HOT_SWAP);
    assert.equal(sessions.read(session('a'), { type: 'event', event: 'output', body: {} }), false);
    assert.equal(
      sessions.read(session('a'), { type: 'response', command: 'launch', success: true }),
      false,
    );
    assert.equal(sessions.read(session('a'), undefined), false);
    assert.equal(sessions.get('a'), undefined);
  });

  test('tracks the capability and the session per session id', () => {
    const sessions = new DapCapabilitySessions<{ id: string }>(HOT_SWAP);
    const a = session('a');
    const b = session('b');
    assert.equal(sessions.supports(undefined), false);
    assert.equal(sessions.get(undefined), undefined);
    sessions.read(a, initialize({ supportsHotSwapRequest: true }));
    sessions.read(b, initialize({}));
    assert.equal(sessions.supports('a'), true);
    assert.equal(sessions.supports('b'), false);
    assert.equal(sessions.supports('c'), false);
    assert.equal(sessions.get('a'), a);
    assert.equal(sessions.get('b'), b, 'a session without the capability is known too');
    assert.equal(sessions.has('b'), true);
    assert.equal(sessions.has('c'), false);
    assert.equal(sessions.anySupported(), true);
    sessions.forget('a');
    assert.equal(sessions.supports('a'), false);
    assert.equal(sessions.get('a'), undefined);
    assert.equal(sessions.has('a'), false);
    assert.equal(sessions.anySupported(), false);
  });

  // Like IntelliJ, a reload goes to every debug session, not only the focused one.
  test('the capable sessions are every session that supports it, in initialize order', () => {
    const sessions = new DapCapabilitySessions<{ id: string }>(HOT_SWAP);
    const capable = initialize({ supportsHotSwapRequest: true });
    const ids = () => sessions.capableSessions().map((entry) => entry.id);
    assert.deepEqual(ids(), []);
    sessions.read(session('a'), capable);
    sessions.read(session('b'), initialize({}));
    sessions.read(session('c'), capable);
    assert.deepEqual(ids(), ['a', 'c']);
    sessions.read(session('a'), capable);
    assert.deepEqual(ids(), ['c', 'a'], 'a restarted session goes last');
    sessions.forget('c');
    assert.deepEqual(ids(), ['a']);
  });

  test('another capability name reads another field', () => {
    const sessions = new DapCapabilitySessions('supportsThreadDumpRequest');
    sessions.read(session('a'), initialize({ supportsHotSwapRequest: true }));
    sessions.read(session('b'), initialize({ supportsThreadDumpRequest: true }));
    assert.equal(sessions.supports('a'), false);
    assert.equal(sessions.supports('b'), true);
  });
});
