// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import { randomUUID } from 'node:crypto';
import type { CancellationToken, Uri } from 'vscode';
import {
  getLspClient,
  sendLspCommand,
  serverResolvesStackTraces,
} from '@jetbrains/vscode-extension-core';
import { errorMessage } from '@jetbrains/vscode-extension-core/build';
import {
  debugAdapterRunner,
  type DebugAdapterRunnerOptions,
  lspDiscovery,
  type StackFrameParser,
  TeamCityReader,
  type TestFrame,
  type TestLanguage,
  type TestLaunchConfig,
  type TestProfile,
  type TestRunGroup,
  type TestRunInput,
  type TestRunner,
} from '@jetbrains/vscode-testing';
import {
  attachDebugger,
  type JvmTestDebuggerAttach,
  type JvmTestRunSink,
  runTestsOnServer,
} from './jvmBuildToolRun';
import { JvmTestBuilds, type ServerBuild } from './jvmTestBuild';
import { JvmTestCoverages } from './jvmTestCoverage';
import {
  type JvmTestConfig,
  type JvmTestConfigPrompt,
  JvmTestRunConfigs,
  type JvmTestSettingsReader,
  windowPrompt,
  workspaceTestSettings,
} from './jvmTestConfig';
import {
  JVM_LANGUAGE_IDS,
  type JvmFileCoverage,
  jvmSuiteLocation,
  JvmTestCommands,
  type JvmTestCoverageRequest,
  type JvmTestLaunch,
  type JvmTestLaunchRequest,
  type JvmTestProfile,
  type JvmTestRunRequest,
  type JvmTestRunResponse,
  LOAD_TEST_COVERAGE_COMMAND,
  RESOLVE_TEST_LAUNCH_COMMAND,
} from './jvmTestProtocol';

const FRAME = /^\s*at\s+(\S.*)\(([^()]*)\)\s*$/;
const SOURCE_LINE = /:(\d+)\s*$/;

const PROFILE_MODES: Record<JvmTestProfile, 'run' | 'debug'> = {
  run: 'run',
  debug: 'debug',
  coverage: 'run',
};

export interface JvmTestLaunchConfig extends TestLaunchConfig {
  readonly type: 'intellij_debugger';
  /** The adapter then sends the process output as telemetry, so the `##teamcity` lines stay out of the Debug Console. */
  readonly console: 'none';
  readonly mainClass: string;
  /** The test file: the server runs the module that owns it, on its own test runtime plus the runner's jars. */
  readonly file: string;
  readonly args: string[];
  /** The jars of the test runner, added to the class path of the module. */
  readonly additionalClassPaths: string[];
  /** The module path entries of the runner, added to the module path of a modular test module. */
  readonly additionalModulePaths: string[];
  /** The fields of the test configuration, when it sets them. The `encoding` is the first of the `vmArgs`. */
  readonly vmArgs?: string[];
  readonly env?: Record<string, string>;
  readonly envFile?: string;
  readonly cwd?: string;
  readonly javaExec?: string;
  readonly preLaunchTask?: string;
  readonly postDebugTask?: string;
}

export interface JvmTestLaunchServer {
  launches(request: JvmTestLaunchRequest): Promise<JvmTestLaunch[]>;
  coverage(request: JvmTestCoverageRequest): Promise<JvmFileCoverage[]>;
  /** Runs the tests of a build tool launch. [sink] gets the output of the run, and [token] cancels the run. */
  runTests(
    request: JvmTestRunRequest,
    sink: JvmTestRunSink,
    token: CancellationToken,
  ): Promise<JvmTestRunResponse>;
}

const lspLaunchServer: JvmTestLaunchServer = {
  launches: (request) =>
    sendLspCommand<JvmTestLaunch[]>(runningClient(), RESOLVE_TEST_LAUNCH_COMMAND, [request]),
  coverage: (request) =>
    sendLspCommand<JvmFileCoverage[]>(runningClient(), LOAD_TEST_COVERAGE_COMMAND, [request]),
  runTests: (request, sink, token) => runTestsOnServer(runningClient(), request, sink, token),
};

export interface JvmTestLanguageOptions {
  readonly server?: JvmTestLaunchServer;
  readonly settings?: JvmTestSettingsReader;
  readonly prompt?: JvmTestConfigPrompt;
  /** Overridden in tests, where there is no server to build, no debug adapter and no debug session. */
  readonly build?: ServerBuild;
  readonly spawn?: DebugAdapterRunnerOptions<JvmTestLaunchConfig>['spawn'];
  readonly attach?: JvmTestDebuggerAttach;
}

