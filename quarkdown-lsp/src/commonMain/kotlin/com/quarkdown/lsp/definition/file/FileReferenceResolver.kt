package com.quarkdown.lsp.definition.file

import com.quarkdown.core.context.Context
import com.quarkdown.core.context.packageResolver
import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.packages.PackageReferenceSyntax
import com.quarkdown.core.permissions.requireReadPermission
import com.quarkdown.lsp.model.DefinitionLocation

private val URI_SCHEME_PATTERN = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

/**
 * Resolves relative file paths and installed package references against a document's [Context],
 * respecting the context's read permissions and never triggering package installations.
 */
internal object FileReferenceResolver {
    /**
     * @param rawReference raw path or package reference as written in source code
     * @param context analysis context providing file system, package resolver, and read permissions
     * @param allowPackages whether `@scope/name:version` package references are accepted
     * @return a [DefinitionLocation] at the start of the resolved file, or `null` if unresolvable or unreadable
     */
    fun resolve(
        rawReference: String,
        context: Context,
        allowPackages: Boolean,
    ): DefinitionLocation? {
        val reference = rawReference.trim()
        if (reference.isEmpty()) return null

        if (allowPackages && PackageReferenceSyntax.isReference(reference)) {
            return resolvePackage(reference, context)
        }

        return resolveFile(reference, context)
    }

    private fun resolvePackage(
        reference: String,
        context: Context,
    ): DefinitionLocation? {
        val projectRoot = context.rootFileSystem?.workingDirectory ?: return null
        val entrypoint =
            runCatching { context.packageResolver.locate(reference, projectRoot)?.entrypoint }
                .getOrNull()
                ?: return null
        return toFileLocationIfReadable(entrypoint, context)
    }

    private fun resolveFile(
        reference: String,
        context: Context,
    ): DefinitionLocation? {
        if (context.fileSystem.workingDirectory == null) return null
        if (URI_SCHEME_PATTERN.containsMatchIn(reference)) return null

        val path = reference.substringBefore('#').trim()
        if (path.isEmpty()) return null

        val entry = runCatching { context.fileSystem.resolve(path) }.getOrNull() ?: return null
        return toFileLocationIfReadable(entry, context)
    }

    private fun toFileLocationIfReadable(
        entry: FsEntry,
        context: Context,
    ): DefinitionLocation? {
        val canonical = runCatching { entry.canonical }.getOrNull() ?: return null
        if (!canonical.isFile) return null
        if (runCatching { context.requireReadPermission(canonical) }.isFailure) return null
        return DefinitionLocation.fileStart(canonical.fullPath)
    }
}
