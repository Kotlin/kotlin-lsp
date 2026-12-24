### Kotlin LSP and VSC extension releases

This file contains TeamCity auto-generated download links that are updated on a weekly basis.
These are pre-alpha builds that are built directly from `master` branch after the initial acceptance.

### v271.6135.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.272 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
  * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-mac-amd64.vsix.sha256)
  * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-mac-aarch64.vsix.sha256)
  * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-linux-amd64.vsix.sha256)
  * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-linux-aarch64.vsix.sha256)
  * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-win-amd64.vsix.sha256)
  * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-0.0.272-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.  

  * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0.sit.sha256)
  * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0-aarch64.sit.sha256)
  * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0.tar.gz.sha256)
  * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0-aarch64.tar.gz.sha256)
  * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0.win.zip.sha256)
  * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.6135.0/kotlin-server-271.6135.0-aarch64.win.zip.sha256)

### v271.4960.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.245 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).

   :x: Build is no longer available.

- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.  

   :x: Build is no longer available.

##### Changelog

#### 🛠 LSP capabilities

* The "Copy Class" code action is now available for Kotlin classes. <!-- KTIJ-41338, LSP-2543 -->
* The "Add missing imports" source action adds the imports for all unresolved references in a Kotlin file. <!-- LSP-2708 -->
* "Rename" and "Safe Delete" ask their questions in input forms, in clients that support them. <!-- LSP-2514, LSP-2652, LSP-2666, IDEA-393789, IJPL-262598 -->
* "Go to Implementation" on a library type also finds the implementations in your project. <!-- commit 0fae6e39a619 -->

#### 🐞 Run & Debug

* "Reload Changed Classes" (HotSwap) updates the code of a running JVM debug session. The `intellij.debug.hotSwap` setting selects `manual`, `onSave` or `never`. <!-- LSP-486, LSP-2418, LSP-2419, LSP-2420, LSP-2421, LSP-2422, LSP-2423, LSP-2435, LSP-2474, LSP-2480, LSP-2503, LSP-2504, LSP-2505, LSP-2536 -->
* The new "Get Thread Dump" command shows the threads of a running debug session. <!-- LSP-2539 -->
* The debugger reports the real reason why the program stopped. <!-- LSP-2060 -->
* Large evaluation results and hover values load page by page. <!-- LSP-2277, LSP-2506, LSP-2521 -->
* "Copy Value" copies the value that the debugger shows. <!-- LSP-2441, LSP-2499, LSP-2500, LSP-2501, LSP-2516, LSP-2553, KTIJ-41189 -->
* "Set Value" works in a caller frame and in a frame of another thread. <!-- LSP-2478, LSP-2479, LSP-2508 -->
* A breakpoint condition that throws an exception stops the program and reports the error. <!-- LSP-2429, LSP-2486, LSP-2492, LSP-2493 -->
* Logpoint expressions can contain nested braces, for example lambdas. <!-- commit 3837e4f8c298 -->
* A launch shows its progress, and an attach fails at once when the connection is refused. <!-- LSP-2496, LSP-2555, LSP-2557, LSP-2292, LSP-2528 -->
* Gradle launches show the full program output. "Stop" runs the shutdown hooks and ends the child processes. Input that you type early reaches the program. <!-- LSP-2407, LSP-2415, LSP-2502, LSP-2507, LSP-2531, LSP-2538, LSP-2561, LSP-2570, LSP-2648 -->

#### 📦 Import & build systems

* Maven and Gradle import report the JDK that they use, and warn when it is the JVM of the server. <!-- LSP-2437 -->
* The `R` class resolves in Android library modules. See [LSP-2457](https://youtrack.jetbrains.com/issue/LSP-2457). <!-- GitHub #280 -->
* Android Gradle scripts no longer show a false error on `onVariants`. See [LSP-2482](https://youtrack.jetbrains.com/issue/LSP-2482). <!-- GitHub #288 -->
* KMP projects with a Java 1.x language level import correctly. <!-- LSP-2368 ⚠ -->
* The Sync view shows the import as finished before indexing ends. <!-- commit 345bec156a81 -->

#### 🚀 Performance

* The server starts faster on large projects with a cached index. <!-- commits 5dc219feda8c, 7b98546a29cb, 9e7ab7d275ba, f9efa7204a4d -->
* Lookup of top-level Kotlin declarations and re-indexing of large files are faster. <!-- LSP-1689, LSP-2678, LSP-2632 -->

#### 🐛 Bug fixes

* The Kotlin inlay hint settings in VS Code now take effect. The four `jetbrains.kotlin.hints.settings.*` settings are now `jetbrains.kotlin.hints.*`, so set them again if you used the old names. <!-- LSP-2568 -->
* Renaming a file renames only the class of that file, and does not affect its inheritors. <!-- LSP-2554 -->
* Renaming a Java getter or setter that Kotlin uses as a property renames both accessors. <!-- LSP-2590, LSP-2591, LSP-2592, KTIJ-41280 -->
* One undo reverts a whole refactoring. <!-- LSP-2617, LSP-2672 -->
* "Find References" keeps its results when one searcher fails. <!-- LSP-2336 -->
* The `soutv` template now properly expands in Kotlin. <!-- LSP-2562 -->
* The quick fix that removes an empty primary constructor works. <!-- LSP-2586 -->
* "Suspend Thread" works correctly. <!-- LSP-2404, LSP-2405, LSP-2509, LSP-2529, LSP-2532, LSP-2563 -->
* "Restart Frame" is no longer available on the async stack trace label. <!-- LSP-2451 -->
* On Windows, the launcher passes the standard input and output correctly. <!-- LSP-2235, LSP-2410 -->
* Many other small improvements and bug fixes.

### v271.3588.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.162 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
  * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-mac-amd64.vsix.sha256)
  * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-mac-aarch64.vsix.sha256)
  * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-linux-amd64.vsix.sha256)
  * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-linux-aarch64.vsix.sha256)
  * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-win-amd64.vsix.sha256)
  * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-0.0.162-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.  

  * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0.sit.sha256)
  * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0-aarch64.sit.sha256)
  * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0.tar.gz.sha256)
  * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0-aarch64.tar.gz.sha256)
  * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0.win.zip.sha256)
  * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.3588.0/kotlin-server-271.3588.0-aarch64.win.zip.sha256)

