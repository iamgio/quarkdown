@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineContent
import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.NestableNode
import com.quarkdown.core.ast.base.block.Table
import com.quarkdown.core.ast.dsl.buildInline
import com.quarkdown.core.context.Context
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.OrderedCollectionValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.util.node.toPlainText
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.AlphanumericComparator
import com.quarkdown.stdlib.internal.Ordering
import com.quarkdown.stdlib.internal.sortedBy
import com.quarkdown.stdlib.internal.test

/**
 * Finds a table nested in a given content.
 * The reason to go deeper instead of searching just in the first layer is because of function calls:
 * a function call node is a [NestableNode] which saves its output content into its children.
 * This allows to use table computation features not only on Markdown tables, but also on
 * function-generated tables, for example via [csv].
 * @param content the content to search for a table
 * @return the first table found
 * @throws IllegalArgumentException if no table is found
 */
private fun findTable(content: NestableNode): Table =
    when (val child = content.children.firstOrNull()) {
        is Table -> child
        is NestableNode -> findTable(child)
        else -> throw IllegalArgumentException("A table is not provided and cannot be found.")
    }

/**
 * Retrieves a specific column from a table.
 * @param table the table to extract the column from
 * @param columnIndex index of the column (starting from 1)
 * @return a triple containing the table, the column, and the cells of the column, in order, as strings
 * @throws IllegalArgumentException if the column index is out of bounds
 */
private fun getTableColumn(
    table: Table,
    columnIndex: Int,
): Triple<Table, Table.Column, List<String>> {
    // Index starts from 1.
    val normalizedColumnIndex = columnIndex - INDEX_STARTS_AT

    val column =
        table.columns.getOrNull(normalizedColumnIndex)
            ?: throw IllegalArgumentException("Column index must be between 1 and ${table.columns.size}.")

    val values = column.cells.map { it.text.toPlainText() }

    return Triple(table, column, values)
}

/**
 * Retrieves a specific column from a table nested in a given content.
 * @param content the content to search for a table
 * @param columnIndex index of the column (starting from 1)
 * @return a triple containing the table, the column, and the cells of the column, in order, as strings
 * @throws IllegalArgumentException if no table is found or if the column index is out of bounds
 */
private fun findTableColumn(
    content: NestableNode,
    columnIndex: Int,
) = getTableColumn(findTable(content), columnIndex)

/**
 * Edits a table by replacing its columns with the specified ones.
 * @param table the original table
 * @param columns the new columns to replace the original ones
 * @return a new table with the specified columns, and the same other properties as the original
 */
private fun editTable(
    table: Table,
    columns: List<Table.Column>,
) = Table(columns, table.caption)

/**
 * Reconstructs a table based on the specified row indexes.
 * @param table the original table
 * @param orderedRowIndexes the list of ordered row indexes
 * @return a new table with the same content as [table],
 * with the rows rearranged or filtered according to the new indexes
 */
private fun reconstructTable(
    table: Table,
    orderedRowIndexes: List<Int>,
): Table {
    val newColumns =
        table.columns.map {
            it.copy(cells = orderedRowIndexes.map(it.cells::get))
        }

    return editTable(table, newColumns)
}

/**
 * Sorts the rows of a table by the values of one of its columns. The header row stays at the top.
 *
 * Sequences of digits within values are compared numerically, so `$30` comes before `$120`,
 * unlike plain alphabetical sorting. Each sequence of digits is compared separately, not as part of a decimal number:
 * `$1.2` comes before `$1.10`, since `2` is lower than `10`.
 *
 * Example:
 * ```
 * .tablesort {2}
 *     | Name | Age | City |
 *     |------|-----|------|
 *     | John | 25  | NY   |
 *     | Lisa | 32  | LA   |
 *     | Mike | 19  | CHI  |
 * ```
 *
 * Result:
 * ```
 * | Name | Age | City |
 * |------|-----|------|
 * | Mike | 19  | CHI  |
 * | John | 25  | NY   |
 * | Lisa | 32  | LA   |
 * ```
 *
 * @param columnIndex position of the column to sort by, starting at 1
 * @param order whether to sort in ascending or descending order
 * @param content table to sort. It can also be a function call that produces a table, such as [csv]
 * @return the sorted table
 * @throws IllegalArgumentException if [content] contains no table, or [columnIndex] is out of bounds
 * @wiki table-manipulation
 */
