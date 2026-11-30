// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.

/** The wire shape of the DAP messages [DapCapabilitySessions] reads the capability from. */
interface DapResponseMessage {
  type?: string;
  command?: string;
  success?: boolean;
  body?: Record<string, unknown>;
}

/**
 * Which running IntelliJ sessions declare the `initialize` capability [capability], in the order they initialized. A
 * debug adapter tracker hands every message the adapter sends to [read]; [S] is VS Code's `DebugSession`, a test
 * passes plain objects. A session is known from its `initialize` response until [forget]. A failed `initialize`, or a
 * server too old to declare the capability, means the session does not support it.
 */
export class DapCapabilitySessions<S extends { readonly id: string }> {
  private readonly sessions = new Map<string, { session: S; supported: boolean }>();

  constructor(private readonly capability: string) {}

  /** Records the capability of [session] when [message] is its `initialize` response; answers whether it was. */
  read(session: S, message: unknown): boolean {
    const { type, command, success, body } = (message ?? {}) as DapResponseMessage;
    if (type !== 'response' || command !== 'initialize') return false;
    this.sessions.delete(session.id);
    this.sessions.set(session.id, {
      session,
      supported: success === true && body?.[this.capability] === true,
    });
    return true;
  }

  forget(sessionId: string): void {
    this.sessions.delete(sessionId);
  }

  /** Whether [sessionId] is known: it initialized and has not ended. */
  has(sessionId: string): boolean {
    return this.sessions.has(sessionId);
  }

  /** The known session [sessionId], whether it supports the capability or not. */
  get(sessionId: string | undefined): S | undefined {
    return sessionId === undefined ? undefined : this.sessions.get(sessionId)?.session;
  }

  supports(sessionId: string | undefined): boolean {
    return sessionId !== undefined && this.sessions.get(sessionId)?.supported === true;
  }

  anySupported(): boolean {
    return this.capableSessions().length > 0;
  }

  /** Every session that supports the capability, in the order they initialized. */
  capableSessions(): S[] {
    return [...this.sessions.values()]
      .filter((entry) => entry.supported)
      .map((entry) => entry.session);
  }
}
