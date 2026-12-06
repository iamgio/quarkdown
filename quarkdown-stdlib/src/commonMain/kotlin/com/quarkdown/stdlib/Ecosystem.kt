@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.base.inline.Link
import com.quarkdown.core.ast.base.inline.SubdocumentLink
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.ScopeContext
import com.quarkdown.core.context.SharedContext
import com.quarkdown.core.context.SubdocumentContext
import com.quarkdown.core.context.packageResolver
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.GeneralCollectionValue
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.VoidValue
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.packages.PackageReferenceSyntax
import com.quarkdown.core.packages.PackageResolutionException
import com.quarkdown.core.packages.ResolvedPackage
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.permissions.requirePermission
import com.quarkdown.core.permissions.requireReadPermission
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.asString

/**
 * Includes the parsed content of the given raw Quarkdown [code] in the current document.
 * The context of the main file is shared, allowing for sharing of variables, functions and other declarations.
 * @param context main context to share
 * @param code Quarkdown source to include, read in place so that its nodes are located in it
 * @return the content of the file as a node
 */
internal fun includeResource(
    context: Context,
    code: SourceInput,
): NodeValue {
    // Evaluate the Quarkdown source.
    // This automatically converts the source into a value (e.g. a node, a string, a number, etc.)
    // and fills the current context with new declarations (e.g. variables, functions, link definitions, etc.)
    return ValueFactory.blockMarkdown(code, context).asNodeValue()
}

/**
 * What a file included via [include] can share back to the including file.
 */
enum class ContextSandbox {
    /** Everything is shared both ways, including new functions, variables, and metadata. */
    SHARE,

    /** Changes to existing variables and metadata are shared, but new functions and variables are not. */
    SCOPE,

    /** Nothing is shared back, including document metadata. */
    SUBDOCUMENT,
}

/**
 * Includes another Quarkdown file, a library, or a package in the current document,
 * as if its content were written in place of this function call.
 *
 * ```
 * .include {chapters/introduction.qd}
 * ```
 *
 * [path] can be:
 * - The path to a Quarkdown file.
 *   Paths inside the included file, such as images, are resolved from that file's own location.
 * - The name of a library located in the library folder, set via the `--libs` command-line option.
 * - A package reference in the `@scope/name:version` form, such as `@atoms/cowsay:1.0.0`.
 *   The package is downloaded the first time it is used.
 *   Paths inside the package are resolved from the package's root directory, rather than from the included file's location.
 *
 * The included file can access everything defined in the current file, such as variables and functions.
 * [sandbox] defines what the included file can share back, from the least to the most isolated:
 * - `share`: everything is shared both ways. Functions, variables, and metadata defined in the included file
 *   are available in the current file afterwards.
 * - `scope`: changes to existing variables and metadata are shared,
 *   but new functions and variables defined in the included file are not.
 * - `subdocument`: nothing is shared back, including document metadata such as the title.
 *
 * @param path path to the file to include, with extension, name of a library, or package reference.
 *             Relative paths are resolved from the current file's location
 * @param sandbox what the included file can share back to the current file. Has no effect on libraries
 * @return the content of the included file, or nothing if a library is loaded
 * @throws IllegalArgumentException if the file does not exist or the loaded Quarkdown source cannot be evaluated
 * @throws com.quarkdown.core.packages.PackageResolutionException if a package reference is malformed,
 *                                                                 or the package cannot be retrieved or installed
 * @throws com.quarkdown.core.packages.UnsupportedPackageResolutionException if a package reference is used
 *                                                                            in an environment without package support
 * @permission [Permission.ProjectRead] to include files located in the project directory, including installed packages
 * @permission [Permission.GlobalRead] to include files located outside the project directory
 * @permission [Permission.PackageInstall] to download a referenced package that is not installed yet
 * @wiki including-other-quarkdown-files
 */
@QFunction
fun include(
    @Injected context: MutableContext,
    path: String,
    @LikelyNamed sandbox: ContextSandbox = ContextSandbox.SHARE,
): OutputValue<*> {
    // Load library by name if it exists.
    context.loadLibrary(path)?.let { (_, value) -> return value ?: VoidValue }

    if (PackageReferenceSyntax.isReference(path)) {
        val resolved = resolvePackage(context, path)
        return includeFile(context, resolved.entrypoint, workingDirectory = resolved.root, sandbox)
    }

    val file = file(context, path)
    return includeFile(context, file, workingDirectory = file.parent, sandbox)
}

