// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import {
  commands,
  debug,
  type DebugSession,
  type ExtensionContext,
  type TextDocumentContentProvider,
  Uri,
  window,
  workspace,
} from 'vscode';
import { DapCapabilitySessions } from './dapCapabilities';
import {
  THREAD_DUMP_CAPABILITY,
  THREAD_DUMP_COMMAND,
  THREAD_DUMP_REQUEST,
  THREAD_DUMP_SCHEME,
  THREAD_DUMP_SUPPORTED_CONTEXT,
  threadDumpErrorText,
  threadDumpPath,
  threadDumpSessionId,
  threadDumpText,
} from './threadDumpModel';

const GONE_TEXT = 'This thread dump is no longer available. Get a new one from the debug session.';

/**
 * "Get Thread Dump" for the IntelliJ debug sessions of [debugTypes] (see `threadDumpModel.ts` for the logic). A
 * tracker reads each session's `initialize` response for `supportsThreadDumpRequest`, which only the JVM adapter
 * sets; the command shows in the Command Palette and the Call Stack context menu for the focused session that has
 * it. The command acts on the Call Stack element it was run on, else on the focused session, sends
 * `intellij/threadDump`, which the server serves paused or running, and opens the text in a read-only tab. The text
 * lives in memory until its tab closes.
 */
export function registerThreadDump(context: ExtensionContext, debugTypes: Iterable<string>): void {
  const capabilities = new DapCapabilitySessions<DebugSession>(THREAD_DUMP_CAPABILITY);
  // The text of each open dump, by URI.
  const dumps = new Map<string, string>();
  // Two dumps in the same second get different URIs, so the second does not show the first's cached document.
  let dumpCount = 0;

  const refreshContext = () =>
    void commands.executeCommand(
      'setContext',
      THREAD_DUMP_SUPPORTED_CONTEXT,
      capabilities.supports(debug.activeDebugSession?.id),
    );

  const trackerFactory = {
    createDebugAdapterTracker: (session: DebugSession) => ({
      onDidSendMessage: (message: unknown) => {
        if (capabilities.read(session, message)) refreshContext();
      },
    }),
  };
  for (const type of debugTypes) {
    context.subscriptions.push(debug.registerDebugAdapterTrackerFactory(type, trackerFactory));
  }

  const provider: TextDocumentContentProvider = {
    provideTextDocumentContent: (uri) => dumps.get(uri.toString()) ?? GONE_TEXT,
  };

  const getThreadDump = async (...args: unknown[]): Promise<void> => {
    const session = capabilities.get(threadDumpSessionId(...args) ?? debug.activeDebugSession?.id);
    if (session === undefined || !capabilities.supports(session.id)) {
      void window.showInformationMessage('The debug session cannot get a thread dump');
      return;
    }
    let text: string;
    try {
      text = threadDumpText(await session.customRequest(THREAD_DUMP_REQUEST, {}));
    } catch (error) {
      const message = threadDumpErrorText(error);
      if (message !== undefined) void window.showErrorMessage(message);
      return;
    }
    const uri = Uri.from({
      scheme: THREAD_DUMP_SCHEME,
      path: threadDumpPath(session.name, new Date()),
      query: String(++dumpCount),
    });
    dumps.set(uri.toString(), text);
    await window.showTextDocument(await workspace.openTextDocument(uri), { preview: false });
  };

  context.subscriptions.push(
    workspace.registerTextDocumentContentProvider(THREAD_DUMP_SCHEME, provider),
    workspace.onDidCloseTextDocument((document) => {
      if (document.uri.scheme === THREAD_DUMP_SCHEME) dumps.delete(document.uri.toString());
    }),
    commands.registerCommand(THREAD_DUMP_COMMAND, getThreadDump),
    debug.onDidChangeActiveDebugSession(() => refreshContext()),
    debug.onDidTerminateDebugSession((session) => {
      capabilities.forget(session.id);
      refreshContext();
    }),
  );
  refreshContext();
}
