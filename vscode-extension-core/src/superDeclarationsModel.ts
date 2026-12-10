// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import type {
  Location,
  Position,
  TextDocumentIdentifier,
  TextDocumentPositionParams,
} from 'vscode-languageclient/node';

export const GO_TO_SUPER_COMMAND = 'jetbrains.editor.goToSuper';

/** The IDE wording. */
const NO_SUPER_DECLARATIONS_MESSAGE = 'No super declarations found';

/** Mirrors the server's `SuperDeclarationsParams`. With `enclosing`, a position may lie anywhere inside a declaration. */
export interface SuperDeclarationsParams {
  textDocument: TextDocumentIdentifier;
  positions: Position[];
  enclosing: boolean;
}

/** Mirrors the server's `SuperDeclarationsEntry`: the direct super declarations of the declaration at one position. */
export interface SuperDeclarationsEntry {
  targets: SuperDeclarationTarget[];
}

/** Mirrors the server's `SuperDeclarationTarget`. The `location` covers the name of the target. */
export interface SuperDeclarationTarget {
  location: Location;
  implements: boolean;
}

export interface GoToSuperEditor {
  /** The caret of the active editor; `undefined` without one. */
  activeTarget(): TextDocumentPositionParams | undefined;
  /** One entry per position, in order; `undefined` when the request failed and the editor has reported it. */
  superDeclarations(params: SuperDeclarationsParams): Promise<SuperDeclarationsEntry[] | undefined>;
  /** Opens one location, offers several, and shows `noResultsMessage` at the caret for none. */
  showLocations(options: { locations: Location[]; noResultsMessage: string }): Promise<void>;
}

/** Goes to the super declarations of the method or class that holds the caret. */
export async function goToSuper(editor: GoToSuperEditor): Promise<void> {
  const target = editor.activeTarget();
  if (!target) return;
  const entries = await editor.superDeclarations({
    textDocument: target.textDocument,
    positions: [target.position],
    enclosing: true,
  });
  // The user may have moved on while the server searched; the answer is for the old caret only.
  if (!entries || !sameTarget(editor.activeTarget(), target)) return;
  await editor.showLocations({
    locations: (entries[0]?.targets ?? []).map((superDeclaration) => superDeclaration.location),
    noResultsMessage: NO_SUPER_DECLARATIONS_MESSAGE,
  });
}

function sameTarget(
  a: TextDocumentPositionParams | undefined,
  b: TextDocumentPositionParams,
): boolean {
  return (
    a !== undefined &&
    a.textDocument.uri === b.textDocument.uri &&
    a.position.line === b.position.line &&
    a.position.character === b.position.character
  );
}
