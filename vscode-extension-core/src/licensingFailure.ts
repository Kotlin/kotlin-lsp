const CHECK_FOR_UPDATES = 'Check for Updates';
const SHOW_EXTENSION = 'Show Extension';

interface LicensingFailureOptions {
  displayName: string;
  extensionId: string;
  showErrorMessage: (
    message: string,
    options: { modal: true },
    ...actions: string[]
  ) => PromiseLike<string | undefined>;
  executeCommand: (command: string, ...args: unknown[]) => PromiseLike<unknown>;
}

/**
 * Reports a server that stopped over its licensing, `AppExitCodes.LICENSE_ERROR`, and offers the update path.
 *
 * The exit code does not tell an expired build from a license that does not cover the bundle, so the message
 * names both causes. A newer build clears an expired one: a pre-release user gets the newest pre-release, and
 * the extension page offers the release.
 */
export async function reportLicensingFailure({
  displayName,
  extensionId,
  showErrorMessage,
  executeCommand,
}: LicensingFailureOptions): Promise<void> {
  const action = await showErrorMessage(
    `${displayName} could not start the language server over a licensing problem: the bundled build may have expired, or the license does not cover it. Update the extension or check the license, then try again.`,
    { modal: true },
    CHECK_FOR_UPDATES,
    SHOW_EXTENSION,
  );
  if (action === CHECK_FOR_UPDATES) {
    await executeCommand('workbench.extensions.action.checkForUpdates');
  } else if (action === SHOW_EXTENSION) {
    await executeCommand('extension.open', extensionId);
  }
}