@QFunction
@Name("tablesort")
fun tableSort(
    @Name("column") columnIndex: Int,
    order: Ordering = Ordering.ASCENDING,
    @Name("table") @Body content: MarkdownContent,
): NodeValue {
    val (table, _, values) = findTableColumn(content, columnIndex)

    // Obtain the indexes of the rows sorted by the reference column.
    val orderedRowIndexes: List<Int> =
        values
            .asSequence()
            .withIndex()
            .sortedBy(order, AlphanumericComparator) { item -> item.value }
            .map { it.index }
            .toList()

    return reconstructTable(table, orderedRowIndexes).wrappedAsValue()
}

/**
 * Keeps only the rows of a table whose value in a given column satisfies a condition.
 *
 * Example:
 * ```
 * .tablefilter {2} {x: .x::isgreater {20}}
 *     | Name | Age | City |
 *     |------|-----|------|
 *     | John | 25  | NY   |
 *     | Lisa | 32  | LA   |
 *     | Mike | 19  | CHI  |
 * ```
 *
 * Result:
 * ```
 * | Name | Age | City |
 * |------|-----|------|
 * | John | 25  | NY   |
 * | Lisa | 32  | LA   |
 * ```
 *
 * @param columnIndex position of the column to check, starting at 1
 * @param filter lambda that accepts the cell value of a row and returns whether to keep the row
 * @param content table to filter. It can also be a function call that produces a table, such as [csv]
 * @return the filtered table
 * @throws IllegalArgumentException if [content] contains no table, or [columnIndex] is out of bounds
 * @wiki table-manipulation
 */
@QFunction
@Name("tablefilter")
fun tableFilter(
    @Name("column") columnIndex: Int,
    filter: Lambda,
    @Name("table") @Body content: MarkdownContent,
): NodeValue {
    val (table, _, values) = findTableColumn(content, columnIndex)

    val filteredRowIndexes =
        values
            .withIndex()
            .filter { item -> filter.test(DynamicValue(item.value)) }
            .map { it.index }

    return reconstructTable(table, filteredRowIndexes).wrappedAsValue()
}

/**
 * Computes a value from the cells of a column, such as a total or an average,
 * and displays it in a new row at the bottom of the table.
 *
 * Example:
 * ```
 * .tablecompute {2} {x: .x::average::round}
 *     | Name | Age | City |
 *     |------|-----|------|
 *     | John | 25  | NY   |
 *     | Lisa | 32  | LA   |
 *     | Mike | 19  | CHI  |
 * ```
 *
 * Result:
 * ```
 * | Name | Age | City |
 * |------|-----|------|
 * | John | 25  | NY   |
 * | Lisa | 32  | LA   |
 * | Mike | 19  | CHI  |
 * |      | 25  |      |
 * ```
 *
 * @param columnIndex position of the column to compute on, starting at 1
 * @param compute lambda that accepts the collection of cell values of the column, from top to bottom,
 *                and returns the value to display
 * @param content table to compute on. It can also be a function call that produces a table, such as [csv]
 * @return the table with an additional row, which is empty except for the computed value
 * @throws IllegalArgumentException if [content] contains no table, or [columnIndex] is out of bounds
 * @wiki table-manipulation
 */
@QFunction
@Name("tablecompute")
fun tableCompute(
    @Name("column") columnIndex: Int,
    compute: Lambda,
    @Name("table") @Body content: MarkdownContent,
): NodeValue {
    val (table, column, values) = findTableColumn(content, columnIndex)

    // `compute` is called with the collection of cell values as an argument.
    val cellValuesCollection = OrderedCollectionValue(values.map(::DynamicValue))
    val computedCell = compute.invokeDynamic(cellValuesCollection).unwrappedValue

    // Append the computed cell to the column, and empty cells to the others.
    val newColumns =
        table.columns.map {
            val resultCell =
                Table.Cell(
                    buildInline { if (it === column) text(computedCell.toString()) },
                )
            it.copy(cells = it.cells + resultCell)
        }

    return editTable(table, newColumns).wrappedAsValue()
}

/**
 * Retrieves the cell values of a table column, excluding the header, as a collection.
 *
 * Example:
 * ```
 * .tablecolumn {2}
 *     | Name | Age | City |
 *     |------|-----|------|
 *     | John | 25  | NY   |
 *     | Lisa | 32  | LA   |
 *     | Mike | 19  | CHI  |
 * ```
 *
 * Result:
 * ```
 * - 25
 * - 32
 * - 19
 * ```
 *
 * @param columnIndex position of the column, starting at 1
 * @param content table to extract the column from. It can also be a function call that produces a table, such as [csv]
 * @return the cell values, from top to bottom, as plain text
 * @throws IllegalArgumentException if [content] contains no table, or [columnIndex] is out of bounds
 * @wiki table-manipulation
 */
