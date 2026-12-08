import type {
  CancellationToken,
  ConfigurationItem,
  ConfigurationParams,
  ConfigurationRequest,
} from 'vscode-languageclient/node';

/** Resolves a specific LSP `workspace/configuration` section on the client. */
export type WorkspaceConfigurationSectionHandler = (scopeUri: string | undefined) => unknown;

const workspaceConfigurationHandlers = new Map<string, WorkspaceConfigurationSectionHandler>();

/**
 * Registers a client-side handler for a single `workspace/configuration` section.
 *
 * Language modules use this to narrow settings so unrelated secrets are not sent to the server,
 * or to expand variables against the requesting window's environment.
 */
export function registerWorkspaceConfigurationHandler(
  section: string,
  handler: WorkspaceConfigurationSectionHandler,
): void {
  workspaceConfigurationHandlers.set(section, handler);
}

/** Clears registered configuration handlers. Intended for unit tests. */
export function clearWorkspaceConfigurationHandlers(): void {
  workspaceConfigurationHandlers.clear();
}

export async function handleWorkspaceConfiguration(
  params: ConfigurationParams,
  token: CancellationToken,
  next: ConfigurationRequest.HandlerSignature,
): Promise<Awaited<ReturnType<ConfigurationRequest.HandlerSignature>>> {
  const passthroughItems: ConfigurationItem[] = [];
  const passthroughIndices: number[] = [];
  const results: unknown[] = Array.from({ length: params.items.length });

  params.items.forEach((item, index) => {
    const handler =
      item.section !== undefined ? workspaceConfigurationHandlers.get(item.section) : undefined;
    if (handler !== undefined) {
      results[index] = handler(item.scopeUri);
    } else {
      passthroughItems.push(item);
      passthroughIndices.push(index);
    }
  });

  if (passthroughItems.length === params.items.length) return await next(params, token);
  if (passthroughItems.length > 0) {
    const delegated = await next({ ...params, items: passthroughItems }, token);
    if (!Array.isArray(delegated)) return delegated;
    passthroughIndices.forEach((resultIndex, i) => {
      results[resultIndex] = delegated[i];
    });
  }
  return results;
}
