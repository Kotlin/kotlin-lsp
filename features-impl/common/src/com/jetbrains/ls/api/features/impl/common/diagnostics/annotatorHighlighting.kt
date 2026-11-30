// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.codeInsight.daemon.RainbowVisitor
import com.intellij.codeInsight.daemon.impl.AnnotationHolderImpl
import com.intellij.codeInsight.daemon.impl.AnnotationSessionImpl
import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInsight.daemon.impl.HighlightInfoFilter
import com.intellij.codeInsight.daemon.impl.HighlightVisitor
import com.intellij.codeInsight.daemon.impl.analysis.HighlightInfoHolder
import com.intellij.diagnostic.PluginException
import com.intellij.lang.Language
import com.intellij.lang.LanguageAnnotators
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.diagnostic.rethrowControlFlowException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.descendants
import com.intellij.util.ReflectionUtil
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive

private val LOG = logger<LSCommonAnnotatorDiagnosticProvider>()

/** A highlighting info of an annotator or a highlight visitor, and the class of the tool that made it. */
internal class LSAnnotatorInfo(val info: HighlightInfo, val toolClass: Class<*>)

/**
 * Whether the diagnostics show [this] info. An info below [HighlightSeverity.WEAK_WARNING] is highlighting, as the
 * semantic highlighting of an annotator, or a silent problem that only gives fixes at the caret.
 */
internal val HighlightInfo.isReportedProblem: Boolean
    get() = severity >= HighlightSeverity.WEAK_WARNING && !description.isNullOrBlank()

/**
 * The infos of the annotators and the highlight visitors of [psiFile], as the general highlighting pass of the IDE
 * makes them, without an editor and without a daemon.
 *
 * The annotators of the language of each element and of its dialects run on each element. The highlight visitors
 * ([HighlightVisitor.EP_HIGHLIGHT_VISITOR]) run on all elements, children first, with the skip-parents rule of the IDE
 * runner. The registered [HighlightInfoFilter]s drop infos. The rainbow visitors do not run, because they give only
 * highlighting. The default highlight visitor does not run, because the syntax error providers report the error elements.
 *
 * Must run in a read action. [job] is checked per element.
 */
internal fun collectAnnotatorInfos(psiFile: PsiFile, job: Job): List<LSAnnotatorInfo> {
    val document = PsiDocumentManager.getInstance(psiFile.project).getDocument(psiFile) ?: return emptyList()
    val elements = psiFile.descendants(childrenFirst = true).toList()
    val filters = HighlightInfoFilter.EXTENSION_POINT_NAME.extensionList
    return runAnnotators(psiFile, document, elements, filters, job) + runHighlightVisitors(psiFile, elements, filters, job)
}

/**
 * The infos of the annotators of [psiFile] on the element at [offset] and on its parents. Must run in a read action.
 * The highlight visitors do not run: they need the whole file.
 */
internal fun collectAnnotatorInfosAt(psiFile: PsiFile, offset: Int, job: Job): List<LSAnnotatorInfo> {
    val document = PsiDocumentManager.getInstance(psiFile.project).getDocument(psiFile) ?: return emptyList()
    val leaf = psiFile.findElementAt(offset) ?: return emptyList()
    val elements = generateSequence(leaf) { element -> if (element is PsiFile) null else element.parent }.toList()
    return runAnnotators(psiFile, document, elements, HighlightInfoFilter.EXTENSION_POINT_NAME.extensionList, job)
}

private fun runAnnotators(
    psiFile: PsiFile,
    document: Document,
    elements: List<PsiElement>,
    filters: List<HighlightInfoFilter>,
    job: Job,
): List<LSAnnotatorInfo> {
    return annotatorsByLanguages(psiFile, elements).flatMap { (annotator, languages) ->
        job.ensureActive()
        guarded(annotator.javaClass) {
            AnnotationSessionImpl.computeWithSession(psiFile, false, annotator) { holder ->
                val annotationHolder = holder as AnnotationHolderImpl
                for (element in elements) {
                    job.ensureActive()
                    if (element.language in languages) annotationHolder.runAnnotatorWithContext(element)
                }
                try {
                    annotationHolder.assertAllAnnotationsCreated()
                }
                catch (e: PluginException) {
                    LOG.error("The annotator ${annotator.javaClass.name} made an annotation builder without create()", e)
                }
                annotationHolder.toList()
            }
        }.orEmpty().mapNotNull { annotation ->
            @Suppress("DEPRECATION")
            val info = HighlightInfo.fromAnnotation(annotation, document)
            if (filters.all { filter -> filter.accept(info, psiFile) }) LSAnnotatorInfo(info, annotator.javaClass) else null
        }
    }
}

