// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import * as path from 'node:path';
import {
  commands,
  EventEmitter,
  type ExtensionContext,
  ExtensionMode,
  extensions,
  type LogOutputChannel,
  type OutputChannel,
  Uri,
  window,
  workspace,
} from 'vscode';
import { registerDecompiler, registerOpeningJars } from './decompiler';
import {
  buildInitializationOptions,
  type ClientFeatureFactory,
  getLspClient,
  initLspClient,
  markInitializationOptionsApplied,
  prefetchBundledServerLauncher,
  removeDownloadedServerLauncher,
  startLspClient,
  stopLspClient,
  withLspClientStartPending,
} from './lspClient';
import { LSPErrorCodes, RequestType, ResponseError } from 'vscode-languageclient/node';
import { registerStatusBarItem } from './statusBar';
import { registerGoToTestCommand } from './goToTest';
import { registerGoToRelatedTestsCommands } from './relatedTests';
import { registerGoToSuperCommand } from './superDeclarations';
import { registerDapServer } from './dap';
import { registerBuildTaskProvider } from './buildTask';
import { registerFileTemplates } from './fileTemplates';
import { promptReloadWindow } from './reloadWindow';
import { registerAutoReloadWorkspace } from './autoReloadWorkspace';
import { type ExtensionTestApi, extensionTestApi as createExtensionTestApi } from './testApi';
import { SERVER_BUNDLE_METADATA_FILE } from './serverBundleDownload';
import type { ServerRestartState } from './serverRestartState';
import { notifyObserver, reloadAndNotify, type ServerObservers } from './serverObservers';

export {
  createLspClientProvider,
  getLspClient,
  isExternalServerConfigured,
  onDidFinishWorkspaceImport,
  prepareBundledServerLauncher,
  reportActivationFailure,
  registerInitializationOptionsContributor,
  sendLspCommand,
  type InitializationOptionsContributor,
  type ClientFeatureFactory,
  type ServerLauncherPreparation,
  stopLspClient,
  subscribeToClientEvent,
  withLspClientStartPending,
} from './lspClient';
export {
  registerWorkspaceConfigurationHandler,
  type WorkspaceConfigurationSectionHandler,
} from './workspaceConfigurationMiddleware';
export { removeDownloadedServerBundle, serverBundleStoragePath } from './serverBundleDownload';
export { onDidPullDocumentData } from './middleware';
export {
  type WorkspaceImportPhase,
  type WorkspaceImportState,
  WorkspaceImportStateNotification,
  WorkspaceImportStateRequest,
} from './workspaceImport';
export type { ExtensionTestApi } from './testApi';
export { checkGeoRestricted } from './geoRestriction';
export { registerKotlinExtensionConflictHandler } from './kotlinExtensionConflict';
export { registerExtensionConflictNotification } from './extensionConflict';
export {
  registerStatusBarContribution,
  setStatusBarSuffix,
  type StatusBarContribution,
  type StatusBarContributionPresentation,
  type StatusBarContributionRegistration,
  type StatusBarSuffix,
} from './statusBar';

export { disconnectedServerStartupPhase } from './serverRestartState';
export type { ServerLaunch, ServerObservers } from './serverObservers';
export { promptReloadWindow } from './reloadWindow';
export { serverResolvesStackTraces } from './stackTrace';
export type { ServerRestartState } from './serverRestartState';

/** Returns the test API for the server of this extension. */
export function extensionTestApi(context: ExtensionContext): ExtensionTestApi | undefined {
  return createExtensionTestApi(context, () => getLspClient()?.initializeResult?.serverInfo);
}

export type ExtensionModule = (context: ExtensionContext) => void | Promise<void>;
export type EulaAcceptanceCheck = (context: ExtensionContext) => Promise<boolean>;
export type AcceptedEulaHashProvider = (context: ExtensionContext) => string | undefined;

const defaultCheckEulaAccepted: EulaAcceptanceCheck = async () => true;
const defaultGetAcceptedEulaHash: AcceptedEulaHashProvider = () => undefined;

export interface ActivationOptions {
  modules: ExtensionModule[];
  /** Creates additional features for each language client, including clients recreated after a restart. */
  clientFeatureFactories?: ClientFeatureFactory[];
  /** Defaults to false. */
  enableDecompiler?: boolean;
  /** Defaults to false. */
  enableDapServer?: boolean;
  checkEulaAccepted?: EulaAcceptanceCheck;
  getAcceptedEulaHash?: AcceptedEulaHashProvider;
  onServerRestartStateChanged?: (state: ServerRestartState) => void;
  /** The observers of the launches and the reloads of the server of this window. */
  serverObservers?: ServerObservers;
}

