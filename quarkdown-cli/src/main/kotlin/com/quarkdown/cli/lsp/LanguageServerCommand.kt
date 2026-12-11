package com.quarkdown.cli.lsp

import com.github.ajalt.clikt.core.CliktCommand
import com.quarkdown.core.filesystem.toFileOrNull
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.log.Log
import com.quarkdown.core.log.LogLevel
import com.quarkdown.installlayout.InstallLayout
import com.quarkdown.installlayout.getOrNull
import com.quarkdown.lsp.QuarkdownLanguageServerLauncher
import com.quarkdown.lsp.analysis.AnalysisConfig
import com.quarkdown.pm.resolve.LocalPackageResolver
import com.quarkdown.pm.resolve.disk
import com.quarkdown.stdlib.Stdlib

/**
 * Command to start the Quarkdown Language Server.
 */
class LanguageServerCommand : CliktCommand("language-server") {
    override fun run() {
        // Prevents stdout corruption.
        Log.level = LogLevel.NONE

        val quarkdownDirectory =
            InstallLayout.getOrNull
                ?.file
                ?.parent
                ?.toFileOrNull()

        QuarkdownLanguageServerLauncher(
            quarkdownDirectory,
            analysisConfig =
                AnalysisConfig(
                    libraries = { LibraryExporter.exportAll(Stdlib) },
                    packageResolver = LocalPackageResolver.disk(),
                ),
        ).startListening()
    }
}
