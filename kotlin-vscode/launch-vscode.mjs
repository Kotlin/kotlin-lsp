#!/usr/bin/env node
// Launch an isolated VS Code instance wired to a locally running LSP server.
//
// Compiles the dev extension for the requested bundle (rspack, runs from the
// package sources -- no bundled server), creates an isolated VS Code profile
// preconfigured with the dev server port, builds `lsp-router`, and opens it.
//
// Usage: node launch-vscode.mjs --bundle-type=<kotlin-server|intellij-server|intellij-server-experimental|goland-server> [--port=9999] [--user-data-dir=<dir>] [workspace-folder]
//
// Cross-platform (macOS/Linux/Windows): no shell-specific behavior.

import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import net from 'node:net';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
// kotlin-vscode -> community -> language-server (the pnpm workspace root).
const WORKSPACE_ROOT = path.resolve(SCRIPT_DIR, '..', '..');
// language-server -> community -> kotlin-vscode -> <repo>; isolated profiles live under <repo>/out.
const REPO_ROOT = path.resolve(SCRIPT_DIR, '..', '..', '..');

// pnpm version used only for the corepack fallback (mirrors the workspace README).
const PNPM_VERSION = '11.4.0';

// Each bundle type is a separate pnpm workspace package, relative to WORKSPACE_ROOT.
const BUNDLE_PACKAGE_DIRS = {
  'kotlin-server': 'community/kotlin-vscode',
  'intellij-server': 'intellij-vscode/intellij-server',
  'intellij-server-experimental': 'intellij-vscode/intellij-server-experimental',
  'goland-server': 'intellij-vscode/goland-server',
};

const IS_WIN = process.platform === 'win32';

function green(message) {
  return `\x1b[32m${message}\x1b[0m`;
}

function fail(message) {
  console.error(message);
  process.exit(1);
}