/**
 * Includes [file] after forking the context with the given [workingDirectory] and [sandbox].
 */
private fun includeFile(
    context: MutableContext,
    file: FsEntry,
    workingDirectory: FsEntry?,
    sandbox: ContextSandbox,
): OutputValue<*> {
    val newFileSystem: FileSystem = context.fileSystem.branch(workingDirectory)
    val newContext: Context =
        when (sandbox) {
            ContextSandbox.SHARE -> SharedContext(context, newFileSystem)
            ContextSandbox.SCOPE -> ScopeContext(context, newFileSystem)
            ContextSandbox.SUBDOCUMENT -> SubdocumentContext(context, context.subdocument, newFileSystem)
        }
    return includeResource(newContext, SourceInput.of(Source.File(file.fullPath, file.readText())))
}

/**
 * Resolves a package reference through the host's resolver: a local lookup first, then an installation
 * if the package is missing and the pipeline is allowed to install packages.
 * @param context context whose attached pipeline provides the resolver, the project root and the permissions
 * @param reference package reference as written in the document, such as `@atoms/cowsay:1.0.0`
 * @return the resolved package, whose entry point is readable
 * @throws PackageResolutionException if there is no project directory or the resolver fails
 * @throws com.quarkdown.core.permissions.MissingPermissionException if installation is needed but not permitted
 */
internal fun resolvePackage(
    context: Context,
    reference: String,
): ResolvedPackage {
    val projectRoot =
        context.rootFileSystem?.workingDirectory
            ?: throw PackageResolutionException(reference, "package references require a project directory")

    val resolver = context.packageResolver
    val resolved =
        resolver.locate(reference, projectRoot)
            ?: run {
                context.requirePermission(Permission.PackageInstall, "Cannot install package '$reference'")
                resolver.install(reference, projectRoot)
            }
    context.requireReadPermission(resolved.entrypoint)

    return resolved
}

/**
 * Includes multiple files, libraries, or packages at once, in order, via [include] with the `share` sandbox.
 *
 * ```
 * .includeall
 *     - chapters/introduction.qd
 *     - chapters/methods.qd
 *     - chapters/conclusion.qd
 * ```
 *
 * @param paths Markdown list of paths, library names, or package references, as accepted by [include]
 * @return the content of the included files, in order
 * @throws IllegalArgumentException if any of the loaded sources cannot be evaluated
 * @see include for information about file inclusion
 * @wiki including-other-quarkdown-files
 */
@QFunction
@Name("includeall")
fun includeAll(
    @Injected context: MutableContext,
    @LikelyBody paths: Iterable<Value<*>>,
): IterableValue<OutputValue<*>> =
    paths
        .map { include(context, it.asString()) }
        .let(::GeneralCollectionValue)

/**
 * Creates a link to a subdocument, which is compiled to a separate page of the output.
 *
 * ```
 * .subdocument {chapters/intro.qd} label:{Introduction}
 * ```
 *
 * This is an alternative to the link syntax, `[Introduction](chapters/intro.qd)`, which:
 * - accepts a path computed via function calls, while the link syntax only accepts a fixed path;
 * - treats any file as a subdocument, while the link syntax only recognizes `.qd` and `.md` files.
 *
 * @param path path to the subdocument, relative to the current file's location
 * @param label text of the link. If unset, no link is displayed,
 *              but the subdocument is still compiled and can be reached from other links
 * @param anchor ID of a section within the subdocument to link to, without the leading `#`
 * @return the link, or an invisible element if [label] is unset
 * @wiki subdocuments
 */
@QFunction
fun subdocument(
    path: String,
    label: InlineMarkdownContent? = null,
    anchor: String? = null,
): NodeValue =
    SubdocumentLink(
        Link(
            label = label?.children ?: emptyList(),
            url = path,
            title = null,
        ),
        anchor = anchor,
    ).wrappedAsValue()
