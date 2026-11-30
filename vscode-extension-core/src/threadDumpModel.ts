// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import { errorMessage } from './buildTaskModel';
import { STOPPED_SESSION_ERROR } from './hotSwapModel';

/**
 * "Get Thread Dump" with the editor taken out (see `threadDump.ts` for the wiring): the wire shape of the server's
 * `intellij/threadDump` DAP request, the session the command acts on, and the name of the tab that shows the dump.
 */

/** The custom DAP request; see the server's `ThreadDumpRequest` (`platform/dap/protocol/.../ThreadDump.kt`). */
export const THREAD_DUMP_REQUEST = 'intellij/threadDump';

/** The `initialize` capability a server that serves [THREAD_DUMP_REQUEST] sets. */
export const THREAD_DUMP_CAPABILITY = 'supportsThreadDumpRequest';

export const THREAD_DUMP_COMMAND = 'jetbrains.debug.threadDump';

/** The context key the command shows on: the focused session can dump its threads. */
export const THREAD_DUMP_SUPPORTED_CONTEXT = 'jetbrains.debug.threadDumpSupported';

/** The URI scheme of the read-only tabs that show a dump. */
export const THREAD_DUMP_SCHEME = 'intellij-thread-dump';

/**
 * The text of the answer [body] of [THREAD_DUMP_REQUEST], `{ text }`. Throws when the body has no text, so the
 * caller shows that as any other failure.
 */
export function threadDumpText(body: unknown): string {
  const text = (body as { text?: unknown } | undefined)?.text;
  if (typeof text !== 'string') throw new Error('the debug adapter sent no thread dump');
  return text;
}

/**
 * The session id of the Call Stack element the command was run on, or `undefined` when it was run from the Command
 * Palette. The Call Stack menu passes the clicked value first (a session id, a thread id or a frame's source) and the
 * context `{ sessionId, threadId?, frameId? }` second, so this takes the first argument that has a string
 * `sessionId`; a bare string is not taken as a session id.
 */
export function threadDumpSessionId(...args: unknown[]): string | undefined {
  for (const arg of args) {
    const sessionId = (arg as { sessionId?: unknown } | null | undefined)?.sessionId;
    if (typeof sessionId === 'string') return sessionId;
  }
  return undefined;
}

/**
 * What the client shows when the request failed, or `undefined` when the session stopped before it answered: the
 * user stopped it.
 */
export function threadDumpErrorText(error: unknown): string | undefined {
  const message = errorMessage(error);
  if (message === STOPPED_SESSION_ERROR) return undefined;
  return `Cannot get the thread dump: ${message}`;
}

/**
 * The URI path of the tab with the dump of [sessionName] taken [at] (local time); VS Code shows its last segment as
 * the tab title. A path separator in the name would cut the title, so it becomes `-`.
 */
export function threadDumpPath(sessionName: string, at: Date): string {
  const time = [at.getHours(), at.getMinutes(), at.getSeconds()]
    .map((part) => String(part).padStart(2, '0'))
    .join(':');
  return `/Thread Dump of ${sessionName.replace(/[/\\]/g, '-')} at ${time}`;
}