interface ExtensionPackageJson {
  displayName?: string;
}

let _context: ExtensionContext | undefined;
let _outputChannel: LogOutputChannel | undefined;
let _buildOutputChannel: OutputChannel | undefined;
let serverActivated = false;
let configuredServerObservers: ServerObservers = {};
const devCommandsRegistered = new WeakSet<ExtensionContext>();
const initializedExtensions = new WeakSet<ExtensionContext>();
const workspaceReloadedEmitter = new EventEmitter<void>();

export function getContext(): ExtensionContext {
  return _context!;
}

export function getOutputChannel(): LogOutputChannel {
  return _outputChannel!;
}

export function getBuildOutputChannel(): OutputChannel {
  return _buildOutputChannel!;
}

export function logInfo(text: string): void {
  if (_outputChannel) {
    _outputChannel.appendLine(text);
  } else {
    console.log(text);
  }
}

function registerExportWorkspaceToJsonCommand(context: ExtensionContext): void {
  context.subscriptions.push(
    commands.registerCommand('jetbrains.exportWorkspaceToJson', async () => {
      if (workspace.rootPath === undefined) {
        await window.showErrorMessage('No workspace opened');
        return;
      }
      const rootPath = workspace.rootPath as string;
      await commands.executeCommand('exportWorkspace', rootPath);
      const choice = await window.showInformationMessage(
        'Exported the workspace structure to workspace.json',
        'Open',
      );
      if (choice === 'Open') {
        const uri = Uri.file(path.join(rootPath, 'workspace.json'));
        const doc = await workspace.openTextDocument(uri);
        await window.showTextDocument(doc);
      }
    }),
  );
}

interface ReloadWorkspaceParams {
  initializationOptions: Record<string, unknown>;
}

const ReloadWorkspaceRequest = new RequestType<ReloadWorkspaceParams, null, void>(
  'intellij/reloadWorkspace',
);

export async function reloadWorkspace({
  showConfirmation = true,
}: { showConfirmation?: boolean } = {}): Promise<void> {
  const client = getLspClient();
  if (client === undefined || client.initializeResult === undefined) {
    await window.showErrorMessage('The language server is not running');
    return;
  }
  try {
    // Re-read settings now so changes (e.g. `intellij.projects`) take effect on reload.
    const initializationOptions = buildInitializationOptions();
    const onWorkspaceReloaded = configuredServerObservers.onWorkspaceReloaded;
    await reloadAndNotify({
      send: () => client.sendRequest(ReloadWorkspaceRequest, { initializationOptions }),
      apply: () => markInitializationOptionsApplied(initializationOptions),
      notify: () => {
        if (onWorkspaceReloaded === undefined) return;
        notifyObserver({
          name: 'onWorkspaceReloaded',
          call: () => onWorkspaceReloaded(initializationOptions, client),
          log: logInfo,
        });
      },
    });
    workspaceReloadedEmitter.fire();
    if (showConfirmation) await window.showInformationMessage('Workspace reloaded');
  } catch (e) {
    // `ServerCancelled` is the licensing gate's quiet refusal; the licensing UI explains it.
    if (
      e instanceof ResponseError &&
      (e.code === LSPErrorCodes.RequestCancelled || e.code === LSPErrorCodes.ServerCancelled)
    ) {
      return;
    }
    const message = e instanceof Error ? e.message : String(e);
    await window.showErrorMessage(`Failed to reload the workspace: ${message}`);
  }
}

export function revealBuildLog(): void {
  getBuildOutputChannel().show(true); // preserveFocus
  setTimeout(() => {
    void commands.executeCommand('workbench.action.output.action.scrollToBottom');
  }, 0);
}

function registerShowBuildLogCommand(context: ExtensionContext): void {
  context.subscriptions.push(
    commands.registerCommand('jetbrains.showBuildLog', () => revealBuildLog()),
  );
}

function registerReloadWorkspaceCommand(context: ExtensionContext): void {
  context.subscriptions.push(
    commands.registerCommand('jetbrains.kotlin.reloadWorkspace', () => reloadWorkspace()),
  );
}