export class JvmTestLanguage implements TestLanguage<JvmTestProfile> {
  readonly controller = { id: 'intellijJvmTest', label: 'JVM Tests' };
  readonly profiles: readonly TestProfile<JvmTestProfile>[] = [
    { id: 'run', label: 'Run', button: 'run', nodes: 'any' },
    { id: 'debug', label: 'Debug', button: 'debug', nodes: 'any' },
    { id: 'coverage', label: 'Run with Coverage', button: 'coverage', nodes: 'any' },
  ];
  readonly discovery = lspDiscovery({
    commands: JvmTestCommands,
    languageIds: new Set([...JVM_LANGUAGE_IDS, 'xml']),
    sourceGlob: '**/*.{java,kt,xml}',
  });

  private readonly server: JvmTestLaunchServer;
  private readonly settings: JvmTestSettingsReader;
  private readonly prompt: JvmTestConfigPrompt;
  private readonly build: ServerBuild | undefined;
  private readonly spawn: DebugAdapterRunnerOptions<JvmTestLaunchConfig>['spawn'];
  private readonly attach: JvmTestDebuggerAttach;

  constructor(options: JvmTestLanguageOptions = {}) {
    this.server = options.server ?? lspLaunchServer;
    this.settings = options.settings ?? workspaceTestSettings;
    this.prompt = options.prompt ?? windowPrompt;
    this.build = options.build;
    this.spawn = options.spawn;
    this.attach = options.attach ?? attachDebugger;
  }

  startRun(profile: JvmTestProfile): TestRunner {
    const builds = new JvmTestBuilds({ build: this.build });
    const configs = this.runConfigs();
    const coverages =
      profile === 'coverage'
        ? new JvmTestCoverages({ load: (request) => this.server.coverage(request) })
        : undefined;
    const mode = PROFILE_MODES[profile];
    const runner: TestRunner = {
      run: async (input) => {
        const config = await configs.configFor(input.group.uri, input.token);
        if (input.token.isCancellationRequested) return;
        const all = await this.serverLaunches(input.group, config, profile);
        coverages?.launched(input.group, all);
        // The build tool builds the module itself, so its launches need no build first.
        for (const launch of all.filter(runsWithBuildTool)) {
          await this.runWithBuildTool(launch, input, config, mode);
          if (input.token.isCancellationRequested) return;
        }
        const launches = all.filter((launch) => !runsWithBuildTool(launch));
        if (launches.length === 0 && all.length > 0) return;
        return debugAdapterRunner({
          mode,
          launches: async () => {
            const moduleFile = launches.find((launch) => launch.file)?.file ?? undefined;
            const built = await builds.ensureBuilt(input, { moduleFile });
            if (built === 'failed') {
              throw new Error('Compilation failed. See the build output in Test Results.');
            }
            return launches.map((launch) => configOf(launch, input.group, config));
          },
          stackFrames: this.stackFrames,
          spawn: this.spawn,
        }).run(input);
      },
    };
    if (!coverages) return runner;
    return {
      run: async (input) => {
        const unreported = await runner.run(input);
        await coverages.report(input);
        return unreported;
      },
      finished: () => coverages.finished(),
    };
  }

  async resolveLaunches(
    group: TestRunGroup,
    token: CancellationToken,
  ): Promise<JvmTestLaunchConfig[]> {
    const config = await this.runConfigs().configFor(group.uri, token);
    return (await this.serverLaunches(group, config, 'run'))
      .filter((launch) => !runsWithBuildTool(launch))
      .map((launch) => configOf(launch, group, config));
  }

  /** Runs [launch] with the build tool of the module, on the server. The test output comes as in a framework run. */
  private async runWithBuildTool(
    launch: JvmTestLaunch,
    input: TestRunInput,
    config: JvmTestConfig | undefined,
    mode: 'run' | 'debug',
  ): Promise<void> {
    const { group, report, token } = input;
    const vmArgs = vmArgsOf(launch, config);
    const reader = new TeamCityReader(report, this.stackFrames);
    let exitCode: number | undefined;
    try {
      ({ exitCode } = await this.server.runTests(
        {
          runId: randomUUID(),
          file: launch.file ?? group.uri.toString(),
          tests: launch.tests ?? [],
          ...(mode === 'debug' ? { debug: true } : {}),
          ...(vmArgs.length > 0 ? { vmArgs } : {}),
          ...(config && Object.keys(config.env).length > 0 ? { env: config.env } : {}),
          ...(config?.workingDirectory ? { cwd: config.workingDirectory } : {}),
        },
        {
          output: reader.feed,
          debugger: (host, port) => this.attachTo(input, host, port),
        },
        token,
      ));
    } catch (e) {
      // The server fails a cancelled request.
      if (!token.isCancellationRequested) throw e;
    } finally {
      reader.flush();
    }
    if (token.isCancellationRequested) return;
    report.processExited(exitCode);
  }