##### Changelog

#### 🛠 LSP capabilities

* "Surround With" is now available for Kotlin expressions and statements. <!-- LSP-2288, LSP-2345 -->
* The Safe Delete code action is now available for Kotlin declarations. See [IDEA-394402](https://youtrack.jetbrains.com/issue/IDEA-394402).
* Set `intellij.completion.caseSensitivity` to `none` for case-insensitive completion. Restart the server to apply the setting. <!-- LSP-2011 -->
* Go to Definition and hover now work inside decompiled library classes. <!-- LSP-81 -->
* KDoc parameter, return, and exception sections now appear as Markdown in hover, completion, and signature help. <!-- LSP-239 -->
* The Kotlin outline now includes local functions, local classes, and object literals. <!-- LSP-386 -->
* Workspace symbol search accepts `Class.member` queries and qualified names from Copy Reference. <!-- LSP-2334 -->
* The server imports project inspection profiles by default, including settings for shared file scopes. <!-- LSP-2175, LSP-2078 -->
* Inspection settings refresh when you edit a project profile, including unsaved edits. <!-- LSP-2192 -->
* An inspection warning offers a menu to suppress or disable the inspection. Supported inspections also let you edit their options. <!-- LSP-2170, LSP-2195, LSP-1710, LSP-2367, LSP-1234, LSP-2250, LSP-2258 -->
* "Go to Test" and "Go to Test Subject" navigate between Kotlin code and its tests. <!-- LSP-2166 -->

#### 📦 Import & build systems

* Analysis uses the Gradle toolchain JDK or the configured Maven JDK instead of an unrelated detected JDK. <!-- LSP-2230, LSP-2229 -->
* Gradle import can use JDKs known to the server, including on Windows ARM64. <!-- LSP-2236 -->
* Gradle import handles isolated projects when an included build has subprojects. See [LSP-2156](https://youtrack.jetbrains.com/issue/LSP-2156).
* Maven import keeps source and resource directories beside a module directory. <!-- LSP-2246 -->
* Relative paths in `intellij.projects` resolve from the directory of the configuration file. <!-- commit 560a28148b3c -->
* Maven import excludes dependency types that do not belong on the class path. <!-- LSP-2308 -->

#### 🐞 Run & Debug

* Breakpoints can suspend one thread or all threads in clients that support breakpoint modes. <!-- LSP-1456 -->
* For local sessions, `console: externalTerminal` opens an operating system terminal window. <!-- LSP-2210 -->
* `java.test.config` supports environment files, a Java executable, encoding, extra class paths, module paths, and tasks before and after a run. <!-- LSP-2169 -->
* Stack trace links in run and test output navigate to a more precise location in Kotlin code. <!-- LSP-2321 -->
* Restart Frame works inside `try/finally` blocks and reports when a frame cannot restart. <!-- LSP-2144 -->
* The Debug Console shows debugger messages, including when another thread reaches a breakpoint. <!-- LSP-2146 -->

#### 🚀 Performance

* The server avoids repeated imports when file watcher events are lost and the build scripts have not changed. <!-- LSP-2199 -->

#### 🐛 Bug fixes

* False positive "Function name should start with a lowercase letter" inspection for `@Composable` functions is fixed. See [LSP-920](https://youtrack.jetbrains.com/issue/LSP-920), [#176](https://github.com/Kotlin/kotlin-lsp/issues/176), and [#191](https://github.com/Kotlin/kotlin-lsp/issues/191).
* Diagnostics wait for the initial import and indexing to finish, then refresh automatically. <!-- LSP-2283 -->
* Inlay hints and code lenses refresh after indexing finishes. <!-- LSP-2400, commit 85fc2d352540 -->
* Clients that pull diagnostics refresh other open files after a document changes. <!-- LSP-2158 -->
* Call Hierarchy finds calls to local Kotlin functions. <!-- LSP-1026 -->
* Refactorings ask for confirmation when they find conflicts before applying changes. <!-- LSP-2208 -->
* Find References reports the reference name instead of the whole qualified expression. <!-- LSP-2150 -->
* Adding or removing a workspace folder preserves the index entries of the other folders. <!-- LSP-2168 -->
* Lazy values in the debugger finish loading instead of showing an endless loading indicator. <!-- LSP-2247 -->
* A malformed selected inspection profile falls back to the default settings. <!-- LSP-2266 -->
* Code action notifications show plain text instead of raw HTML. <!-- LSP-2366 -->
* Moving Kotlin files or directories can now replace an existing destination, if selected. <!-- LSP-1531 -->

### v271.2085.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.86 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
  * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-mac-amd64.vsix.sha256)
  * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-mac-aarch64.vsix.sha256)
  * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-linux-amd64.vsix.sha256)
  * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-linux-aarch64.vsix.sha256)
  * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-win-amd64.vsix.sha256)
  * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-0.0.86-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.  

  * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0.sit.sha256)
  * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0-aarch64.sit.sha256)
  * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0.tar.gz.sha256)
  * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0-aarch64.tar.gz.sha256)
  * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0.win.zip.sha256)
  * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/271.2085.0/kotlin-server-271.2085.0-aarch64.win.zip.sha256)

##### Changelog

#### 🛠 LSP capabilities