@QFunction
@Name("tablecolumn")
fun tableColumn(
    @Name("column") columnIndex: Int,
    @Name("of") @Body content: MarkdownContent,
): IterableValue<OutputValue<*>> {
    val (_, _, values) = findTableColumn(content, columnIndex)
    return OrderedCollectionValue(values.map(::DynamicValue))
}

/**
 * Retrieves the cell values of all columns of a table, excluding the header, as a collection of columns.
 *
 * Example:
 * ```
 * .tablecolumns
 *     | Name | Age | City |
 *     |------|-----|------|
 *     | John | 25  | NY   |
 *     | Lisa | 32  | LA   |
 *     | Mike | 19  | CHI  |
 * ```
 *
 * Result:
 * ```
 * - - John
 *   - Lisa
 *   - Mike
 *
 * - - 25
 *   - 32
 *   - 19
 *
 * - - NY
 *   - LA
 *   - CHI
 * ```
 *
 * @param content table to extract the columns from. It can also be a function call that produces a table, such as [csv]
 * @return a collection of columns, from left to right, each being a collection of its cell values as plain text
 * @throws IllegalArgumentException if [content] contains no table
 * @wiki table-manipulation
 */
@QFunction
@Name("tablecolumns")
fun tableColumns(
    @Name("of") @Body content: MarkdownContent,
): IterableValue<IterableValue<out OutputValue<*>>> {
    val table = findTable(content)
    return List(table.columns.size) { index ->
        val (_, _, values) = getTableColumn(table, index + INDEX_STARTS_AT)
        values.map(::DynamicValue).wrappedAsValue()
    }.wrappedAsValue()
}

/**
 * Adapts a row value to an iterable of cell values.
 *
 * Iterable rows are kept as-is, while any other value is converted via [ValueFactory.iterable].
 * A row written as a nested Markdown list, such as `- - A` followed by an indented `- B`, is
 * converted to a single-element collection which wraps the actual cells, hence that extra
 * level is unwrapped.
 *
 * @param row the row value to adapt
 * @param context the current context, used for the conversion
 * @return the row as an iterable of cell values
 * @throws IllegalArgumentException if the row's value is null
 */
private fun toRowIterable(
    row: OutputValue<*>,
    context: Context,
): IterableValue<out OutputValue<*>> {
    if (row is IterableValue<*>) return row

    val converted =
        ValueFactory.iterable(
            requireNotNull(row.unwrappedValue) { "A row value cannot be null." },
            context,
        )

    val single = converted.unwrappedValue.toList().singleOrNull()
    return if (single is IterableValue<*>) single else converted
}

/**
 * Builds a table from a list of rows, each being a list of cell values.
 *
 * Example:
 * ```
 * .var {headers}
 *    - Name
 *    - Age
 *    - City
 *
 * .tablebyrows {.headers}
 *   - - John
 *     - 25
 *     - NY
 *   - - Lisa
 *     - 32
 *     - LA
 *   - - Mike
 *     - 19
 *     - CHI
 * ```
 *
 * Result:
 * ```
 * | Name | Age | City |
 * |------|-----|------|
 * | John | 25  | NY   |
 * | Lisa | 32  | LA   |
 * | Mike | 19  | CHI  |
 * ```
 *
 * @param headers header of each column, from left to right. If unset, the header row is empty
 * @param rows list of rows, each being a list of cell values, which can contain Markdown formatting.
 *             Rows can also be generated, for instance via [repeat], or stored in variables.
 *             Rows can have different lengths: missing cells are left empty
 * @return the table
 * @wiki table-generation
 */
@QFunction
@Name("tablebyrows")
fun generateTableByRows(
    @Injected context: Context,
    headers: List<OutputValue<*>> = emptyList(),
    rows: List<OutputValue<*>>,
): NodeValue {
    if (rows.isEmpty()) return Table(emptyList()).wrappedAsValue()

    val iterableRows = rows.map { toRowIterable(it, context) }

    fun valueToInlineContent(value: OutputValue<*>?): InlineContent =
        value
            ?.unwrappedValue
            ?.let { ValueFactory.inlineMarkdown(it, context).unwrappedValue.children }
            ?: emptyList()

    val columnCount = iterableRows.maxOf { it.unwrappedValue.toList().size }
    val columns =
        List(columnCount) {
            val header = headers.getOrNull(it)
            Table.MutableColumn(
                alignment = Table.Alignment.NONE,
                header = Table.Cell(valueToInlineContent(header)),
                cells = mutableListOf(),
            )
        }

    for (row in iterableRows) {
        repeat(columnCount) { i ->
            val row = row.unwrappedValue.toList().getOrNull(i)
            columns[i].cells += Table.Cell(valueToInlineContent(row))
        }
    }

    return Table(columns.map { it.toColumn() })
        .wrappedAsValue()
}
