// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import type { CancellationToken } from 'vscode';
import { type JvmTestRunSink, runTestsOnServer } from './jvmBuildToolRun';
import type { JvmTestRunRequest } from './jvmTestProtocol';

type Client = Parameters<typeof runTestsOnServer>[0];

const TOKEN = { isCancellationRequested: false } as CancellationToken;

const requestOf = (runId: string): JvmTestRunRequest => ({
  runId,
  file: 'file:///project/app/testSrc/apptest/MainTest.java',
  tests: ['apptest.MainTest'],
});

function sinkOf(calls: string[], name: string): JvmTestRunSink {
  return {
    output: (text) => calls.push(`${name} output ${text}`),
    debugger: (host, port) => calls.push(`${name} debugger ${host}:${port}`),
  };
}

/** A client that records its handlers and its requests, and answers a request with what [answer] gives. */
function clientOf(answer: (request: JvmTestRunRequest, token: unknown) => Promise<unknown>) {
  const handlers = new Map<string, (params: unknown) => void>();
  const subscriptions: string[] = [];
  const commands: string[] = [];
  const client = {
    onNotification: (method: string, handler: (params: unknown) => void) => {
      subscriptions.push(method);
      handlers.set(method, handler);
    },
    sendRequest: (
      method: string,
      params: { command: string; arguments: [JvmTestRunRequest] },
      token: unknown,
    ) => {
      commands.push(`${method} ${params.command}`);
      return answer(params.arguments[0], token);
    },
  } as unknown as Client;
  const notify = (method: string, params: unknown): void => handlers.get(method)?.(params);
  return { client, notify, subscriptions, commands };
}

describe('runTestsOnServer', () => {
  test('sends the run as a server command with the token of the run, and answers the exit code', async () => {
    const tokens: unknown[] = [];
    const { client, commands } = clientOf((_, token) => {
      tokens.push(token);
      return Promise.resolve({ exitCode: 1 });
    });

    const response = await runTestsOnServer(client, requestOf('a'), sinkOf([], 'a'), TOKEN);

    assert.deepEqual(response, { exitCode: 1 });
    assert.deepEqual(commands, ['workspace/executeCommand intellij.jvm.runTests']);
    assert.deepEqual(tokens, [TOKEN]);
  });

  test('gives each notification to the run that it names, for the time of that run', async () => {
    const calls: string[] = [];
    const output = 'intellij/testRunOutput';
    const { client, notify } = clientOf(({ runId }) => {
      notify(output, { runId, text: `of ${runId}` });
      notify(output, { runId: 'other', text: 'of nobody' });
      notify('intellij/testRunDebugger', { runId, host: '127.0.0.1', port: 5005 });
      return Promise.resolve({ exitCode: 0 });
    });

    await runTestsOnServer(client, requestOf('a'), sinkOf(calls, 'a'), TOKEN);
    notify(output, { runId: 'a', text: 'after the run' });
    await runTestsOnServer(client, requestOf('b'), sinkOf(calls, 'b'), TOKEN);

    assert.deepEqual(calls, [
      'a output of a',
      'a debugger 127.0.0.1:5005',
      'b output of b',
      'b debugger 127.0.0.1:5005',
    ]);
  });

  // A client keeps one handler for each notification, and a second handler replaces the first.
  test('subscribes to the notifications once for each client', async () => {
    const first = clientOf(() => Promise.resolve({ exitCode: 0 }));
    const second = clientOf(() => Promise.resolve({ exitCode: 0 }));

    await runTestsOnServer(first.client, requestOf('a'), sinkOf([], 'a'), TOKEN);
    await runTestsOnServer(first.client, requestOf('b'), sinkOf([], 'b'), TOKEN);
    await runTestsOnServer(second.client, requestOf('c'), sinkOf([], 'c'), TOKEN);

    const methods = ['intellij/testRunOutput', 'intellij/testRunDebugger'];
    assert.deepEqual(first.subscriptions, methods);
    assert.deepEqual(second.subscriptions, methods);
  });

  test('stops listening for a run that the server fails', async () => {
    const calls: string[] = [];
    const { client, notify } = clientOf(() => Promise.reject(new Error('Request cancelled')));

    await assert.rejects(
      runTestsOnServer(client, requestOf('a'), sinkOf(calls, 'a'), TOKEN),
      /Request cancelled/,
    );
    notify('intellij/testRunOutput', { runId: 'a', text: 'late' });

    assert.deepEqual(calls, []);
  });
});
