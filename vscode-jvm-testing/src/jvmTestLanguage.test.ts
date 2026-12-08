// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
import assert from 'node:assert/strict';
import { matchesGlob } from 'node:path';
import { describe, test } from 'node:test';
import type { CancellationToken, TestRun, Uri } from 'vscode';
import type {
  TestNodeId,
  TestRunGroup,
  TestRunInput,
  TestRunNode,
  TestRunReport,
} from '@jetbrains/vscode-testing';
import type { JvmTestRunSink } from './jvmBuildToolRun';
import type { JvmTestConfigPrompt, JvmTestSettings } from './jvmTestConfig';
import type {
  JvmTestLaunch,
  JvmTestLaunchRequest,
  JvmTestRunRequest,
  JvmTestRunResponse,
} from './jvmTestProtocol';
import {
  JvmTestLanguage,
  type JvmTestLanguageOptions,
  type JvmTestLaunchConfig,
} from './jvmTestLanguage';

const RUNNER_JARS = ['/idea/lib/idea_rt.jar', '/idea/lib/junit5_rt.jar'];

const junitLaunch: JvmTestLaunch = {
  mainClass: 'com.intellij.rt.junit.JUnitStarter',
  args: ['-junit5', 'apptest.MainTest'],
  runtimeClasspath: RUNNER_JARS,
};

function uriOf(path: string): Uri {
  return { toString: () => `file://${path}`, fsPath: path } as unknown as Uri;
}

const MAIN_TEST_FILE = 'file:///project/app/testSrc/apptest/MainTest.java';

const gradleLaunch: JvmTestLaunch = {
  args: [],
  runtimeClasspath: [],
  file: MAIN_TEST_FILE,
  tests: ['apptest.MainTest', 'apptest.OtherTest.runs'],
};

const GROUP: TestRunGroup = {
  moduleName: 'app',
  testIds: ['apptest.MainTest' as TestNodeId],
  uniqueIds: [],
  uri: uriOf('/project/app/testSrc/apptest/MainTest.java'),
  name: 'Run MainTest',
};

const NO_PROMPT: JvmTestConfigPrompt = {
  pick: () => Promise.reject(new Error('Unexpected prompt')),
  warn: (message) => assert.fail(message),
};

function tokenOf(): CancellationToken {
  return { isCancellationRequested: false, onCancellationRequested: () => ({ dispose() {} }) };
}

type TestRuns = (
  request: JvmTestRunRequest,
  sink: JvmTestRunSink,
  token: CancellationToken,
) => Promise<JvmTestRunResponse>;

/**
 * A language against a server that answers [launch], or [launches], and records each request in [requests]. The
 * server runs the tests of a build tool launch with [runTests].
 */
function languageOf(
  options: {
    launch?: JvmTestLaunch;
    launches?: JvmTestLaunch[];
    config?: unknown;
    prompt?: JvmTestConfigPrompt;
    requests: JvmTestLaunchRequest[];
    runTests?: TestRuns;
  } & Pick<JvmTestLanguageOptions, 'build' | 'spawn' | 'attach'>,
): JvmTestLanguage {
  const { launch = junitLaunch, launches = [launch], config, prompt = NO_PROMPT } = options;
  const { requests, runTests = () => assert.fail('Unexpected run of tests') } = options;
  const settings: JvmTestSettings = { config, defaultConfig: undefined };
  return new JvmTestLanguage({
    server: {
      launches: (request) => {
        requests.push(request);
        return Promise.resolve(launches);
      },
      coverage: () => Promise.resolve([]),
      runTests,
    },
    settings: () => settings,
    prompt,
    build: options.build ?? (() => assert.fail('Unexpected build')),
    spawn: options.spawn ?? (() => assert.fail('Unexpected debug adapter launch')),
    attach: options.attach ?? (() => assert.fail('Unexpected debugger')),
  });
}

