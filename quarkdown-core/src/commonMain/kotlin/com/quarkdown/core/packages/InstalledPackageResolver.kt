package com.quarkdown.core.packages

import com.quarkdown.core.filesystem.FsEntry

/**
 * Read-only [PackageResolver] decorator that resolves locally installed packages and refuses any installation.
 * Suitable for environments that must not access the network or modify disk state, such as editor analysis.
 *
 * @param delegate resolver queried for locally installed packages
 */
class InstalledPackageResolver(
    private val delegate: PackageResolver,
) : PackageResolver {
    override fun locate(
        reference: String,
        projectRoot: FsEntry,
    ): ResolvedPackage = delegate.locate(reference, projectRoot) ?: throw notInstalled(reference)

    override fun install(
        reference: String,
        projectRoot: FsEntry,
    ): ResolvedPackage = throw notInstalled(reference)

    private fun notInstalled(reference: String): PackageResolutionException =
        PackageResolutionException(reference, "it is not installed. Compile or preview the document to install it")
}