/**
 * A fresh instance of each annotator of the languages of [elements] and of their dialects, with the languages it serves.
 * An annotator may keep its holder in a field, so each request gets its own instance, as the IDE runner does.
 */
private fun annotatorsByLanguages(psiFile: PsiFile, elements: List<PsiElement>): List<Pair<Annotator, Set<Language>>> {
    val languages = LinkedHashSet<Language>()
    for (element in elements) {
        val language = element.language
        if (languages.add(language)) languages.addAll(language.transitiveDialects)
    }
    val dumbService = DumbService.getInstance(psiFile.project)
    val languagesByClass = LinkedHashMap<Class<out Annotator>, MutableSet<Language>>()
    val templates = LinkedHashMap<Class<out Annotator>, Annotator>()
    for (language in languages) {
        for (template in dumbService.filterByDumbAwareness(LanguageAnnotators.INSTANCE.allForLanguageOrAny(language))) {
            templates.putIfAbsent(template.javaClass, template)
            languagesByClass.getOrPut(template.javaClass) { HashSet() }.add(language)
        }
    }
    return templates.mapNotNull { (annotatorClass, _) ->
        val annotator = guarded(annotatorClass) { ReflectionUtil.newInstance(annotatorClass) } ?: return@mapNotNull null
        annotator to languagesByClass.getValue(annotatorClass)
    }
}

private fun runHighlightVisitors(
    psiFile: PsiFile,
    elements: List<PsiElement>,
    filters: List<HighlightInfoFilter>,
    job: Job,
): List<LSAnnotatorInfo> {
    val project = psiFile.project
    val dumbService = DumbService.getInstance(project)
    val visitors = HighlightVisitor.EP_HIGHLIGHT_VISITOR.getExtensionList(project)
        .filter { visitor -> visitor !is RainbowVisitor && dumbService.isUsableInCurrentContext(visitor) && visitor.suitableForFile(psiFile) }
        // A visitor keeps its state in fields between analyze() and visit(), so each request gets its own instance.
        .map { visitor -> visitor.clone() }
    return visitors.flatMap { visitor ->
        job.ensureActive()
        val holder = HighlightInfoHolder(psiFile, *filters.toTypedArray())
        guarded(visitor.javaClass) {
            visitor.analyze(psiFile, true, holder) { visitElements(psiFile, elements, visitor, holder, job) }
        }
        (0 until holder.size()).map { index -> LSAnnotatorInfo(holder.get(index), visitor.javaClass) }
    }
}

/**
 * Visits [elements] (children first) with [visitor]. After an error on an element, the parents of the element are not
 * visited, as in the IDE runner (`HighlightVisitorRunner.runVisitor`).
 */
private fun visitElements(psiFile: PsiFile, elements: List<PsiElement>, visitor: HighlightVisitor, holder: HighlightInfoHolder, job: Job) {
    val skipParents = HashSet<PsiElement>()
    for (element in elements) {
        job.ensureActive()
        val parent = element.parent
        if (element !== psiFile && skipParents.isNotEmpty() && element.firstChild != null && element in skipParents && parent != null) {
            skipParents.add(parent)
            continue
        }
        val sizeBefore = holder.size()
        try {
            visitor.visit(element)
        }
        catch (_: IndexNotReadyException) {
            return
        }
        val hasError = (sizeBefore until holder.size()).any { index -> holder.get(index).severity == HighlightSeverity.ERROR }
        if (hasError && parent != null) skipParents.add(parent)
    }
}

/** Runs [action] of the tool [toolClass]. A failure of one tool is logged, and the other tools still run. */
private inline fun <T> guarded(toolClass: Class<*>, action: () -> T): T? {
    return try {
        action()
    }
    catch (e: Throwable) {
        rethrowControlFlowException(e)
        LOG.warn("The highlighting tool ${toolClass.name} failed", e)
        null
    }
}
