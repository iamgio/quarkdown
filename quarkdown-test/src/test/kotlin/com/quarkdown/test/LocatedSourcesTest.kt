package com.quarkdown.test

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.source.Source
import com.quarkdown.core.util.node.flattenedChildren
import com.quarkdown.test.util.DATA_FOLDER
import com.quarkdown.test.util.execute
import java.io.File
import kotlin.test.Test
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests for the sources a compilation locates nodes in, such as those a host builds analyses over after compiling.
 */
class LocatedSourcesTest {
    @Test
    fun `the entry, an included file that only declares functions and a subdocument are located sources`() {
        val trees = mutableListOf<Pair<Context, AstRoot>>()
        execute(
            ".include {analysis/functions-only.qd}\n\n.twice {a}\n\n[Sub](analysis/sub.qd)\n",
            sourcePath = File(DATA_FOLDER, "main.qd").absolutePath,
            afterTreeRewriteHook = { trees += this to it },
        ) {}

        val (entryContext, _) = trees.single { (context, _) -> context.subdocument == Subdocument.Root }
        val locations = entryContext.attributes.sourceLocations
        val files = locations.sources().filterIsInstance<Source.File>()

        assertTrue(files.any { it.path.endsWith("main.qd") })

        val functionsOnly = files.single { it.path.endsWith("functions-only.qd") }
        assertTrue(locations.locatedIn(functionsOnly).any { (node, _) -> (node as? FunctionCallNode)?.name == "function" })

        val subdocument = files.single { it.path.endsWith("sub.qd") }
        val (subContext, subTree) = trees.single { (context, _) -> context.subdocument != Subdocument.Root }
        val located = subTree.flattenedChildren().firstNotNullOf { subContext.locationOf(it) }
        assertSame(subdocument, located.source)
    }
}
