import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { applyToolAliases, launchTool } from './launchArguments';

describe('applyToolAliases', () => {
  test('renames each Gradle and Bazel field to the adapter field', () => {
    const gradle: Record<string, unknown> = { gradleArgs: ['--offline'] };
    applyToolAliases('gradle', gradle);
    assert.deepEqual(gradle.toolArgs, ['--offline']);

    const bazel: Record<string, unknown> = { target: '//app:main', bazelArgs: ['-c', 'dbg'] };
    applyToolAliases('bazel', bazel);
    assert.equal(bazel.projectPath, '//app:main');
    assert.deepEqual(bazel.toolArgs, ['-c', 'dbg']);
  });

  test('a wrong kind throws naming the field as the user wrote it', () => {
    assert.throws(() => applyToolAliases('gradle', { gradleArgs: '--offline' }), {
      message: '"gradleArgs" must be a list of strings',
    });
    assert.throws(() => applyToolAliases('bazel', { bazelArgs: [1] }), {
      message: '"bazelArgs" must be a list of strings',
    });
    assert.throws(() => applyToolAliases('bazel', { target: ['//app:main'] }), {
      message: '"target" must be a string',
    });
  });

  test('an absent field leaves the adapter field as it is', () => {
    const gradle: Record<string, unknown> = { toolArgs: ['--info'] };
    applyToolAliases('gradle', gradle);
    assert.deepEqual(gradle, { toolArgs: ['--info'] });

    const java: Record<string, unknown> = { gradleArgs: 'ignored' };
    applyToolAliases('java', java);
    assert.deepEqual(java, { gradleArgs: 'ignored' });
  });
});

describe('launchTool', () => {
  test('a JVM configuration asks for the plain JVM, also when the lens named a build tool', () => {
    assert.equal(launchTool('java', 'maven'), 'java');
    assert.equal(launchTool('java', undefined), 'java');
  });

  test('a tool that runs its programs from source stays, so the plain JVM does not run a Java script', () => {
    assert.equal(launchTool('java', 'javashell'), 'javashell');
  });
});