* The type hierarchy (supertypes and subtypes) is now available for Kotlin. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/197>. <!-- LSP-505 -->
* More Kotlin quick fixes are available, for example "Rename identifier", "Convert object literal to lambda", "Remove `inner` modifier" and "Remove annotation argument". <!-- LSP-1767, LSP-1797, LSP-1847, LSP-1956 -->
* An inspection warning now offers code actions that suppress it for a statement, a function or a class. <!-- LSP-1936 -->
* Quick fixes show their full names instead of their general family names. <!-- LSP-1990 -->
* Named arguments and labels get their own semantic highlighting. <!-- LSP-1934 -->
* The outline and the breadcrumbs show the signatures of Kotlin functions and properties. <!-- LSP-2050 -->
* Go to Definition returns the range of the symbol under the cursor, so Ctrl/Cmd+hover underlines the full name. <!-- LSP-1976 -->
* Renaming or moving a package now creates a missing destination directory. <!-- LSP-1913 -->

#### 📦 Import & build systems

* Kotlin Multiplatform Gradle projects are now imported, with the common and platform source sets and the KMP libraries. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/3>. <!-- LSP-1904, LSP-2237 -->
* Gradle and Maven import honor `JAVA_HOME`. <!-- LSP-882 -->
* Gradle and Maven import mark the build output directories as generated sources. <!-- LSP-1897 -->
* Maven import finds the Kotlin source directories when the execution has the id `kotlin-compile`. <!-- LSP-2246 -->
* JPS import supports the package prefix of a source root. <!-- LSP-1896 -->
* The server uses the Gradle Tooling API 9.8.0. <!-- LSP-1939 -->
* The workspace import finishes after a VCS update. <!-- LSP-2085 -->

#### 🐞 Run & Debug

* You can now run and debug JUnit and TestNG tests from code lenses and from the VS Code Test Explorer. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/35>. <!-- LSP-1884, LSP-1744, LSP-1773, LSP-1892, LSP-1893, LSP-1917, LSP-1920, LSP-1921, LSP-1928, LSP-2064 -->
* The `java.test.config` setting sets the VM options, the environment, the working directory and the JUnit tags of the test JVM. <!-- LSP-1664 -->
* Stepping skips JDK classes, synthetic methods and Kotlin internals by default. The new `stepFilters` launch option changes this. <!-- LSP-1481, LSP-1951 -->
* The call stack keeps the frames of suspend functions, and labels the async and hidden frames. <!-- LSP-1861, LSP-1947, LSP-1952, LSP-1820 -->
* The call stack loads faster. <!-- LSP-1819 -->
* The Variables view shows top-level properties and static members, and shows large collections page by page. <!-- LSP-917, LSP-1840 -->
* A debugger hover evaluates the expression at the mouse position. <!-- LSP-1734 -->
* The debugger handles cancel requests, and a closed connection no longer leaves requests without an answer. <!-- LSP-1645, LSP-1650, LSP-1821, LSP-1864, LSP-1865 -->

#### 🚀 Performance

* Kotlin analysis no longer stalls other requests when the server is low on memory. <!-- LSP-958, LSP-1636, LSP-1642, LSP-2005 -->
* Faster message handling, library source indexing and workspace symbol search, with lower memory use. <!-- LSP-1937, LSP-1977, LSP-1964, LSP-1929, LSP-1940 -->
* Quick fixes send only the changed text, not the whole file. <!-- LSP-1932 -->

#### 🐛 Bug fixes

* Diagnostics and quick fixes no longer disappear after an inspection restart or a file change on disk. <!-- LSP-1963, LSP-2006 -->
* The highlighting is no longer stale after Git changes an open file. <!-- LSP-1993 -->
* The debug console evaluates an expression with side effects again on each run. <!-- LSP-1790 -->
* The Variables view shows the new value after "Set Value". <!-- LSP-1181 -->
* Disabling a breakpoint after a hit no longer disables the dependent breakpoints. <!-- LSP-534 -->
* A line breakpoint can no longer be set on a field declaration. <!-- LSP-456 -->
* "Extract variable" no longer logs a read access error. <!-- LSP-1908 -->
* Reinstalling, restarting or updating the extension no longer leaves an extra or outdated server. <!-- LSP-1910, LSP-2026 -->
* On Windows, the server no longer needs the Visual C++ Redistributable package. <!-- LSP-2116 -->
* Many other small improvements and bug fixes.

### v263.7084.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.27 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
    * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-0.0.27-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.

    * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0.sit.sha256)
    * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.7084.0/kotlin-server-263.7084.0-aarch64.win.zip.sha256)

##### Changelog

#### 🐞 Run & Debug

* Step Over and Step Into now work inside Kotlin scope functions, such as `with`, `let`, and `also`. <!-- LSP-1476 -->
* Async stack traces for coroutines are now available when you debug a launch, also for a Gradle launch configuration. <!-- LSP-1476, LSP-1803, LSP-1995 -->

#### 🐛 Bug fixes

* Various small improvements and bug fixes.

### v263.6379.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.13 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
    * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-0.0.13-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.

    * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0.sit.sha256)
    * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.6379.0/kotlin-server-263.6379.0-aarch64.win.zip.sha256)

##### Changelog

#### 🛠 LSP capabilities

* New refactorings available for Kotlin: "Extract variable" and "Inline local variable". <!-- LSP-566, LSP-845 -->
* Moving Kotlin files is improved. You can now move packages, several files, and several packages
  at once. The refactoring shows an error message
  when a step fails. <!-- LSP-1835, LSP-1832, LSP-1833, LSP-1846, LSP-1298, LSP-1852 -->
* Hover on a bounded type parameter now shows the upper bound (for example `T : Any`). <!-- LSP-759 -->

#### 🐞 Run & Debug

