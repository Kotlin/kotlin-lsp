// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import * as path from 'node:path';
import {
  commands,
  ExtensionContext,
  Position,
  Range,
  Selection,
  SnippetString,
  Uri,
  window,
  workspace,
} from 'vscode';
import {
  ApplyWorkspaceEditParams,
  ApplyWorkspaceEditRequest,
  ApplyWorkspaceEditResult,
  CancellationToken,
  CreateFile,
  ResponseError,
} from 'vscode-languageclient/node';
import { getLspClient } from './lspClient';

/** The files that an edit of the server creates while the client applies it. */
const serverCreatedFiles = new Set<string>();

/**
 * Applies an edit of the server. A file that it creates gets its text from the same edit, after the file is created, so it is not
 * offered a template: the template would be written into the text of the server.
 */
export async function applyServerEdit(
  params: ApplyWorkspaceEditParams,
  next: ApplyWorkspaceEditRequest.HandlerSignature,
): Promise<ApplyWorkspaceEditResult | ResponseError<void>> {
  const createdFiles = (params.edit.documentChanges ?? [])
    .filter((change): change is CreateFile => 'kind' in change && change.kind === 'create')
    .map((change) => Uri.parse(change.uri).toString());
  createdFiles.forEach((file) => serverCreatedFiles.add(file));
  try {
    return await next(params, CancellationToken.None);
  } finally {
    createdFiles.forEach((file) => serverCreatedFiles.delete(file));
  }
}

export function registerFileTemplates(context: ExtensionContext): void {
  context.subscriptions.push(
    workspace.onDidCreateFiles(async (event) => {
      if (event.files.length === 1 && !serverCreatedFiles.has(event.files[0].toString())) {
        await handleFileCreated(event.files[0]);
      }
    }),
  );
}

async function handleFileCreated(fileUri: Uri): Promise<void> {
  try {
    const client = getLspClient();
    if (client === undefined || client.initializeResult === undefined) return;
    const document = await workspace.openTextDocument(fileUri);
    if (document.getText()) return;
    await window.showTextDocument(document);

    const languageId = document.languageId;
    const config = workspace.getConfiguration('jetbrains.templates', fileUri);
    // A file with a fixed role, such as `module-info.java`, has its own templates under its file name.
    const templates =
      config.get<Record<string, string>>(path.basename(fileUri.path)) ??
      config.get<Record<string, string>>(languageId);
    if (templates === undefined) return;

    const templateKeys = Object.keys(templates);
    if (templateKeys.length === 0) return;

    const selectedTemplate =
      templateKeys.length === 1
        ? templateKeys[0]
        : await window.showQuickPick(templateKeys, {
            placeHolder: 'Select a file template',
          });

    if (!selectedTemplate) return;

    const template = templates[selectedTemplate];

    const content = await client.sendRequest('workspace/executeCommand', {
      command: 'interpolateFileTemplate',
      arguments: [fileUri.toString(), template],
    });
    if (content && typeof content === 'string') {
      const contentWithFixedCaret = content.replace('|', '$0');
      const textEditor = await window.showTextDocument(document);
      await textEditor.insertSnippet(new SnippetString(contentWithFixedCaret));

      // Store caret position before formatting
      await commands.executeCommand('editor.action.formatDocument');

      // Adjust caret position after formatting
      const caretLine = textEditor.selection.active.line;
      const currentLine = textEditor.document.lineAt(
        Math.min(caretLine, textEditor.document.lineCount - 1),
      );
      if (currentLine.lineNumber > 0 && currentLine.text.length === 0) {
        await textEditor.edit((editBuilder) => {
          editBuilder.delete(
            new Range(currentLine.range.start, currentLine.rangeIncludingLineBreak.end),
          );
        });
        const previousLine = textEditor.document.lineAt(currentLine.lineNumber - 1);
        const endOfPreviousLine = new Position(previousLine.lineNumber, previousLine.text.length);
        textEditor.selection = new Selection(endOfPreviousLine, endOfPreviousLine);
        await commands.executeCommand('type', { text: '\n' });
      }
    }
  } catch (error) {
    console.error('Error handling file creation:', error);
  }
}