/** A report that records the calls of a run as `<call> <value>`. A node is known by its location. */
function recordingReport(): { readonly report: TestRunReport; readonly calls: string[] } {
  const calls: string[] = [];
  const locations = new Map<TestRunNode, string>();
  const named = (node: TestRunNode | undefined): string =>
    (node && locations.get(node)) ?? '(none)';
  const report: TestRunReport = {
    atLocation: (location) => {
      const node: TestRunNode = { label: location, uri: undefined };
      locations.set(node, location);
      return node;
    },
    sourceOf: () => undefined,
    runtimeChild: () => undefined,
    testQueued: () => {},
    suiteStarted: (node) => calls.push(`suite ${named(node)}`),
    testStarted: (node) => calls.push(`started ${named(node)}`),
    passed: ({ node }) => calls.push(`passed ${named(node)}`),
    failed: () => {},
    errored: () => {},
    skipped: () => {},
    suiteFinished: () => {},
    output: ({ text }) => calls.push(`output ${text}`),
    processOutput: (line) => calls.push(`line ${line}`),
    processExited: (exitCode) => calls.push(`exited ${exitCode}`),
    coverage: () => {},
  };
  return { report, calls };
}

function inputOf(report: TestRunReport, token = tokenOf()): TestRunInput {
  return { group: GROUP, report, token, run: {} as TestRun };
}

/** The launches of one group, against a server that answers [launch], with [config] as the setting. */
async function launchedConfigs(
  launch: JvmTestLaunch = junitLaunch,
  config?: unknown,
): Promise<{ configs: JvmTestLaunchConfig[]; requests: JvmTestLaunchRequest[] }> {
  const requests: JvmTestLaunchRequest[] = [];
  const language = languageOf({ launch, config, requests });
  return { configs: await language.resolveLaunches(GROUP, tokenOf()), requests };
}