* The debugger supports the "Dump threads" request. <!-- LSP-1750 -->
* Hidden frames from libraries are now visible in the call stack. <!-- LSP-1792 -->
* The debugger no longer offers "Set value" for final variables. <!-- LSP-1182 -->
* The Gradle launch init script now compiles on Gradle 6. <!-- LSP-1871 -->

#### 📦 Import & build systems

* Gradle import detects the correct Java language version. <!-- LSP-1732 -->
* Maven import reads the credentials from `settings.xml`. <!-- LSP-1814 -->

#### 🚀 Performance

* Indexing of library and SDK sources starts later, and the diagnostics are faster for large files. <!-- LSP-1056, LSP-1749, LSP-1905 -->
- Computing inspections is now done on a separate thread pool, which prevents other requests from stalling . <!-- LSP-1858 --> 

#### 🐛 Bug fixes

* Fixed a `NullPointerException` in the package directory cache. <!-- LSP-1811 -->
* Many other small improvements and bug fixes.

### v263.4702.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.12 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server) and [OpenVSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
    * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-0.0.12-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.

    * [Download for macOS-x64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0.sit.sha256)
    * [Download for macOS-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download.jetbrains.com/language-server/kotlin-server/263.4702.0/kotlin-server-263.4702.0-aarch64.win.zip.sha256)

##### Changelog

