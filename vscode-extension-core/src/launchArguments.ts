// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.

/** The kind of value a launch field holds, named as the error message names it. */
type FieldKind = 'a string' | 'a list of strings';

/** A field as the user writes it in a tool's configuration, the field the adapter reads, and its kind. */
type ToolAlias = readonly [userKey: string, adapterKey: string, kind: FieldKind];

/**
 * The fields a build-tool configuration spells in the tool's own words, by tool id (`JvmLaunchArguments.tool`). The
 * adapter reads `projectPath` and `toolArgs`; the check is here so that an error names the field the user wrote.
 */
const TOOL_ALIASES: Partial<Record<string, readonly ToolAlias[]>> = {
  gradle: [['gradleArgs', 'toolArgs', 'a list of strings']],
  bazel: [
    ['target', 'projectPath', 'a string'],
    ['bazelArgs', 'toolArgs', 'a list of strings'],
  ],
};

/**
 * The tools whose programs run from source, so that the plain JVM has no class files to run: a Java script
 * (`javashell`). A launch that names one of them keeps it, also in a JVM configuration.
 */
const SOURCE_RUN_TOOLS: Partial<Record<string, true>> = { javashell: true };

/**
 * The tool that a launch asks the server for: the [configured] tool when it runs its programs from source, else the
 * tool of the configuration type ([typeTool]). A JVM configuration asks for the plain JVM, and the server then builds
 * the module with its own tool and runs the class files. A Java script has no class files.
 */
export function launchTool(typeTool: string | undefined, configured: unknown): string | undefined {
  return typeof configured === 'string' && SOURCE_RUN_TOOLS[configured] === true
    ? configured
    : typeTool;
}

/**
 * Copies each field the [tool]'s configuration spells in the tool's words into the adapter field. An absent field
 * leaves the adapter field as it is; a field of another kind throws an error that names the field.
 */
export function applyToolAliases(tool: string, config: Record<string, unknown>): void {
  for (const [userKey, adapterKey, kind] of TOOL_ALIASES[tool] ?? []) {
    const value = config[userKey];
    if (value === undefined) continue;
    if (!hasKind(value, kind)) throw new Error(`"${userKey}" must be ${kind}`);
    config[adapterKey] = value;
  }
}

function hasKind(value: unknown, kind: FieldKind): boolean {
  return kind === 'a string'
    ? typeof value === 'string'
    : Array.isArray(value) && value.every((item) => typeof item === 'string');
}