describe('JvmTestLanguage.resolveLaunches', () => {
  // The module's own class path is the server's business at launch time; the client names the file and adds the
  // runner's jars, and asks for nothing else.
  test('names the test file and adds the runner jars to the module runtime', async () => {
    const {
      configs: [config],
    } = await launchedConfigs();

    assert.equal(config.file, '/project/app/testSrc/apptest/MainTest.java');
    assert.equal(config.mainClass, junitLaunch.mainClass);
    assert.deepEqual(config.args, junitLaunch.args);
    assert.deepEqual(config.additionalClassPaths, RUNNER_JARS);
    assert.deepEqual(config.additionalModulePaths, []);
  });

  // The server runs these tests with the build tool, so no debug adapter launches them.
  test('gives no debug adapter launch for the tests that the build tool runs', async () => {
    const { configs } = await launchedConfigs(gradleLaunch);

    assert.deepEqual(configs, []);
  });

  test('passes the runner module path entries on for the server to place', async () => {
    const {
      configs: [config],
    } = await launchedConfigs({
      ...junitLaunch,
      runtimeModulePath: ['/idea/lib/junit-platform-launcher.jar'],
    });

    assert.deepEqual(config.additionalModulePaths, ['/idea/lib/junit-platform-launcher.jar']);
  });

  test('names the file the server picked, when the launched file is outside the test sources', async () => {
    const {
      configs: [config],
    } = await launchedConfigs({ ...junitLaunch, file: 'file:///project/app/testSrc' });

    assert.equal(config.file, 'file:///project/app/testSrc');
  });

  test('keeps the output of the test process out of the Debug Console', async () => {
    const {
      configs: [config],
    } = await launchedConfigs();

    assert.equal(config.console, 'none');
  });

  test('adds the VM options, the environment and the working directory of the test configuration', async () => {
    const {
      configs: [config],
    } = await launchedConfigs(junitLaunch, {
      vmArgs: ['-Xmx64m'],
      env: { LANG: 'de_DE.UTF-8' },
      workingDirectory: '${workspaceFolder}/app',
    });

    assert.deepEqual(config.vmArgs, ['-Xmx64m']);
    assert.deepEqual(config.env, { LANG: 'de_DE.UTF-8' });
    assert.equal(config.cwd, '${workspaceFolder}/app');
  });

  // Without a value the adapter keeps its own default, such as the working directory of the module.
  test('sets no launch value that the test configuration does not set', async () => {
    const {
      configs: [config],
    } = await launchedConfigs();

    for (const key of [
      'vmArgs',
      'env',
      'envFile',
      'cwd',
      'javaExec',
      'preLaunchTask',
      'postDebugTask',
    ]) {
      assert.equal(key in config, false, key);
    }
  });

  // A `-Dfile.encoding` in the VM options comes later, so it wins.
  test('makes the encoding of the test configuration the first VM option', async () => {
    const {
      configs: [config],
    } = await launchedConfigs(junitLaunch, { encoding: 'ISO-8859-1', vmArgs: ['-Xmx64m'] });

    assert.deepEqual(config.vmArgs, ['-Dfile.encoding=ISO-8859-1', '-Xmx64m']);
  });

  // The server knows the agent that a launch needs, such as the coverage agent. The client only passes it on.
  test('adds the VM options of the server after those of the test configuration', async () => {
    const {
      configs: [config],
      requests,
    } = await launchedConfigs(
      { ...junitLaunch, vmArgs: ['-javaagent:/tmp/agent.jar=destfile=/tmp/jacoco.exec'] },
      { vmArgs: ['-Xmx64m'] },
    );

    assert.deepEqual(config.vmArgs, [
      '-Xmx64m',
      '-javaagent:/tmp/agent.jar=destfile=/tmp/jacoco.exec',
    ]);
    assert.deepEqual(
      requests.map((request) => request.profile),
      ['run'],
    );
  });

  test('adds the paths of the test configuration before the runner jars, and skips its exclusions', async () => {
    const {
      configs: [config],
    } = await launchedConfigs(
      { ...junitLaunch, runtimeModulePath: ['/idea/lib/junit-platform-launcher.jar'] },
      {
        classPaths: ['$Auto', '/lib/extra.jar', '!/lib/old.jar', '$Test', '!'],
        modulePaths: ['$Runtime', '/lib/mods', '!/lib/old-mods'],
      },
    );

    assert.deepEqual(config.additionalClassPaths, ['/lib/extra.jar', ...RUNNER_JARS]);
    assert.deepEqual(config.additionalModulePaths, [
      '/lib/mods',
      '/idea/lib/junit-platform-launcher.jar',
    ]);
  });

  // The client reads the environment file before the launch, and VS Code runs the tasks around the debug session.
  test('passes the java executable, the environment file and the tasks of the test configuration', async () => {
    const {
      configs: [config],
    } = await launchedConfigs(junitLaunch, {
      javaExec: '/jdk/bin/java',
      envFile: '${workspaceFolder}/.env',
      preLaunchTask: 'start db',
      postDebugTask: 'stop db',
    });

    assert.equal(config.javaExec, '/jdk/bin/java');
    assert.equal(config.envFile, '${workspaceFolder}/.env');
    assert.equal(config.preLaunchTask, 'start db');
    assert.equal(config.postDebugTask, 'stop db');
  });

  test('sends the tag filters of the test configuration to the server', async () => {
    const { requests } = await launchedConfigs(junitLaunch, {
      filters: { tags: ['fast', '!slow'] },
    });

    assert.deepEqual(
      requests.map((request) => request.tags),
      [['fast', '!slow']],
    );
  });
});

describe('JvmTestLanguage.discovery', () => {
  // A test framework can run a file that is no source, and only the server can tell which file.
  test('asks the server about an XML file as well as about a source file', () => {
    const { discovery } = languageOf({ requests: [] });

    for (const file of ['test/app/MainTest.java', 'test/app/MainTest.kt', 'suites/smoke.xml']) {
      assert.ok(matchesGlob(file, discovery.sourceGlob), file);
    }
    assert.deepEqual([...discovery.languageIds].sort(), ['java', 'kotlin', 'xml']);
  });
});