> [!NOTE]
> "Kotlin by JetBrains" is now on the [Open VSX Registry](https://open-vsx.org/extension/JetBrains/kotlin-server).
> You can install it in Cursor, VSCodium, and other VS Code forks. <!-- LSP-1425, LSP-1227 -->
>
> JetBrains also released "Java and Kotlin by IntelliJ IDEA", which supports both languages.
> If you install it while "Kotlin by JetBrains" is present, it offers to remove this extension.
> This is expected. Two language servers must not run at the same time. <!-- LSP-1422 -->
>
> Find out more at <https://www.jetbrains.com/help/intellij-vscode/About-instance.html>.

> [!IMPORTANT]
> When the extension first starts, it now asks you to choose a Region and a Data Sharing option.
> The language server does not start until you choose both.
> You can change them later in the VS Code settings. <!-- LSP-1344, LSP-550, LSP-1424 -->

#### 🛠 LSP capabilities

* Most of the Kotlin intentions from the IntelliJ Kotlin plugin are now available in Kotlin LSP. <!-- LSP-569 -->
  <!-- LSP-157, LSP-1216, LSP-1255, LSP-1403, LSP-1753, LSP-1624 -->
* Code lenses above a Kotlin `main` function now let you run or debug it. <!-- LSP-1321, LSP-1323 -->
* "Organize Imports" is now available as a Source Action. <!-- LSP-1212 -->
* Live template completion now works in Kotlin (e.g. `main`, `sout`, or `if`). <!-- LSP-1622 -->
* You can now move Kotlin files while preserving correct imports and references in other files. <!-- LSP-1319 -->
  * Moving entire folders is not supported yet.
* Workspace symbol search now finds symbols in libraries. <!-- LSP-1179 -->
* A new status bar widget shows the server state and lets you restart the server. <!-- LSP-1170 -->

#### 🐞 Run & Debug

* The extension reads `launch.json`, and it can launch a JVM application. <!-- LSP-1207, LSP-1051 -->
* Completion works in the debug console. Evaluation no longer stops at "Collecting Data".
  <!-- LSP-1304, LSP-451 -->

#### 📦 Import & build systems

* You can now import more than one project from a single workspace. The `intellij.projects` setting
  lists each project with its build system and its path. This covers a monorepo, and a directory
  that holds several independent projects. Find out more at
  <https://www.jetbrains.com/help/intellij-vscode/Project-import.html>. <!-- LSP-960, LSP-1302 -->
* The workspace now reloads automatically when you edit and save a build script. A new setting controls the reload.
  It can reload always, ask first, or never reload. New commands are also added: "Reimport
  Project" and "Clear Caches and Restart".
* Gradle sync now downloads the library sources by default. This makes source lookup work in a
  library. The first sync takes more time. <!-- LSP-1192 -->
* The server uses the Gradle Tooling API 9.5.0. <!-- LSP-1095 -->
* Gradle import uses the JRE of the language server when `JAVA_HOME` is not set. Maven import now
  honors the `java-home` entry of the `intellij.projects` setting.
  <!-- LSP-1148, LSP-1497 -->
* Maven: the importer honors the compiler arguments, and the spurious jar warnings are gone.
  Maven import works on Windows. <!-- LSP-940, LSP-489, LSP-1560 -->
* Better import of a multi-root workspace. The extension also tells you when the project root
  holds more than one build system. <!-- LSP-1409, LSP-1407, LSP-1615 -->
* Indexing now reports the progress as a percentage. <!-- LSP-1256, LSP-883 -->
* Build tool output goes to a separate VS Code output channel. <!-- LSP-679 -->
* The extension now activates automatically when there is a build file somewhere in the project. <!-- LSP-1000 -->

#### ⌨️ Editor / typing

* More Enter-key fixes in a string template. Pressing Enter no longer inserts an incorrect string
  concatenation. <!-- LSP-1141, LSP-1367, LSP-1391, LSP-1392 -->
* "Toggle line comment" action works again. <!-- LSP-1176 -->

#### 🚀 Performance

* Faster indexing, and fewer stalls during and after the project import.
  The local inspections also run faster. <!-- LSP-115, LSP-1235, LSP-1248, LSP-278 -->

#### 🐛 Bug fixes

* Import of an Android Gradle project no longer fails with a `ClassCastException`. Fixes
  <https://github.com/Kotlin/kotlin-lsp/issues/243>. <!-- LSP-1561 -->
* Windows: the analyzer database moved from the roaming profile to `%LOCALAPPDATA%`. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/215>. <!-- LSP-1004 -->
* The server now closes the OS file handles for the JAR files it opens. <!-- LSP-244 -->
* The server uses the proxy settings of VS Code. <!-- LSP-1532 -->
* Many other small improvements and bug fixes.

### v262.9593.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.6 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server).
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-0.0.6-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.

    * [Download for macOS-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0.sit.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.9593.0/kotlin-server-262.9593.0-aarch64.win.zip.sha256)


##### Changelog

> [!NOTE]
> This is a minor release based on [v262.8190.0](https://github.com/Kotlin/kotlin-lsp/releases/tag/kotlin-lsp%2Fv262.8190.0). See its changelog for the recent changes.

### v262.8190.0
- :test_tube: "Kotlin by JetBrains" extension v0.0.5 for VS Code

  Includes Kotlin Language Server bundled for use with Visual Studio Code.

  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server).
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-0.0.5-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.

    * [Download for macOS-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0.sit.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/language-server/kotlin-server/262.8190.0/kotlin-server-262.8190.0-aarch64.win.zip.sha256)

##### Changelog

> [!NOTE]
> This is a minor release based on [v262.7569.0](https://github.com/Kotlin/kotlin-lsp/releases/edit/kotlin-lsp%2Fv262.7569.0). See it's changelog for the recent changes.

#### 🐛 Bug fixes

- Fixed an issue with the extension importing nested projects too eagerly, resulting in huge workspace caches. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/213>. <!-- LSP-1288 -->

### v262.7569.0
- :test_tube: **"Kotlin by JetBrains" extension v0.0.4 for VS Code **

  Includes Kotlin Language Server bundled for use with Visual Studio Code. 
  
  The extension is also available on the [VS Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server).
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-0.0.4-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**

  Standalone Kotlin Language Server version for editors other than VS Code.
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0.sit.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.7569.0/kotlin-server-262.7569.0-aarch64.win.zip.sha256)

##### Changelog

#### 🎉 Extension is now published to the VS Code Marketplace

* "Kotlin by JetBrains" is now available on the [Visual Studio Code Marketplace](https://marketplace.visualstudio.com/items?itemName=JetBrains.kotlin-server), and can be installed to VS Code directly.
* VS Code extension is now distributed under the [JetBrains Free Plugin License](LICENSE.txt) instead of Apache 2.0. <!-- LSP-947 -->

> [!WARNING]
> "Kotlin by JetBrains" extension now has a different VS Code Marketplace ID:
>
> Old one: `jetbrains.kotlin`
>
> New one: `jetbrains.kotlin-server`
>
> When you install a newer `jetbrains.kotlin-server`, a dialog will offer to uninstall the older `jetbrains.kotlin` extension, if present.
>  <details>
>  <summary>Example of the dialog.</summary>
>  <img width="263" height="292" alt="image" src="https://gist.github.com/user-attachments/assets/d909ceef-e1d8-4709-87eb-290eb5334e14" />
>  </details>
>
> Accept it and reload the window — the new extension cannot properly activate while the old `jetbrains.kotlin`
> extension is present.

#### 🛠 LSP capabilities

* Workspace model is now persisted across server restarts, which reduces cold-start time on subsequent launches of the same project. <!-- LSP-198 -->
* New inspections from the IntelliJ Kotlin Plugin:
    * [KTIJ-20597](https://youtrack.jetbrains.com/issue/KTIJ-20597): Replace `myMap.map { it.ket }.toSet()` chains with direct call on `myMap.keys`.

#### 📦 Import & build systems

* More fine-grained progress reporting during project import in VS Code. <!-- LSP-948 -->
* The Kotlin LSP document selector now also covers `.java` files in mixed Kotlin/Java projects, improving cross-language updates when Java files change. <!-- LSP-1053 -->

#### ⌨️ Editor / typing

* Various Enter-key and auto-indent handling fixes — multi-line strings, multi-line comments, KDoc, class type parameter/argument lists, function parameter lists, and more. <!-- LSP-988, LSP-994, LSP-1060, LSP-1101, LSP-1103, LSP-1104, LSP-1105 -->
* Correct handling of CRLF line endings in document edits, bracket/parenthesis completion, and extra-line insertion. <!-- LSP-1043, LSP-1058, LSP-1082 -->
* Completion of multi-line comments. <!-- LSP-1086 -->

#### 🐛 Bug fixes

* Kotlin `languageVersion` is now propagated from Gradle and Maven into the imported workspace, matching IntelliJ behavior. <!-- LSP-1097 -->
* Gradle import no longer throws `NoSuchElementException` when no JDK is configured — a clearer error is surfaced instead. <!-- LSP-1147 -->
* False positive `REDUNDANT_ELSE_IN_WHEN` diagnostic is addressed. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/190> and <https://github.com/Kotlin/kotlin-lsp/issues/124>. <!-- LSP-1035 -->
* Document URLs are now computed correctly for unsaved/orphan files. Potentially fixes <https://github.com/Kotlin/kotlin-lsp/issues/185>. <!-- LSP-1016 -->
* Hover documentation links now use properly rendered URIs, fixing broken links on Windows and for project paths that contain spaces. <!-- LSP-1074, LSP-1098 -->
* "Find References" of Kotlin type aliases is now supported. <!-- LSP-1075 -->
* `Format Document` now applies to files created from templates. <!-- LSP-928 -->
* `PROJECT_NAME` interpolation in file templates is now resolved correctly. <!-- LSP-998 -->
* Fixed the broken link to `file_templates.md` in extension settings. <!-- LSP-995 -->
* Many other small improvements and bug fixes.

#### Other

* :rocket: Completion and auto-import performance improvements, including a fix for the regression introduced by the RocksDB migration. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/193>. <!-- LSP-893, LSP-1041, LSP-1064, LSP-1081 -->
* The server now reports its log file location to the client on startup. <!-- LSP-1022 -->
* Background coroutine exceptions are now captured and reported properly in the server log. <!-- LSP-1021 -->
* `.editorconfig` files outside source roots are now honored. <!-- LSP-1070 -->
* Fix for serialization of empty/optional values when handling LSP requests. Related to <https://github.com/Kotlin/kotlin-lsp/issues/104>. <!-- LSP-1093 -->

### v262.4739.0
- :test_tube: **Kotlin LSP for VS Code Extension**
  Includes Kotlin Language Server bundled for use with Visual Studio Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-mac-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-mac-amd64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-linux-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-linux-amd64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-win-amd64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-win-amd64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP Archive**
  Standalone Kotlin Language Server version for editors other than VS Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0.sit.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-aarch64.sit)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-aarch64.sit.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0.tar.gz.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-aarch64.tar.gz)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-aarch64.tar.gz.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0.win.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-aarch64.win.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.4739.0/kotlin-server-262.4739.0-aarch64.win.zip.sha256)