  private attachTo(input: TestRunInput, host: string, port: number): void {
    // The test JVM waits for the debugger, so only the end of the run frees it.
    const failed = (reason: string): void =>
      input.report.output({
        text: `The debugger did not attach to the tests${reason}. Stop the run to end them.\n`,
      });
    void this.attach(input, host, port).then(
      (started) => {
        if (!started) failed('');
      },
      (e) => failed(`: ${errorMessage(e)}`),
    );
  }

  private runConfigs(): JvmTestRunConfigs {
    return new JvmTestRunConfigs({ settings: this.settings, prompt: this.prompt });
  }

  private serverLaunches(
    group: TestRunGroup,
    config: JvmTestConfig | undefined,
    profile: JvmTestProfile,
  ): Promise<JvmTestLaunch[]> {
    return this.server.launches({
      testIds: [...group.testIds],
      uniqueIds: [...group.uniqueIds],
      tags: config?.tags ?? [],
      profile,
    });
  }

  private readonly stackFrames: StackFrameParser = (stacktrace, report) => {
    const frames: TestFrame[] = [];
    const linked = serverResolvesStackTraces();
    for (const line of stacktrace.split('\n')) {
      const frame = FRAME.exec(line);
      if (!frame) continue;
      const [, reference, source] = frame;
      const sourceLine = SOURCE_LINE.exec(source);
      frames.push({
        label: reference,
        uri: fileOfFrame(reference),
        line: sourceLine ? Number(sourceLine[1]) : undefined,
        linked,
      });
    }
    return frames;

    function fileOfFrame(reference: string): Uri | undefined {
      const module = reference.indexOf('/');
      const qualifiedMethod = module === -1 ? reference : reference.slice(module + 1);
      const method = qualifiedMethod.lastIndexOf('.');
      let className = method > 0 ? qualifiedMethod.slice(0, method) : undefined;
      while (className) {
        const uri = report.sourceOf(jvmSuiteLocation(className));
        if (uri) return uri;
        const nested = className.lastIndexOf('$');
        className = nested > 0 ? className.slice(0, nested) : undefined;
      }
      return undefined;
    }
  };
}

function configOf(
  launch: JvmTestLaunch,
  group: TestRunGroup,
  config: JvmTestConfig | undefined,
): JvmTestLaunchConfig {
  if (!launch.mainClass) throw new Error('The server sent a test launch without a main class.');
  const vmArgs = vmArgsOf(launch, config);
  return {
    type: 'intellij_debugger',
    request: 'launch',
    console: 'none',
    mainClass: launch.mainClass,
    file: launch.file ?? group.uri.fsPath,
    args: launch.args,
    additionalClassPaths: [...addedPathsOf(config?.classPaths ?? []), ...launch.runtimeClasspath],
    additionalModulePaths: [
      ...addedPathsOf(config?.modulePaths ?? []),
      ...(launch.runtimeModulePath ?? []),
    ],
    ...(vmArgs.length > 0 ? { vmArgs } : {}),
    ...(config && Object.keys(config.env).length > 0 ? { env: config.env } : {}),
    ...(config?.envFile ? { envFile: config.envFile } : {}),
    ...(config?.workingDirectory ? { cwd: config.workingDirectory } : {}),
    ...(config?.javaExec ? { javaExec: config.javaExec } : {}),
    ...(config?.preLaunchTask ? { preLaunchTask: config.preLaunchTask } : {}),
    ...(config?.postDebugTask ? { postDebugTask: config.postDebugTask } : {}),
  };
}

const runsWithBuildTool = (launch: JvmTestLaunch): boolean => (launch.tests?.length ?? 0) > 0;

/** The VM options of [launch]. The `encoding` of the test configuration is the first, and those of the server are the last. */
const vmArgsOf = (launch: JvmTestLaunch, config: JvmTestConfig | undefined): string[] => [
  ...(config?.encoding ? [`-Dfile.encoding=${config.encoding}`] : []),
  ...(config?.vmArgs ?? []),
  ...(launch.vmArgs ?? []),
];

/** The tokens of the runtime of the module, such as `$Auto`. The server always adds that runtime. */
const MODULE_RUNTIME_TOKENS: ReadonlySet<string> = new Set(['$Auto', '$Runtime', '$Test']);

/**
 * The [entries] of `classPaths` or `modulePaths` to add to the module runtime. An entry with the `!` prefix of
 * vscode-java-test is skipped: the runtime of the module comes from the project model.
 */
const addedPathsOf = (entries: readonly string[]): string[] =>
  entries.filter((entry) => !MODULE_RUNTIME_TOKENS.has(entry) && !entry.startsWith('!'));

function runningClient() {
  const client = getLspClient();
  if (!client) throw new Error('IntelliJ LSP is not running');
  return client;
}