describe('JvmTestLanguage.startRun', () => {
  test('ends a run that is cancelled during the choice of a configuration, and asks the server nothing', async () => {
    const requests: JvmTestLaunchRequest[] = [];
    const token = tokenOf();
    const language = languageOf({
      config: [{ name: 'a' }, { name: 'b' }],
      prompt: {
        pick: () => {
          token.isCancellationRequested = true;
          return Promise.resolve(undefined);
        },
        warn: (message) => assert.fail(message),
      },
      requests,
    });
    const input: TestRunInput = {
      group: GROUP,
      report: {} as TestRunReport,
      token,
      run: {} as TestRun,
    };

    await language.startRun('run').run(input);

    assert.deepEqual(requests, []);
  });

  // The server names the tests in the words of the build tool. The client gives them back and adds no runner.
  test('runs the tests of a build tool launch on the server, with the values of the test configuration', async () => {
    const runs: JvmTestRunRequest[] = [];
    const language = languageOf({
      launch: { ...gradleLaunch, vmArgs: ['-javaagent:/tmp/agent.jar'] },
      config: {
        encoding: 'ISO-8859-1',
        vmArgs: ['-Xmx64m'],
        env: { LANG: 'de_DE.UTF-8' },
        workingDirectory: '${workspaceFolder}/app',
      },
      requests: [],
      runTests: (request) => {
        runs.push(request);
        return Promise.resolve({ exitCode: 0 });
      },
    });

    await language.startRun('run').run(inputOf(recordingReport().report));

    const [{ runId, ...run }] = runs;
    assert.equal(runs.length, 1);
    assert.notEqual(runId, '');
    assert.deepEqual(run, {
      file: MAIN_TEST_FILE,
      tests: ['apptest.MainTest', 'apptest.OtherTest.runs'],
      vmArgs: ['-Dfile.encoding=ISO-8859-1', '-Xmx64m', '-javaagent:/tmp/agent.jar'],
      env: { LANG: 'de_DE.UTF-8' },
      cwd: '${workspaceFolder}/app',
    });
  });

  test('names the file of the group and sets no other value, when the launch and the test configuration set none', async () => {
    const runs: JvmTestRunRequest[] = [];
    const language = languageOf({
      launch: { args: [], runtimeClasspath: [], tests: ['apptest.MainTest'] },
      requests: [],
      runTests: (request) => {
        runs.push(request);
        return Promise.resolve({ exitCode: 0 });
      },
    });

    await language.startRun('run').run(inputOf(recordingReport().report));

    const [{ runId: _, ...run }] = runs;
    assert.deepEqual(run, {
      file: 'file:///project/app/testSrc/apptest/MainTest.java',
      tests: ['apptest.MainTest'],
    });
  });

  // A chunk can end in the middle of a line, and the last line can have no line end.
  test('reports the output of a build tool run as the output of a test process, then its exit code', async () => {
    const { report, calls } = recordingReport();
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: (_, sink) => {
        sink.output("> Task :app:test\n##teamcity[testSuiteStarted name='MainTest' nodeId='1' ");
        sink.output("parentNodeId='0' locationHint='java:suite://apptest.MainTest']\n");
        sink.output(
          "##teamcity[testStarted name='runs' nodeId='2' parentNodeId='1' locationHint='java:test://apptest.MainTest/runs']\n",
        );
        sink.output("##teamcity[testFinished name='runs' nodeId='2' duration='5']\n");
        sink.output('BUILD SUCCESSFUL');
        return Promise.resolve({ exitCode: 3 });
      },
    });

    await language.startRun('run').run(inputOf(report));

    assert.deepEqual(calls, [
      'line > Task :app:test',
      'suite java:suite://apptest.MainTest',
      'started java:test://apptest.MainTest/runs',
      'passed java:test://apptest.MainTest/runs',
      'line BUILD SUCCESSFUL',
      'exited 3',
    ]);
  });

  // The build tool builds the module itself. The `build` and the `spawn` of the language fail this test when called.
  test('builds nothing and starts no debug adapter for a build tool launch', async () => {
    const { report, calls } = recordingReport();
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: () => Promise.resolve({ exitCode: 0 }),
    });

    await language.startRun('run').run(inputOf(report));

    assert.deepEqual(calls, ['exited 0']);
  });

  test('runs the build tool launches and the framework launches of one group', async () => {
    const { report, calls } = recordingReport();
    const language = languageOf({
      launches: [junitLaunch, gradleLaunch],
      requests: [],
      runTests: (request) => {
        calls.push(`tool ${request.tests.join(' ')}`);
        return Promise.resolve({ exitCode: 0 });
      },
      build: (uri) => {
        calls.push(`build ${uri}`);
        return Promise.resolve({ exitCode: 0 });
      },
      spawn: ({ config }) => {
        calls.push(`adapter ${config.mainClass}`);
        return Promise.resolve(0);
      },
    });

    await language.startRun('run').run(inputOf(report));

    assert.deepEqual(calls, [
      'tool apptest.MainTest apptest.OtherTest.runs',
      'exited 0',
      `build ${MAIN_TEST_FILE}`,
      'adapter com.intellij.rt.junit.JUnitStarter',
      'exited 0',
    ]);
  });

  test('fails a run for which the server gives no launch', async () => {
    const language = languageOf({
      launches: [],
      requests: [],
      build: () => Promise.resolve({ exitCode: 0 }),
    });

    await assert.rejects(
      language.startRun('run').run(inputOf(recordingReport().report)),
      /no way to run these tests/,
    );
  });

  // The test JVM waits for the debugger, and the server tells where.
  test('asks for a debug run in the debug profile, and attaches a debugger to the address that the server sends', async () => {
    const runs: JvmTestRunRequest[] = [];
    const attached: string[] = [];
    const { report, calls } = recordingReport();
    const input = inputOf(report);
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: (request, sink) => {
        runs.push(request);
        sink.debugger('127.0.0.1', 5005);
        return Promise.resolve({ exitCode: 0 });
      },
      attach: (attachInput, host, port) => {
        assert.equal(attachInput, input);
        attached.push(`${host}:${port}`);
        return Promise.resolve(true);
      },
    });

    await language.startRun('debug').run(input);

    assert.deepEqual(
      runs.map((run) => run.debug),
      [true],
    );
    assert.deepEqual(attached, ['127.0.0.1:5005']);
    assert.deepEqual(calls, ['exited 0']);
  });

  test('asks for no debug run in the run profile and in the coverage profile', async () => {
    const runs: JvmTestRunRequest[] = [];
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: (request) => {
        runs.push(request);
        return Promise.resolve({ exitCode: 0 });
      },
    });

    await language.startRun('run').run(inputOf(recordingReport().report));
    await language.startRun('coverage').run(inputOf(recordingReport().report));

    assert.deepEqual(
      runs.map((run) => 'debug' in run),
      [false, false],
    );
  });

  test('says in the test output that the debugger did not attach', async () => {
    const { report, calls } = recordingReport();
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: (_, sink) => {
        sink.debugger('127.0.0.1', 5005);
        return Promise.resolve({ exitCode: 0 });
      },
      attach: () => Promise.resolve(false),
    });

    await language.startRun('debug').run(inputOf(report));

    assert.deepEqual(calls, [
      'output The debugger did not attach to the tests. Stop the run to end them.\n',
      'exited 0',
    ]);
  });

  // The server fails the request of a cancelled run.
  test('reports no exit code and no failure for a cancelled build tool run', async () => {
    const { report, calls } = recordingReport();
    const token = tokenOf();
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: (_, sink) => {
        sink.output('> Task :app:test\n');
        token.isCancellationRequested = true;
        return Promise.reject(new Error('Request cancelled'));
      },
    });

    await language.startRun('run').run(inputOf(report, token));

    assert.deepEqual(calls, ['line > Task :app:test']);
  });

  test('fails the run with the failure of the server, when the run is not cancelled', async () => {
    const language = languageOf({
      launch: gradleLaunch,
      requests: [],
      runTests: () => Promise.reject(new Error('No build tool runs these tests')),
    });

    await assert.rejects(
      language.startRun('run').run(inputOf(recordingReport().report)),
      /No build tool runs these tests/,
    );
  });
});
