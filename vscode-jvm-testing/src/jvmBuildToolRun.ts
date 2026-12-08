// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import { type CancellationToken, debug, workspace } from 'vscode';
import type { getLspClient } from '@jetbrains/vscode-extension-core';
import type { TestRunInput } from '@jetbrains/vscode-testing';
import {
  type JvmTestRunDebugger,
  type JvmTestRunOutput,
  type JvmTestRunRequest,
  type JvmTestRunResponse,
  RUN_TESTS_COMMAND,
  TEST_RUN_DEBUGGER_NOTIFICATION,
  TEST_RUN_OUTPUT_NOTIFICATION,
} from './jvmTestProtocol';

/** What the server sends during one run of tests with the build tool. */
export interface JvmTestRunSink {
  output(text: string): void;
  debugger(host: string, port: number): void;
}

/** Routes the notifications of the server to the run that they belong to. A run listens for the time it runs. */
class JvmTestRunRouter {
  private readonly sinks = new Map<string, JvmTestRunSink>();

  /** Registers [sink] for the notifications of [runId]. The returned function removes it. */
  listen(runId: string, sink: JvmTestRunSink): () => void {
    this.sinks.set(runId, sink);
    return () => {
      if (this.sinks.get(runId) === sink) this.sinks.delete(runId);
    };
  }

  output({ runId, text }: JvmTestRunOutput): void {
    this.sinks.get(runId)?.output(text);
  }

  debugger({ runId, host, port }: JvmTestRunDebugger): void {
    this.sinks.get(runId)?.debugger(host, port);
  }
}

type LspClient = NonNullable<ReturnType<typeof getLspClient>>;

const router = new JvmTestRunRouter();
// A client keeps one handler for each notification, so all runs of a client share the handlers.
const subscribed = new WeakSet<LspClient>();

/** Runs [request] on the server and gives its notifications to [sink]. [token] cancels the run. */
export async function runTestsOnServer(
  client: LspClient,
  request: JvmTestRunRequest,
  sink: JvmTestRunSink,
  token: CancellationToken,
): Promise<JvmTestRunResponse> {
  if (!subscribed.has(client)) {
    subscribed.add(client);
    client.onNotification(TEST_RUN_OUTPUT_NOTIFICATION, (output: JvmTestRunOutput) =>
      router.output(output),
    );
    client.onNotification(TEST_RUN_DEBUGGER_NOTIFICATION, (address: JvmTestRunDebugger) =>
      router.debugger(address),
    );
  }
  const stop = router.listen(request.runId, sink);
  try {
    return (await client.sendRequest(
      'workspace/executeCommand',
      { command: RUN_TESTS_COMMAND, arguments: [request] },
      token,
    )) as JvmTestRunResponse;
  } finally {
    stop();
  }
}

/** Attaches a debugger to the test JVM at [host]:[port]. The answer is false when the debug session did not start. */
export type JvmTestDebuggerAttach = (
  input: TestRunInput,
  host: string,
  port: number,
) => Thenable<boolean>;

export const attachDebugger: JvmTestDebuggerAttach = ({ group, run }, host, port) =>
  debug.startDebugging(
    workspace.getWorkspaceFolder(group.uri),
    { type: 'intellij_debugger', request: 'attach', name: group.name, hostName: host, port },
    { testRun: run },
  );