##### Changelog

#### 🛠 LSP capabilities

* Call hierarchy (`textDocument/prepareCallHierarchy`, `callHierarchy/incomingCalls`, `callHierarchy/outgoingCalls`) — invoke "Show Call Hierarchy" / "Show Incoming/Outgoing Calls" on a Kotlin function or property to see who calls it and which symbols it calls. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/143>. <!-- LSP-487 -->
* Code folding (`textDocument/foldingRange`) — Kotlin function and class bodies, blocks, imports, and multiline comments can now be collapsed in the editor. <!-- LSP-655 -->
* Smart insertion of parentheses, braces, and quotes — auto-pairing and overtyping work for KDoc brackets, string templates, raw strings, generic angle brackets, `when` / lambda braces, and char literals. <!-- LSP-283 -->
* File templates (IntelliJ-style) — newly created Kotlin files are generated from configurable templates that support predefined variables and conditional expressions. Templates are configured through VS Code settings. <!-- LSP-814 -->

#### 🐛 Bug fixes

* `override` completion no longer throws an exception on methods that carry annotations. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/160>. <!-- LSP-798 -->
* Kotlin compiler settings (including compiler plugins like Compose) are now correctly computed for non-standard Gradle source sets — i.e., anything beyond `main` and `test`. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/169>. <!-- LSP-835 -->
* Cross-language references in mixed Kotlin/Java projects with non-standard Gradle source sets are now resolved correctly. Fixes <https://github.com/Kotlin/kotlin-lsp/issues/166>.

#### :test_tube: Experimental features

> [!WARNING]
> The features listed in this section are not finalized.
>
> They may contain bugs and are likely to change significantly in future releases — do not depend on their current behavior.

* Import of Android projects is now supported by Kotlin LSP :tada: <!-- LSP-842 -->
* :bug: Debug Adapter Protocol (DAP) for Kotlin — attach to a running JVM, set line breakpoints, pause/resume, step over/in, inspect threads, stack frames, and variables, and evaluate simple expressions. <!-- LSP-422 -->

#### Other

* :rocket: Index storage migrated to RocksDB — more robust state management and better performance. <!-- LSP-662 -->
* VS Code extension settings have been renamed from `kotlinLSP.*` to `intellij.*`. <!-- LSP-807 -->
* New `intellij.buildTool` setting controls which build-system importer should be preferred. <!-- LSP-807 -->
* :package: New bundling layout — use the `bin/intellij-server` executable to launch the standalone server. The legacy `kotlin-lsp.sh` launcher is deprecated and will be removed in future releases. <!-- LSP-884 -->
* Standalone archives are now platform-specific: `.sit` for macOS, `.tar.gz` for Linux, and `.zip` for Windows. <!-- LSP-884 -->
* `stdio` mode stability — the JVM's own stdout is now isolated from the LSP framing channel, so unexpected output from the JVM no longer corrupts the protocol stream. <!-- LSP-817 -->
* :warning: Kotlin LSP now requires JDK 25 to run. <!-- IJPL-221307 -->

### v262.2310.0
- :test_tube: **Kotlin LSP for VS Code Extension**
  Includes Kotlin Language Server bundled for use with Visual Studio Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-x64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-x64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-x64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP ZIP Archive**
  Standalone Kotlin Language Server version for editors other than VS Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-x64.zip.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-mac-aarch64.zip.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-x64.zip.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-linux-aarch64.zip.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-x64.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.2310.0/kotlin-lsp-262.2310.0-win-aarch64.zip.sha256)

##### Changelog

