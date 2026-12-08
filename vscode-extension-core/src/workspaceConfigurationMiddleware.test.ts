import assert from 'node:assert/strict';
import { afterEach, test } from 'node:test';
import type { CancellationToken, ConfigurationParams } from 'vscode-languageclient/node';
import {
  clearWorkspaceConfigurationHandlers,
  handleWorkspaceConfiguration,
  registerWorkspaceConfigurationHandler,
} from './workspaceConfigurationMiddleware';

const unusedToken = {} as unknown as CancellationToken;

afterEach(() => clearWorkspaceConfigurationHandlers());

test('delegates unchanged when no section has a custom handler', async () => {
  const delegatedParams: ConfigurationParams[] = [];
  const params: ConfigurationParams = {
    items: [{ scopeUri: 'file:///a.go', section: 'go.formatTool' }],
  };
  const result = await handleWorkspaceConfiguration(params, unusedToken, (p) => {
    delegatedParams.push(p);
    return ['gofmt'];
  });
  assert.deepEqual(result, ['gofmt']);
  assert.deepEqual(delegatedParams, [params]);
});

test('handles registered sections locally without delegating them to next', async () => {
  registerWorkspaceConfigurationHandler('gopls.formatting.gofumpt', (scope) =>
    scope === 'file:///a.go' ? true : null,
  );
  let nextCalled = false;
  const result = await handleWorkspaceConfiguration(
    { items: [{ scopeUri: 'file:///a.go', section: 'gopls.formatting.gofumpt' }] },
    unusedToken,
    () => {
      nextCalled = true;
      return [];
    },
  );
  assert.equal(nextCalled, false);
  assert.deepEqual(result, [true]);
});

test('merges custom and passthrough sections in original item order', async () => {
  registerWorkspaceConfigurationHandler('go.alternateTools.gofumpt', () => '/opt/bin/gofumpt');
  const delegatedSections: (string | undefined)[] = [];
  const result = await handleWorkspaceConfiguration(
    {
      items: [
        { scopeUri: 'file:///a.go', section: 'go.formatTool' },
        { scopeUri: 'file:///a.go', section: 'go.alternateTools.gofumpt' },
        { scopeUri: 'file:///a.go', section: 'go.formatFlags' },
      ],
    },
    unusedToken,
    (p) => {
      delegatedSections.push(...p.items.map((item) => item.section));
      return ['gofumpt', ['-extra']];
    },
  );
  assert.deepEqual(delegatedSections, ['go.formatTool', 'go.formatFlags']);
  assert.deepEqual(result, ['gofumpt', '/opt/bin/gofumpt', ['-extra']]);
});