// Run a command, inheriting stdio. On Windows we go through the shell so that
// `.cmd` shims (pnpm, corepack, code) resolve, quoting args that need it.
function run(file, args, opts = {}) {
  const spawnFile = file;
  let spawnArgs = args;
  if (IS_WIN) {
    spawnArgs = args.map((a) => (/[\s"]/.test(a) ? `"${a.replace(/"/g, '\\"')}"` : a));
  }
  const res = spawnSync(spawnFile, spawnArgs, { stdio: 'inherit', shell: IS_WIN, ...opts });
  if (res.error) throw res.error;
  return res.status ?? 0;
}

// True if `<file> --version` exits 0 (i.e. the executable is resolvable).
function isAvailable(file) {
  const res = spawnSync(file, ['--version'], { stdio: 'ignore', shell: IS_WIN });
  return !res.error && res.status === 0;
}

// Resolve a pnpm runner. A runner is `{ file, prefix }`; pnpm is invoked as
// `file [...prefix, ...pnpmArgs]`. Prefer pnpm on PATH, then corepack, then
// `npm exec` (npm always ships with Node, so this works on a bare checkout).
function resolvePnpm() {
  for (const name of IS_WIN ? ['pnpm.cmd', 'pnpm'] : ['pnpm']) {
    if (isAvailable(name)) return { file: name, prefix: [] };
  }
  for (const name of IS_WIN ? ['corepack.cmd', 'corepack'] : ['corepack']) {
    if (isAvailable(name)) return { file: name, prefix: [`pnpm@${PNPM_VERSION}`] };
  }
  for (const name of IS_WIN ? ['npm.cmd', 'npm'] : ['npm']) {
    if (isAvailable(name))
      return {
        file: name,
        prefix: ['exec', '--yes', '--package', `pnpm@${PNPM_VERSION}`, '--', 'pnpm'],
      };
  }
  return null;
}

// Resolve the VS Code CLI across platforms.
function resolveCodeBin() {
  const onPath = IS_WIN ? 'code.cmd' : 'code';
  if (isAvailable(onPath)) return onPath;

  const candidates = [];
  if (process.platform === 'darwin') {
    candidates.push('/Applications/Visual Studio Code.app/Contents/Resources/app/bin/code');
  } else if (process.platform === 'linux') {
    candidates.push('/usr/share/code/bin/code', '/snap/bin/code', '/usr/bin/code');
  } else if (IS_WIN) {
    const localAppData = process.env.LOCALAPPDATA;
    const programFiles = process.env.ProgramFiles;
    if (localAppData)
      candidates.push(path.join(localAppData, 'Programs', 'Microsoft VS Code', 'bin', 'code.cmd'));
    if (programFiles)
      candidates.push(path.join(programFiles, 'Microsoft VS Code', 'bin', 'code.cmd'));
  }
  return candidates.find((c) => fs.existsSync(c)) ?? null;
}

// --- Parse arguments ---------------------------------------------------------

let bundleType = '';
let serverPort = Number(process.env.SERVER_PORT) || 9999;
let workspace = '';
let userDataDirOption = '';
for (const arg of process.argv.slice(2)) {
  if (arg.startsWith('--bundle-type=')) bundleType = arg.slice('--bundle-type='.length);
  else if (arg.startsWith('--port=')) serverPort = Number(arg.slice('--port='.length));
  else if (arg.startsWith('--user-data-dir='))
    userDataDirOption = path.resolve(arg.slice('--user-data-dir='.length));
  else if (arg.startsWith('-')) fail(`Unknown option: ${arg}`);
  else workspace = arg;
}

const bundleKeys = Object.keys(BUNDLE_PACKAGE_DIRS).join('|');
if (!bundleType) fail(`--bundle-type=<${bundleKeys}> is required`);
const bundleRelDir = BUNDLE_PACKAGE_DIRS[bundleType];
if (!bundleRelDir) fail(`Unknown --bundle-type '${bundleType}'. Expected one of: ${bundleKeys}`);

const extensionDir = path.join(WORKSPACE_ROOT, bundleRelDir);
const isoDir = path.join(REPO_ROOT, 'out', 'ls-vsc', bundleType);
const extensionsDir = path.join(isoDir, 'extensions');

// VS Code creates its main IPC socket (e.g. "1.10-main.sock") directly inside --user-data-dir.
// macOS caps a Unix socket path at 103 usable chars (sockaddr_un.sun_path is 104 incl. NUL),
// so a long user-data-dir makes VS Code exit on launch. Reserve room for the longest socket name.
const SOCKET_NAME_RESERVE = '/9.999.9-shared.sock'.length; // generous upper bound
const fitsSocketLimit = (dir) =>
  process.platform !== 'darwin' || dir.length + SOCKET_NAME_RESERVE <= 103;

// `--user-data-dir` wins. Otherwise, a deep checkout (e.g. a worktree) gets a short per-checkout
// profile under the home directory.
function resolveUserDataDir() {
  if (userDataDirOption) return userDataDirOption;
  if (fitsSocketLimit(isoDir)) return isoDir;
  const checkoutId = createHash('sha256').update(REPO_ROOT).digest('hex').slice(0, 8);
  return path.join(os.homedir(), '.ls-vsc', checkoutId, bundleType);
}
const userDataDir = resolveUserDataDir();
if (!fitsSocketLimit(userDataDir)) {
  fail(
    'Error: --user-data-dir is too long for the macOS Unix-socket limit (103 chars):\n' +
      `  ${userDataDir} (${userDataDir.length} chars)\n` +
      'VS Code would exit immediately. Pass a shorter --user-data-dir=<dir>.',
  );
}

// --- Resolve toolchain -------------------------------------------------------

const codeBin = resolveCodeBin();
if (!codeBin) {
  console.error("Error: 'code' CLI not found on PATH.");
  console.error('In VS Code, run \'Shell Command: Install "code" command in PATH\', then retry.');
  process.exit(1);
}

const pnpm = resolvePnpm();
if (!pnpm) {
  fail(
    "Error: none of 'pnpm', 'corepack', or 'npm' was found on PATH. Install Node.js (which provides npm), then retry.",
  );
}
if (pnpm.file.startsWith('npm')) {
  console.log(
    green(
      `pnpm not found; running it on demand via 'npm exec pnpm@${PNPM_VERSION}' (install pnpm for faster launches)`,
    ),
  );
}

// --- 1. Install the full pnpm workspace --------------------------------------
// Unfiltered: the type check (step 2) uses the shared intellij-vscode/tsconfig.json,
// which includes every bundle's sources, so all bundles' deps must be installed.
// Idempotent and fast when nothing changed, so we run it on every launch.

console.log(green(`Installing workspace dependencies in ${WORKSPACE_ROOT}`));
if (
  run(pnpm.file, [...pnpm.prefix, '--dir', WORKSPACE_ROOT, 'install'], { cwd: WORKSPACE_ROOT }) !==
  0
) {
  fail('Error: dependency install failed.');
}

// --- 2. Compile the dev extension (from package sources) ---------------------

console.log(green(`Compiling extension (${bundleType}) in ${extensionDir}`));
if (run(pnpm.file, [...pnpm.prefix, '--dir', extensionDir, 'run', 'compile']) !== 0) {
  fail('Error: extension compile failed.');
}

// --- 3. Preconfigure the isolated VS Code profile (idempotent merge) ---------

const userDir = path.join(userDataDir, 'User');
fs.mkdirSync(userDir, { recursive: true });
fs.mkdirSync(extensionsDir, { recursive: true });

const settingsFile = path.join(userDir, 'settings.json');
let settings = {};
try {
  settings = JSON.parse(fs.readFileSync(settingsFile, 'utf8'));
} catch {
  // No existing (or invalid) settings -- start fresh.
}
// Go by GoLand has its own setting keys, so it runs beside another JetBrains extension.
const serverPortSetting =
  bundleType === 'goland-server' ? 'intellij.go.dev.serverPort' : 'intellij.dev.serverPort';
settings[serverPortSetting] = serverPort;
fs.writeFileSync(settingsFile, `${JSON.stringify(settings, null, 2)}\n`);

const keybindingsFile = path.join(userDir, 'keybindings.json');
if (!fs.existsSync(keybindingsFile)) {
  const keybindings = [{ key: 'cmd+shift+r', command: 'workbench.action.reloadWindow' }];
  fs.writeFileSync(keybindingsFile, `${JSON.stringify(keybindings, null, 2)}\n`);
}

// --- 4. Resolve the LSP router -----------------------------------------------
// The extension starts the server through `lsp-router`, also with a dev server port. It takes the
// router from a bundled server, and the dev extension has none. So the launcher builds one and
// names it in `INTELLIJ_LSP_ROUTER` for VS Code. A router that the caller names already wins.

function resolveRouter() {
  const named = process.env.INTELLIJ_LSP_ROUTER?.trim();
  if (named) return named;
  console.log(green('Building lsp-router'));
  // `bazel.cmd` is a batch file and a shell script in one, with no shebang: outside Windows it runs through bash.
  const bazel = path.join(REPO_ROOT, 'bazel.cmd');
  const buildArgs = ['build', '//language-server/native/lsp-router:lsp-router'];
  const status = IS_WIN
    ? run(bazel, buildArgs, { cwd: REPO_ROOT })
    : run('bash', [bazel, ...buildArgs], { cwd: REPO_ROOT });
  if (status !== 0) {
    fail('Error: lsp-router build failed.');
  }
  const routerName = IS_WIN ? 'lsp-router.exe' : 'lsp-router';
  const router = path.join(
    REPO_ROOT,
    'out',
    'bazel-bin',
    'language-server',
    'native',
    'lsp-router',
    routerName,
  );
  if (!fs.existsSync(router)) fail(`Error: lsp-router was not found at ${router}`);
  return router;
}
const routerPath = resolveRouter();

// --- 5. Launch the isolated VS Code instance ---------------------------------
const timeoutMs = 360_000;
const intervalMs = 500;
const host = '127.0.0.1';
const port = serverPort;

function waitForPort() {
  const startedAt = Date.now();
  console.log(
    `Waiting ${timeoutMs / 1000}s for LSP server to be available on port ${port} before launching VSCode...`,
  );

  return new Promise((resolve, reject) => {
    function tryConnect() {
      const socket = net.createConnection({ host, port });

      socket.on('connect', () => {
        console.log(`Server is available at ${host}:${port}`);
        socket.end();
        resolve();
      });

      socket.on('error', () => {
        socket.destroy();
        if (Date.now() - startedAt > timeoutMs) {
          reject(new Error(`Timed out waiting for ${host}:${port}`));
          return;
        }
        setTimeout(tryConnect, intervalMs);
      });
    }
    tryConnect();
  });
}
await waitForPort();

console.log(
  green(`Launching VS Code (port ${serverPort}, profile ${userDataDir}, router ${routerPath})`),
);
const codeArgs = [
  `--extensionDevelopmentPath=${extensionDir}`,
  `--user-data-dir=${userDataDir}`,
  `--extensions-dir=${extensionsDir}`,
  '--new-window',
];
if (workspace) codeArgs.push(workspace);

process.exit(run(codeBin, codeArgs, { env: { ...process.env, INTELLIJ_LSP_ROUTER: routerPath } }));