> [!IMPORTANT]
> This is the second hotfix release for [v262.1668.0](https://github.com/Kotlin/kotlin-lsp/releases/edit/kotlin-lsp%2Fv262.1668.0).
>
> The second fix is related to disabling faulty parts of a JVM DAP adapter (which is currently a WIP).
> 
> The changelog below comes from the v262.1668.0 release and is repeated here for clarity.


#### 🔧 Kotlin 2.3.0 support

* [Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) is out and supported by Kotlin LSP :tada:

#### 🛠 LSP capabilities

* Import of Maven projects is now supported
* Import of Gradle projects is now more robust
* "Go to Type Definition" (`typeDefinition`) for Kotlin symbols
* "Go to Implementation" (`implementation`) for Kotlin symbols
* New code actions are supported:
    * "Add names to call arguments"
    * "Specify type explicitly"
    * "Add import" quick fixes for unresolved references
* New inspections from the IntelliJ Kotlin Plugin:
    * [KTIJ-32563](https://youtrack.jetbrains.com/issue/KTIJ-32563): Detects inefficient/redundant operations on `Flow` from `kotlinx.coroutines`
    * [KTIJ-35457](https://youtrack.jetbrains.com/issue/KTIJ-35457), [KTIJ-35456](https://youtrack.jetbrains.com/issue/KTIJ-35456): Inspections for migrating to [new experimental name-based destructuring](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0438-name-based-destructuring.md) (KEEP-0438)
    * [KTIJ-35642](https://youtrack.jetbrains.com/issue/KTIJ-35642): Suggests converting properties with getters to use explicit backing fields (Kotlin 2.0+)
* Compiler plugins like `kotlinx.serialization` and `AllOpen` are now fully supported

#### ✨ UX improvements

* "Go to Symbol" now works faster due to improved performance of "Workspace Symbols" requests
* Distribution size has been reduced by > 30% (from 600 MB down to 400 MB)
* Various other performance improvements

#### 🐛 Bug fixes

* Fixed caret misplacement and exceptions after invoking code completion
* Angular brackets are no longer highlighted as unmatched in the editor
* Various memory leaks fixed

### v262.1817.0
- :test_tube: **Kotlin LSP for VS Code Extension**
  Includes Kotlin Language Server bundled for use with Visual Studio Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-x64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-x64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-x64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP ZIP Archive**
  Standalone Kotlin Language Server version for editors other than VS Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-x64.zip.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-mac-aarch64.zip.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-x64.zip.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-linux-aarch64.zip.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-x64.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1817.0/kotlin-lsp-262.1817.0-win-aarch64.zip.sha256)

##### Changelog

> [!IMPORTANT]
> This is a hotfix release for [v262.1668.0](https://github.com/Kotlin/kotlin-lsp/releases/edit/kotlin-lsp%2Fv262.1668.0).
>
> The fix is related to unexpected warnings being printed to STDIO at the start of the server.
> It disables them to avoid potential problems with different LSP clients.
>
> The changelog below comes from the v262.1668.0 release and is repeated here for clarity.


#### 🔧 Kotlin 2.3.0 support

* [Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) is out and supported by Kotlin LSP :tada:

#### 🛠 LSP capabilities

* Import of Maven projects is now supported
* Import of Gradle projects is now more robust
* "Go to Type Definition" (`typeDefinition`) for Kotlin symbols
* "Go to Implementation" (`implementation`) for Kotlin symbols
* New code actions are supported:
    * "Add names to call arguments"
    * "Specify type explicitly"
    * "Add import" quick fixes for unresolved references
* New inspections from the IntelliJ Kotlin Plugin:
    * [KTIJ-32563](https://youtrack.jetbrains.com/issue/KTIJ-32563): Detects inefficient/redundant operations on `Flow` from `kotlinx.coroutines`
    * [KTIJ-35457](https://youtrack.jetbrains.com/issue/KTIJ-35457), [KTIJ-35456](https://youtrack.jetbrains.com/issue/KTIJ-35456): Inspections for migrating to [new experimental name-based destructuring](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0438-name-based-destructuring.md) (KEEP-0438)
    * [KTIJ-35642](https://youtrack.jetbrains.com/issue/KTIJ-35642): Suggests converting properties with getters to use explicit backing fields (Kotlin 2.0+)
* Compiler plugins like `kotlinx.serialization` and `AllOpen` are now fully supported

#### ✨ UX improvements

* "Go to Symbol" now works faster due to improved performance of "Workspace Symbols" requests
* Distribution size has been reduced by > 30% (from 600 MB down to 400 MB)
* Various other performance improvements

#### 🐛 Bug fixes

* Fixed caret misplacement and exceptions after invoking code completion
* Angular brackets are no longer highlighted as unmatched in the editor
* Various memory leaks fixed

### v262.1668.0
- :test_tube: **Kotlin LSP for VS Code Extension**
  Includes Kotlin Language Server bundled for use with Visual Studio Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-x64.vsix.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-aarch64.vsix.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-x64.vsix.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-aarch64.vsix.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-x64.vsix.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-aarch64.vsix.sha256)


- :card_index_dividers: **Standalone Kotlin LSP ZIP Archive**
  Standalone Kotlin Language Server version for editors other than VS Code
    * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-x64.zip.sha256)
    * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-mac-aarch64.zip.sha256)
    * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-x64.zip.sha256)
    * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-linux-aarch64.zip.sha256)
    * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-x64.zip.sha256)
    * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/262.1668.0/kotlin-lsp-262.1668.0-win-aarch64.zip.sha256)

##### Changelog

#### 🔧 Kotlin 2.3.0 support

* [Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) is out and supported by Kotlin LSP :tada:

#### 🛠 LSP capabilities

* Import of Maven projects is now supported
* Import of Gradle projects is now more robust
* "Go to Type Definition" (`typeDefinition`) for Kotlin symbols
* "Go to Implementation" (`implementation`) for Kotlin symbols
* New code actions are supported:
    * "Add names to call arguments"
    * "Specify type explicitly"
    * "Add import" quick fixes for unresolved references
* New inspections from the IntelliJ Kotlin Plugin:
    * [KTIJ-32563](https://youtrack.jetbrains.com/issue/KTIJ-32563): Detects inefficient/redundant operations on `Flow` from `kotlinx.coroutines`
    * [KTIJ-35457](https://youtrack.jetbrains.com/issue/KTIJ-35457), [KTIJ-35456](https://youtrack.jetbrains.com/issue/KTIJ-35456): Inspections for migrating to [new experimental name-based destructuring](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0438-name-based-destructuring.md) (KEEP-0438)
    * [KTIJ-35642](https://youtrack.jetbrains.com/issue/KTIJ-35642): Suggests converting properties with getters to use explicit backing fields (Kotlin 2.0+)
* Compiler plugins like `kotlinx.serialization` and `AllOpen` are now fully supported

#### ✨ UX improvements

* "Go to Symbol" now works faster due to improved performance of "Workspace Symbols" requests
* Distribution size has been reduced by > 30% (from 600 MB down to 400 MB)
* Various other performance improvements

#### 🐛 Bug fixes

* Fixed caret misplacement and exceptions after invoking code completion 
* Angular brackets are no longer highlighted as unmatched in the editor
* Various memory leaks fixed

### v261.13587.0
- :test_tube: **Kotlin LSP for VS Code Extension**
  Includes Kotlin Language Server bundled for use with Visual Studio Code
  * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-x64.vsix.sha256)
  * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-aarch64.vsix.sha256)
  * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-x64.vsix.sha256)
  * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-aarch64.vsix.sha256)
  * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-x64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-x64.vsix.sha256)
  * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-aarch64.vsix)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-aarch64.vsix.sha256)

