import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { reportLicensingFailure } from './licensingFailure';

interface Recorded {
  message?: string;
  modal?: boolean;
  actions?: string[];
  commands: unknown[][];
}

function run(answer: string | undefined): Promise<Recorded> {
  const recorded: Recorded = { commands: [] };
  return reportLicensingFailure({
    displayName: 'IntelliJ Server',
    extensionId: 'JetBrains.intellij-server',
    showErrorMessage: async (message, options, ...actions) => {
      recorded.message = message;
      recorded.modal = options.modal;
      recorded.actions = actions;
      return answer;
    },
    executeCommand: async (...args) => {
      recorded.commands.push(args);
    },
  }).then(() => recorded);
}

describe('licensing failure', () => {
  it('names the update path in a modal message', async () => {
    const recorded = await run(undefined);

    assert.equal(
      recorded.message,
      'IntelliJ Server could not start the language server over a licensing problem: the bundled build may have expired, or the license does not cover it. Update the extension or check the license, then try again.',
    );
    assert.equal(recorded.modal, true);
    assert.deepEqual(recorded.actions, ['Check for Updates', 'Show Extension']);
    assert.deepEqual(recorded.commands, []);
  });

  it('checks for extension updates', async () => {
    const recorded = await run('Check for Updates');

    assert.deepEqual(recorded.commands, [['workbench.extensions.action.checkForUpdates']]);
  });

  it('opens the extension page', async () => {
    const recorded = await run('Show Extension');

    assert.deepEqual(recorded.commands, [['extension.open', 'JetBrains.intellij-server']]);
  });
});
