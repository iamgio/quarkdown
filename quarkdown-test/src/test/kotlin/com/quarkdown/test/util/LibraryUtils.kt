package com.quarkdown.test.util

import com.quarkdown.core.function.library.Library
import com.quarkdown.core.source.Source
import com.quarkdown.stdlib.external.QdLibraryExporter
import java.io.File

/**
 * Library utilities for testing.
 */
object LibraryUtils {
    /**
     * Exports libraries from .qd files.
     * @param names names of the libraries to export
     * @param directory directory containing the .qd files
     * @return exported libraries, loaded from [directory] and matching [names] with a .qd extension
     */
    fun export(
        names: Set<String>,
        directory: File,
    ): Set<Library> =
        names
            .map {
                QdLibraryExporter(
                    it,
                ) { File(directory, "$it.qd").let { file -> Source.File(file.absolutePath, file.readText()) } }.library
            }.toSet()
}