- :card_index_dividers: **Standalone Kotlin LSP ZIP Archive**
  Standalone Kotlin Language Server version for editors other than VS Code  
  * [Download for macOS-x64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-x64.zip.sha256)
  * [Download for macOS-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-mac-aarch64.zip.sha256)
  * [Download for Linux-x64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-x64.zip.sha256)
  * [Download for Linux-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-linux-aarch64.zip.sha256)
  * [Download for Windows-x64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-x64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-x64.zip.sha256)
  * [Download for Windows-arm64](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-aarch64.zip)&nbsp;&nbsp;|&nbsp;&nbsp;[SHA-256 checksum](https://download-cdn.jetbrains.com/kotlin-lsp/261.13587.0/kotlin-lsp-261.13587.0-win-aarch64.zip.sha256)

##### Changelog

#### 🛠 LSP capabilities

* Full support of inlay hints with a fine-grained configuration via `jetbrains.kotlin.hints.*` LS settings

#### ✨ UX improvements

* Zero-dependencies platform-specific builds -- no JDK required by default, the language server bundles its own
* Code completion revamp: suggesting order is now on par with IJ and more relevant
* Code completion latency is ~30% better
* `kotlinLSP.jdkForSymbolResolution` option to specify JDK version that will be used as a dependency for symbol resolution
* LS now checks JDK/Gradle versions compatibility and fails gracefully in the case of incompatible changes
* Indicies are now stored in a dedicated folder and are properly shared between multiple projects and LS instances
* All inspections and intentions are now using `mod command` which a more robust approach for LSP-like protocols

#### Other

* More indexing fixes on Windows
* Smaller bundle size on every platform
* Improved Gradle import performance
* Better JDK selection for Gradle import when multiple options are present
* Native filewatcher lib is now signed on OS X in release builds
* Native filewatcher lib is now linked with `libgcc` statically
* Compiler plugins support for JPS and .json-based imports


### v0.253.10629
- :test_tube: **Kotlin for VS Code Extension**  
  Includes the Kotlin Language Server bundled for use with Visual Studio Code.  

   :x: Build is no longer available.

- :card_index_dividers: **Kotlin Language Server (Standalone ZIP)**  
  Standalone version of the Kotlin LSP for editors other than VS Code.  

   :x: Build is no longer available.


##### Changelog

#### 🛠 LSP capabilities
* Rename refactoring (`textDocument/rename`)
* Kotlin code formatting (`textDocument/formatting` and `textDocument/rangeFormatting`)
    * Auto-applied on quickfixes, configurable via LSP protocol, IntelliJ implementation
* Navigation to libraries/JDK sources (`textDocument/definition`)
* Documentation on hover (`textDocument/hover`)
* Signature help (`textDocument/signatureHelp`)
* Faster highlighting on large files (`textDocument/semanticTokens/range`)

#### ✨ UX improvements
* Native support of external file system changes (i.e. `git pull`)
* Multiple caching layers with on-disk persistence are added
    * Should drastically reduce memory pressure on large projects
* Full-blown code completion from IntelliJ IDEA
* More fine-tuned inspections and diagnostics set enabled by default
* Proper termination sequence of LSP process when the corresponding extension is closed

#### Other
* 🐛 Fixed some bugs here and there, introduced new ones
* 🧩 VSC extension bundling
* 🪟 Wrestled with `\` on Windows on multiple occasions. All on-disk persistence is hopefully platform-independent for now 

### v0.252.17811
- :test_tube: **Kotlin for VS Code Extension**  
  Includes the Kotlin Language Server bundled for use with Visual Studio Code.  

   :x: Build is no longer available.

- :card_index_dividers: **Kotlin Language Server (Standalone ZIP)**  
  Standalone version of the Kotlin LSP for editors other than VS Code.  

   :x: Build is no longer available.

### v0.252.16998
- :test_tube: **Kotlin for VS Code Extension**  
  Includes the Kotlin Language Server bundled for use with Visual Studio Code.  

   :x: Build is no longer available.

- :card_index_dividers: **Kotlin Language Server (Standalone ZIP)**  
  Standalone version of the Kotlin LSP for editors other than VS Code.  

   :x: Build is no longer available.

### v0.252.16938
- :test_tube: **Kotlin for VS Code Extension**  
  Includes the Kotlin Language Server bundled for use with Visual Studio Code.  

   :x: Build is no longer available.

- :card_index_dividers: **Kotlin Language Server (Standalone ZIP)**  
  Standalone version of the Kotlin LSP for editors other than VS Code.  

   :x: Build is no longer available.

### v0.252.16738

- :test_tube: **Kotlin for VS Code Extension**  
  Includes the Kotlin Language Server bundled for use with Visual Studio Code.  

   :x: Build is no longer available.

- :card_index_dividers: **Kotlin Language Server (Standalone ZIP)**  
  Standalone version of the Kotlin LSP for editors other than VS Code.  

   :x: Build is no longer available.
- 
### v0.252.14887

- **Kotlin for VS Code Extension**  
  Includes the Kotlin Language Server bundled for use with Visual Studio Code.  

   :x: Build is no longer available.

-  **Kotlin Language Server (Standalone ZIP)**  
  Standalone version of the Kotlin LSP for editors other than VS Code.  

   :x: Build is no longer available.
