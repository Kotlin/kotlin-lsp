package com.jetbrains.ls.api.features.impl.kotlin.psi

import com.intellij.navigation.ChooseByNameContributor
import com.intellij.navigation.NavigationItem
import com.intellij.navigation.PsiElementNavigationItem
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.stubs.StubIndex
import com.intellij.psi.util.parentsOfType
import com.jetbrains.ls.api.core.features.LSWorkspaceSymbolCustomizer
import com.jetbrains.ls.api.core.features.normalizeJvmWorkspaceSymbolQuery
import com.jetbrains.ls.api.core.features.onlyTypeSymbolKinds
import com.jetbrains.ls.api.core.util.getWorkspaceSymbolLocation
import com.jetbrains.lsp.protocol.SymbolKind
import com.jetbrains.lsp.protocol.WorkspaceSymbol
import org.jetbrains.kotlin.idea.goto.KotlinGotoClassSymbolContributor
import org.jetbrains.kotlin.idea.goto.KotlinGotoFunctionSymbolContributor
import org.jetbrains.kotlin.idea.goto.KotlinGotoPropertySymbolContributor
import org.jetbrains.kotlin.idea.goto.KotlinGotoTypeAliasContributor
import org.jetbrains.kotlin.idea.stubindex.KotlinClassShortNameIndex
import org.jetbrains.kotlin.idea.stubindex.KotlinExactPackagesIndex
import org.jetbrains.kotlin.idea.stubindex.KotlinFileFacadeShortNameIndex
import org.jetbrains.kotlin.psi.KtNamedDeclaration

class LSKotlinWorkspaceSymbolCustomizer : LSWorkspaceSymbolCustomizer {
    override fun normalizeQuery(query: String): String = normalizeJvmWorkspaceSymbolQuery(query)

    override fun getContributors(): List<ChooseByNameContributor> = listOf(
        KotlinGotoClassSymbolContributor(),
        KotlinGotoTypeAliasContributor(),
        KotlinGotoFunctionSymbolContributor(),
        KotlinGotoPropertySymbolContributor(),
        LSKotlinPropertyAccessorContributor(),
    )

    // A type alias has the Class kind, see `getKind`.
    override fun getContributors(kinds: Set<SymbolKind>?): List<ChooseByNameContributor> =
        if (onlyTypeSymbolKinds(kinds)) listOf(KotlinGotoClassSymbolContributor(), KotlinGotoTypeAliasContributor()) else getContributors()

    /**
     * The names of these contributors are the keys of the short name indexes.
     * [LSKotlinPropertyAccessorContributor] is not one of them, see [namesOfShortName].
     */
    override fun namesAreShortNames(contributor: ChooseByNameContributor): Boolean =
        contributor is KotlinGotoClassSymbolContributor ||
        contributor is KotlinGotoTypeAliasContributor ||
        contributor is KotlinGotoFunctionSymbolContributor ||
        contributor is KotlinGotoPropertySymbolContributor

    /** [LSKotlinPropertyAccessorContributor] has items for an accessor name only, and it reads them without its other names. */
    override fun namesOfShortName(contributor: ChooseByNameContributor, shortName: String, project: Project): Collection<String>? =
        if (contributor is LSKotlinPropertyAccessorContributor) listOfNotNull(shortName.takeIf(contributor::isAccessorName))
        else super.namesOfShortName(contributor, shortName, project)

    /**
     * The files of a function or a property whose qualified name has [owner] before the name. The last part of [owner] is
     * the short name of a class or of a file facade, or [owner] is the full name of the package of a top-level declaration.
     * The end of a package name is no owner.
     */
    override fun filesOfOwner(contributor: ChooseByNameContributor, owner: String, scope: GlobalSearchScope): Collection<VirtualFile>? {
        if (contributor !is KotlinGotoFunctionSymbolContributor &&
            contributor !is KotlinGotoPropertySymbolContributor &&
            contributor !is LSKotlinPropertyAccessorContributor
        ) {
            return null
        }
        val project = scope.project ?: return null
        val ownerName = owner.substringAfterLast('.')
        val stubIndex = StubIndex.getInstance()
        val files = LinkedHashSet<VirtualFile>()
        stubIndex.getContainingFilesIterator(KotlinClassShortNameIndex.indexKey, ownerName, project, scope).forEach(files::add)
        stubIndex.getContainingFilesIterator(KotlinFileFacadeShortNameIndex.indexKey, ownerName, project, scope).forEach(files::add)
        stubIndex.getContainingFilesIterator(KotlinExactPackagesIndex.NAME, owner, project, scope).forEach(files::add)
        return files
    }

    override fun createWorkspaceSymbol(
        item: NavigationItem,
        contributor: ChooseByNameContributor,
        qualifiedQuery: Boolean,
        lazyLocation: Boolean,
    ): WorkspaceSymbol? {
        val ktNamedDeclaration = when (item) {
            is PsiElementNavigationItem -> item.targetElement as? KtNamedDeclaration
            is KtNamedDeclaration -> item
            else -> null
        } ?: return null
        // A property found by its accessor is named by the accessor, e.g. `pkg.Cls.getUseSplash`.
        val qualifiedName = if (qualifiedQuery) (item as? LSKotlinPropertyAccessorContributor.Accessor)?.qualifiedName ?: ktNamedDeclaration.fqName?.asString() else null
        return WorkspaceSymbol(
            qualifiedName ?: item.name ?: return null,
            kind = ktNamedDeclaration.getKind() ?: return null,
            tags = null, // TODO: Handle deprecated declarations.
            containerName = ktNamedDeclaration.getClosestContainerQualifiedName(),
            location = ktNamedDeclaration.getWorkspaceSymbolLocation(lazyLocation) ?: return null,
            data = null,
        )
    }

    private fun KtNamedDeclaration.getClosestContainerQualifiedName(): String {
        return parentsOfType<KtNamedDeclaration>(withSelf = false)
            .firstNotNullOfOrNull { it.fqName?.asString() }
            ?: containingKtFile.packageFqName.asString()
    }
}