export async function registerDevCommands(context: ExtensionContext): Promise<void> {
  if (devCommandsRegistered.has(context)) return;
  devCommandsRegistered.add(context);
  _context = context;
  const isThinExtension = await workspace.fs
    .stat(Uri.joinPath(context.extensionUri, SERVER_BUNDLE_METADATA_FILE))
    .then(
      () => true,
      () => false,
    );
  context.subscriptions.push(
    commands.registerCommand('jetbrains.dev.removeDownloadedLsp', async () => {
      if (!isThinExtension) {
        await window.showInformationMessage('This command is available only for thin extensions');
        return;
      }
      await removeDownloadedServerLauncher();
      await promptReloadWindow('The downloaded language server was removed');
    }),
  );
}

export async function initializeExtension(context: ExtensionContext): Promise<void> {
  if (initializedExtensions.has(context)) return;
  // The work of the activation before the server, such as an embedded tool, logs here too.
  initOutputChannel(context);
  await registerDevCommands(context);
  registerStatusBarItem();
  initializedExtensions.add(context);
  prefetchBundledServerLauncher();
}

export async function activateExtension(
  context: ExtensionContext,
  options: ActivationOptions,
): Promise<void> {
  _context = context;
  await initializeExtension(context);
  configuredServerObservers = options.serverObservers ?? {};
  const getAcceptedEulaHash: AcceptedEulaHashProvider =
    options.getAcceptedEulaHash ?? defaultGetAcceptedEulaHash;
  if (!serverActivated) {
    initOutputChannel(context);
  }

  const checkEulaAcceptedFn: EulaAcceptanceCheck =
    options.checkEulaAccepted ?? defaultCheckEulaAccepted;
  if (!(await checkEulaAcceptedFn(context))) {
    return;
  }

  await withLspClientStartPending(() =>
    activateAcceptedExtension(context, options, getAcceptedEulaHash, checkEulaAcceptedFn),
  );
}

async function activateAcceptedExtension(
  context: ExtensionContext,
  options: ActivationOptions,
  getAcceptedEulaHash: AcceptedEulaHashProvider,
  checkEulaAcceptedFn: EulaAcceptanceCheck,
): Promise<void> {
  // One-time contribution setup runs once per active extension context; the consent gate above
  // still runs on every activation attempt.
  if (!serverActivated) {
    const enableDecompiler = options.enableDecompiler ?? false;
    const enableDapServer = options.enableDapServer ?? false;

    if (enableDecompiler) {
      registerDecompiler(context);
      registerOpeningJars();
    }
    if (enableDapServer) {
      registerDapServer(context);
      // The build task is the compile step for launches that don't go through a build tool, so it is only
      // useful alongside the DAP server that consumes it as a `preLaunchTask`.
      registerBuildTaskProvider(context);
    }
    registerExportWorkspaceToJsonCommand(context);
    registerReloadWorkspaceCommand(context);
    registerAutoReloadWorkspace(context, {
      reloadWorkspace,
      onDidReloadWorkspace: workspaceReloadedEmitter.event,
    });
    registerShowBuildLogCommand(context);
    registerFileTemplates(context);
    registerGoToTestCommand(context);
    registerGoToRelatedTestsCommands(context);
    registerGoToSuperCommand(context);

    for (const module of options.modules) {
      await module(context);
    }

    initLspClient({
      getAcceptedEulaHash,
      checkEulaAccepted: () => checkEulaAcceptedFn(context),
      clientFeatureFactories: options.clientFeatureFactories,
      onServerRestartStateChanged: options.onServerRestartStateChanged,
      serverObservers: options.serverObservers,
    });
    serverActivated = true;
  }

  await startLspClient({ getAcceptedEulaHash });
}

export async function deactivateExtension(): Promise<void> {
  await stopLspClient();
  serverActivated = false;
  _context = undefined;
  _outputChannel = undefined;
  _buildOutputChannel = undefined;
}

function initOutputChannel(context: ExtensionContext): void {
  if (context.extensionMode === ExtensionMode.Test) {
    return;
  }
  if (_outputChannel !== undefined && _buildOutputChannel !== undefined) {
    return;
  }

  const extension = extensions.getExtension(context.extension.id);
  const pkg = extension?.packageJSON as ExtensionPackageJson | undefined;
  const displayName = pkg?.displayName ?? 'JetBrains LSP';
  _outputChannel = window.createOutputChannel(displayName, { log: true });
  _buildOutputChannel = window.createOutputChannel(`${displayName} — Build`);
  context.subscriptions.push(_outputChannel, _buildOutputChannel);
}
