// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features

import com.intellij.ide.plugins.PluginMainDescriptor
import com.intellij.lang.Language
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.LanguageId
import com.jetbrains.ls.api.features.commands.LSCommandDescriptor
import com.jetbrains.ls.api.features.commands.LSCommandDescriptorProvider
import com.jetbrains.ls.api.features.configuration.LSUniqueConfigurationEntry
import com.jetbrains.ls.api.features.dap.DapPluginsProvider
import com.jetbrains.ls.api.features.language.LSConfigurationPiece
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.language.matches
import com.jetbrains.lsp.protocol.TextDocumentIdentifier
import com.jetbrains.lsp.protocol.URI
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

data class TextDocumentIdentifierWithLanguageId(val document: TextDocumentIdentifier, val languageId: LanguageId?)

/**
 * All features, plugins and languages of a running server, joined from the [LSConfigurationPiece]s of its extensions.
 *
 * A request handler asks it for the providers of a document with [entriesFor]. The constructor throws when two commands have one name,
 * two languages have one LSP name, or two [LSUniqueConfigurationEntry]s have one id.
 *
 * @property plugins The plugins of an analysis context. They include [intellijPlugins].
 * @property dapPlugins The plugins that only a debug world adds, see [DapPluginsProvider].
 * @property intellijPlugins The installed plugins that no extension claims. The server adds them to each analysis context.
 */
class LSConfiguration(
    val entries: List<LSConfigurationEntry>,
    val plugins: List<PluginMainDescriptor>,
    val dapPlugins: List<PluginMainDescriptor>,
    val languages: List<LSLanguage>,
    val intellijPlugins: List<PluginMainDescriptor> = emptyList(),
) : AbstractCoroutineContextElement(Key) {
    val allCommandDescriptors: List<LSCommandDescriptor> = entries<LSCommandDescriptorProvider>().flatMap { it.commandDescriptors }

    init {
        allCommandDescriptors.requireNoDuplicatesBy { it.name }
        languages.requireNoDuplicatesBy { it.lspName }
        entries.filterIsInstance<LSUniqueConfigurationEntry>().requireNoDuplicatesBy { it.uniqueId }
    }

    private val descriptorByNames: Map<String, LSCommandDescriptor> = allCommandDescriptors.associateBy { it.name }


    @PublishedApi
    internal val entriesByLanguage: Map<LSLanguage, List<LSLanguageSpecificConfigurationEntry>> =
        buildMap<LSLanguage, MutableList<LSLanguageSpecificConfigurationEntry>> {
            for (entry in this@LSConfiguration.entries) {
                if (entry !is LSLanguageSpecificConfigurationEntry) continue
                for (language in entry.supportedLanguages) {
                    val entriesForLanguage = getOrPut(language) { mutableListOf() }
                    entriesForLanguage += entry
                }
            }
        }

    fun commandDescriptorByCommandName(commandName: String): LSCommandDescriptor? {
        return descriptorByNames[commandName]
    }

    /** Returns the entries of the type [E], for all languages. */
    inline fun <reified E : LSConfigurationEntry> entries(): List<E> {
        return entries.filterIsInstance<E>()
    }

    /** Returns the entries of the type [E] for the language of [document], or an empty list for an unknown language. */
    inline fun <reified E : LSLanguageSpecificConfigurationEntry> entriesFor(
        document: TextDocumentIdentifierWithLanguageId,
    ): List<E> {
        val language = languageFor(document) ?: return emptyList()
        return entriesFor(language)
    }

    context(server: LSServer)
    inline fun <reified E : LSLanguageSpecificConfigurationEntry> entriesFor(
        document: TextDocumentIdentifier,
    ): List<E> {
        return entriesFor(TextDocumentIdentifierWithLanguageId(document, server.documents.getLanguageId(document.uri.uri)))
    }

    inline fun <reified E : LSLanguageSpecificConfigurationEntry> entriesFor(
        uri: URI,
    ): List<E> {
        val language = languageFor(uri) ?: return emptyList()
        return entriesFor(language)
    }


    inline fun <reified E : LSLanguageSpecificConfigurationEntry> entriesFor(
        language: LSLanguage,
    ): List<E> {
        return entriesByLanguage[language]?.filterIsInstance<E>() ?: emptyList()
    }

    inline fun <reified E : LSUniqueConfigurationEntry> entryById(
        id: LSUniqueConfigurationEntry.UniqueId,
    ): E? {
        val entries = entries<E>()
        return entries.firstOrNull { it.uniqueId == id }
    }

    /** The language of [document]: by its URI first, then by the language id of the client. */
    fun languageFor(document: TextDocumentIdentifierWithLanguageId): LSLanguage? {
        return languageFor(document.document)
            ?: document.languageId?.let { id -> languages.firstOrNull { it.languageId == id } }
    }

    fun languageFor(document: TextDocumentIdentifier): LSLanguage? {
        return languages.firstOrNull { it.matches(document) }
    }

    fun languageFor(uri: URI): LSLanguage? {
        return languages.firstOrNull { it.matches(uri) }
    }

    /** The configured language of [language]: an exact match first, then the first one [language] is a dialect of. */
    fun languageFor(language: Language): LSLanguage? {
        return languages.firstOrNull { it.intellijLanguage == language }
            ?: languages.firstOrNull { language.isKindOf(it.intellijLanguage) }
    }

    companion object Key : CoroutineContext.Key<LSConfiguration>
}

fun LSConfiguration(
    configurations: List<LSConfigurationPiece>,
    intellijPlugins: List<PluginMainDescriptor> = emptyList(),
): LSConfiguration {
    return LSConfiguration(
        entries = configurations.flatMap { it.entries },
        plugins = configurations.flatMap { it.plugins }.distinct(),
        dapPlugins = configurations.asSequence().flatMap { it.entries }
            .filterIsInstance<DapPluginsProvider>().flatMap { it.plugins }
            .toList(),
        languages = configurations.flatMap { it.languages },
        intellijPlugins = intellijPlugins,
    )
}

private fun <E, D> Collection<E>.requireNoDuplicatesBy(keySelector: (E) -> D) {
    val duplicates = groupBy(keySelector).filterValues { it.size > 1 }
    require(duplicates.isEmpty()) {
        "Duplicates found: ${duplicates.keys.joinToString(separator = "\n") { "$it is provided by more than one entry: ${duplicates[it]}" }}"
    }
}
