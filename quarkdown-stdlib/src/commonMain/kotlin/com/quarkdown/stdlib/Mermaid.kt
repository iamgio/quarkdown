@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineContent
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.quarkdown.block.Figure
import com.quarkdown.core.ast.quarkdown.block.MermaidDiagram
import com.quarkdown.core.ast.quarkdown.block.SubdocumentGraph
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.data.EvaluableString
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.util.indent
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.asDouble

private fun mermaidFigure(
    caption: InlineContent?,
    referenceId: String? = null,
    code: String,
) = Figure<MermaidDiagram>(
    MermaidDiagram(code),
    caption = caption,
    referenceId = referenceId,
).wrappedAsValue()

/**
 * Displays a diagram, such as a flowchart or a sequence diagram, written in [Mermaid](https://mermaid.js.org) syntax.
 *
 * If either [caption] or [referenceId] is set, the diagram is numbered as a figure.
 *
 * ```
 * .mermaid
 *     graph TD
 *         A --> B
 *         B --> C
 * ```
 *
 * Content can also be loaded from a file via [read]:
 *
 * ```
 * .mermaid
 *     .read {path/to/diagram.mmd}
 * ```
 *
 * @param caption caption of the diagram
 * @param referenceId ID to cross-reference the diagram via [reference]
 * @param code Mermaid code of the diagram. Function calls within it are evaluated
 * @return the diagram
 */
@QFunction
fun mermaid(
    @LikelyNamed caption: InlineMarkdownContent? = null,
    @Name("ref") referenceId: String? = null,
    @Body code: EvaluableString,
) = mermaidFigure(
    caption = caption?.children,
    referenceId = referenceId,
    code = code.content,
)

/**
 * A chart line is a list of its points.
 */
private typealias ChartLine = List<Double>

/**
 * Extracts the lines from the given values.
 * If a value in [values] is a collection of points, then it's a line.
 * Any other value is considered a standalone point, and an additional line is created for them.
 * @param values the values to extract lines from
 * @return a list of chart lines
 */
private fun extractLines(values: Iterable<OutputValue<*>>): List<ChartLine> {
    val (lines, points) = values.partition { it is IterableValue<*> }
    val lineOfPoints: ChartLine = points.map { it.asDouble() }
    return lines
        .asSequence()
        .map { it as IterableValue<*> }
        .filterNot { it.unwrappedValue.none() }
        .map { it.unwrappedValue.map { point -> point.asDouble() } }
        .toMutableList()
        .apply {
            if (lineOfPoints.isNotEmpty()) add(lineOfPoints)
        }
}

/**
 * Appends the axis definition to the given [StringBuilder].
 * @param name name of the axis: "x" or "y"
 * @param label optional label of the axis
 * @param range optional range of the axis
 * @param tags optional categorical tags of the axis
 * @param min minimum value of the plotted points along the axis
 * @param max maximum value of the plotted points along the axis
 */
private fun StringBuilder.axis(
    name: String,
    label: String?,
    range: Range?,
    tags: Iterable<Value<*>>?,
    min: Double,
    max: Double,
) {
    if (label == null && range == null && tags == null) return

    require(!(range != null && tags != null)) { "An XY chart axis cannot feature both numeric range and categorical tags." }

    append("\n")
    append(name).append("-axis")
    label?.let {
        append(" \"")
        append(it)
        append("\"")
    }
    range?.let {
        append(" ")
        append(it.start ?: min)
        append(" --> ")
        append(it.end ?: max)
    }
    tags?.let {
        append(" ")
        append(it.map { tag -> tag.unwrappedValue })
    }
}

/**
 * Displays a line or bar chart from a list of values, which are plotted on the Y axis.
 * By default, the X axis is the position of each value, starting at 1.
 * If [xAxisRange] is set, the values are instead spread evenly from the start to the end of the range.
 *
 * The following example plots 4 points at (1, 5), (2, 2), (3, 4), (4, 10), connected by a line:
 *
 * ```
 * .xychart
 *   - 5
 *   - 2
 *   - 4
 *   - 10
 * ```
 *
 * Multiple lines can be plotted by supplying a list of lists of points. Each list will be plotted as a separate line:
 *
 * ```
 * .xychart
 *   - - 5
 *     - 8
 *     - 3
 *   - - 3
 *     - 5
 *     - 10
 *   - - 8
 *     - 3
 *     - 5
 * ```
 *
 * Values can also be generated, for instance via [forEach] or [repeat]:
 *
 * ```
 * .xychart
 *     .repeat {100}
 *         n:
 *         .n::pow {2}::divide {100}
 * ```
 *
 * @param showLines whether to connect the values with lines
 * @param showBars whether to draw a bar for each value. Can be combined with [showLines]
 * @param xAxisLabel label of the X axis
 * @param xAxisRange range of the X axis, such as `0..10`. An open start is 0, and an open end is the number of values of the longest line.
 *                   Incompatible with [xAxisTags]
 * @param xAxisTags Markdown list of labels for the X axis, one per value, such as month names. Incompatible with [xAxisRange]
 * @param yAxisLabel label of the Y axis
 * @param yAxisRange range of the Y axis, such as `0..100`. An open end, such as `0..`, fits the plotted values
 * @param caption caption of the chart. If set, the chart is numbered as a figure
 * @param referenceId ID to cross-reference the chart via [reference]
 * @param values values to plot, as a Markdown list of numbers, plotted as a single line,
 *               or a list of lists of numbers, each plotted as a separate line
 * @return the chart
 * @throws IllegalArgumentException if both [xAxisRange] and [xAxisTags] are set
 * @wiki xy-chart
 */
@QFunction
@Name("xychart")
fun xyChart(
    @Name("lines") showLines: Boolean = true,
    @Name("bars") showBars: Boolean = false,
    @Name("x") xAxisLabel: String? = null,
    @Name("xrange") xAxisRange: Range? = null,
    @Name("xtags") xAxisTags: Iterable<Value<*>>? = null,
    @Name("y") yAxisLabel: String? = null,
    @Name("yrange") yAxisRange: Range? = null,
    @LikelyNamed caption: InlineMarkdownContent? = null,
    @Name("ref") referenceId: String? = null,
    @Body values: Iterable<OutputValue<*>>,
): NodeValue {
    val lines: List<ChartLine> = extractLines(values)
    val (minY, maxY) = lines.flatten().let { (it.minOrNull() ?: 0.0) to (it.maxOrNull() ?: 1.0) }
    val (minX, maxX) = 0.0 to (lines.maxByOrNull { it.size }?.size?.toDouble() ?: 1.0)

    val content =
        buildString {
            axis("x", xAxisLabel, xAxisRange, xAxisTags, minX, maxX)
            axis("y", yAxisLabel, yAxisRange, null, minY, maxY)

            lines.forEach { points ->
                if (showBars) {
                    append("\n")
                    append("bar ")
                    append(points)
                }
                if (showLines) {
                    append("\n")
                    append("line ")
                    append(points)
                }
            }
        }

    val code = "xychart-beta\n" + content.indent("\t")
    return mermaidFigure(caption = caption?.children, referenceId = referenceId, code = code)
}

/**
 * Displays a diagram of the document's subdocuments, with arrows showing which ones link to which.
 *
 * Subdocuments are separate files linked from the main document or from other subdocuments,
 * each compiled to its own page. See [subdocument].
 *
 * @return the diagram
 * @wiki subdocuments
 */
@QFunction
@Name("subdocumentgraph")
fun subdocumentGraph() = SubdocumentGraph().wrappedAsValue()
