@file:QModule

package com.quarkdown.stdlib

import com.jsoizo.kotlincsv.csvReader
import com.jsoizo.kotlincsv.reader.read
import com.jsoizo.kotlincsv.reader.withHeader
import com.quarkdown.core.ast.InlineContent
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.base.block.Table
import com.quarkdown.core.ast.dsl.buildInline
import com.quarkdown.core.context.Context
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.filesystem.RootGranularity
import com.quarkdown.core.filesystem.getRootFileSystem
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.OrderedCollectionValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.UnorderedCollectionValue
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.data.subList
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.permissions.requireReadPermission
import com.quarkdown.core.util.normalizeLineSeparators
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.AlphanumericComparator
import com.quarkdown.stdlib.internal.JsonValueDeserializer
import com.quarkdown.stdlib.internal.Ordering
import com.quarkdown.stdlib.internal.Sorting
import com.quarkdown.stdlib.internal.sortedBy
import kotlinx.io.Buffer
import kotlinx.serialization.json.Json

/**
 * @param path path of the file, relative or absolute (with extension)
 * @param requireExistence whether the corresponding file must exist
 * @return an [FsEntry] of the file located in [path].
 *         If the path is relative, the location is determined by the working directory of the pipeline.
 * @throws IllegalArgumentException if the file does not exist and [requireExistence] is `true`
 */
internal fun file(
    context: Context,
    path: String,
    requireExistence: Boolean = true,
): FsEntry {
    val file = context.fileSystem.resolve(path)
    context.requireReadPermission(file)

    if (requireExistence && !file.exists) {
        throw IllegalArgumentException("File ${file.fullPath} does not exist.")
    }

    return file
}

/**
 * Reads the text content of a file.
 *
 * ```
 * .read {snippet.txt}
 *
 * .read {snippet.txt} lines:{3..8}
 * ```
 *
 * The result is plain text: to display it as code, pass it to [code],
 * and to evaluate it as Quarkdown, use [include] instead.
 *
 * @param path path of the file, with extension. Relative paths are resolved from the current file's location
 * @param lineRange lines to read, as a range of line numbers starting at 1, both included, such as `3..8`.
 *                  An open range, such as `3..`, reads until the end of the file. If unset, the whole file is read
 * @return the text content of the file
 * @permission [Permission.ProjectRead] to read files located in the project directory
 * @permission [Permission.GlobalRead] to read files located outside the project directory
 * @throws IllegalArgumentException if the file does not exist, or if [lineRange] exceeds the file's lines
 * @wiki file-text-content
 */
@QFunction
fun read(
    @Injected context: Context,
    path: String,
    @Name("lines") lineRange: Range = Range.INFINITE,
): StringValue {
    val file = file(context, path)

    // If the range is infinite on both ends, the whole file is read.
    if (lineRange.isInfinite) {
        return StringValue(file.readText().normalizeLineSeparators().toString())
    }

    // Lines from the file in the given range.
    val lines = file.readLines()

    // Check if the range is in bounds.
    val bounds = Range(1, lines.size)
    if (lineRange !in bounds) {
        throw IllegalArgumentException("Invalid range $lineRange in bounds $bounds")
    }

    return lines
        .subList(lineRange)
        .joinToString("\n")
        .wrappedAsValue()
}

/**
 * Retrieves the relative path from the current file to the root of the project.
 * This is useful in files loaded via [include] from other directories,
 * to reference resources regardless of where the including file is located.
 *
 * The root depends on [granularity]:
 * - `project`: the directory of the main file, the one passed to `quarkdown compile`.
 * - `subdocument`: the directory of the current subdocument.
 *
 * For example, consider the following file tree:
 * ```
 * My-Project/
 * ├─ main.qd
 * ├─ file.txt
 * ├─ subdocuments/
 *    ├─ subdocument.qd
 *    ├─ file.txt
 * ├─ utils/
 *    ├─ example.qd
 * ```
 *
 * If `main.qd` invokes `.pathtoroot`, the result is `.` regardless of the granularity, since the working directory is the root of the project.
 *
 * Consider the content of `example.qd`:
 * ```
 * .read {.pathtoroot/file.txt}
 *
 * .read {.pathtoroot granularity:{subdocument}/file.txt}
 * ```
 *
 * Now, assume `main.qd` invokes `.include {utils/example.qd}`.
 * Regardless of the granularity, the `.pathtoroot` calls in `example.qd` return `..`,
 * so that `My-Project/file.txt` is correctly accessed by `My-Project/utils/example.qd` through the relative path `../file.txt`.
 *
 * Assume now that `subdocument.qd` is a subdocument and invokes `.include {../utils/example.qd}`.
 * - With [RootGranularity.PROJECT], the `.pathtoroot` calls in `example.qd` return `..`,
 *   so that `My-Project/file.txt` is accessed by `My-Project/utils/example.qd` through the relative path `../file.txt`.
 * - With [RootGranularity.SUBDOCUMENT], the `.pathtoroot` calls in `example.qd` return `../subdocuments`,
 *   so that `My-Project/subdocuments/file.txt` is accessed by `My-Project/utils/example.qd` through the relative path `../subdocuments/file.txt`.
 *
 * @param granularity whether the root is the project's or the current subdocument's directory
 * @return the relative path to the root, without a trailing slash, or `.` if the current file is in the root
 * @throws IllegalStateException if the relative path cannot be determined
 */
@QFunction
@Name("pathtoroot")
fun pathToRoot(
    @Injected context: Context,
    @LikelyNamed granularity: RootGranularity = RootGranularity.PROJECT,
): StringValue {
    val root: FileSystem = context.getRootFileSystem(granularity) ?: return ".".wrappedAsValue()
    val path: String =
        context.fileSystem.relativePathTo(root)?.fullPath
            ?: throw IllegalStateException(
                """
                Unable to determine relative path to file system root.
                Root: ${root.workingDirectory}
                Current working directory: ${context.fileSystem.workingDirectory}
                """.trimIndent(),
            )

    if (path.isEmpty()) {
        return ".".wrappedAsValue()
    }
    return path.wrappedAsValue()
}

/**
 * Criterion to sort files by.
 * @param sort lambda that sorts a sequence of files
 * @see listFiles
 */
enum class FileSorting(
    override val sort: (Sequence<FsEntry>, Ordering) -> Sequence<FsEntry>,
) : Sorting<FsEntry> {
    /** No sorting is applied. */
    NONE({ files, _ -> files }),

    /** Files are sorted by name. */
    NAME({ files, ordering ->
        files.sortedBy(ordering, AlphanumericComparator) { it.name.lowercase() }
    }),

    /** Files are sorted by last modified date. */
    LAST_MODIFIED({ files, ordering ->
        files.sortedBy(ordering) { it.lastModifiedAtMillis ?: 0L }
    }),
}

/**
 * Lists the files located in a directory.
 *
 * ```
 * .foreach {.listfiles {chapters} pattern:{.*\.qd} sortby:{name}}
 *     .include {.1}
 * ```
 *
 * @param path path of the directory. Relative paths are resolved from the current file's location
 * @param listDirectories whether to include subdirectories in the result, in addition to files
 * @param recursive whether to also list the content of subdirectories, at any depth
 * @param pattern regular expression that file names must fully match to be listed, such as `.*\.png`.
 *                It is always matched against the file name only, even when [fullPath] is enabled
 * @param fullPath whether to return the absolute path of each file, rather than its name only
 * @param sortBy criterion to sort the files by. Names are sorted case-insensitively, with numbers in numeric order (`2` before `10`).
 *               If unset, the order is unspecified and may vary between systems
 * @param order whether to sort in ascending or descending order. Has no effect if [sortBy] is unset
 * @return a collection of file paths or names, depending on [fullPath]
 * @throws IllegalArgumentException if the directory does not exist, is not a directory,
 *                                  or if [pattern] is not a valid regular expression
 * @permission [Permission.ProjectRead] to list files located in the project directory
 * @permission [Permission.GlobalRead] to list files located outside the project directory
 * @see fileName to exclude the extension from file names
 * @wiki listing-files
 */
@QFunction
@Name("listfiles")
fun listFiles(
    @Injected context: Context,
    path: String,
    @Name("directories") listDirectories: Boolean = true,
    @LikelyNamed recursive: Boolean = false,
    @LikelyNamed pattern: String? = null,
    @Name("fullpath") fullPath: Boolean = true,
    @Name("sortby") sortBy: FileSorting = FileSorting.NONE,
    @LikelyNamed order: Ordering = Ordering.ASCENDING,
): IterableValue<StringValue> {
    val rootDirectory = file(context, path)

    if (!rootDirectory.exists) {
        throw IllegalArgumentException("Directory ${rootDirectory.fullPath} does not exist.")
    }
    if (!rootDirectory.isDirectory) {
        throw IllegalArgumentException("Path ${rootDirectory.fullPath} is not a directory.")
    }

    val nameRegex = pattern?.toRegex()

    val files =
        listFiles(rootDirectory, recursive)
            .filter { listDirectories || it.isFile }
            .filter { currentFile -> nameRegex == null || nameRegex.matches(currentFile.name) }
            .let { sortBy.sort(it, order) }
            .map { if (fullPath) it.fullPath else it.name }
            .map(::StringValue)

    return when {
        sortBy == FileSorting.NONE -> UnorderedCollectionValue(files.toSet())
        else -> OrderedCollectionValue(files.toList())
    }
}

private fun listFiles(
    directory: FsEntry,
    recursive: Boolean,
): Sequence<FsEntry> =
    if (recursive) {
        directory.descendants()
    } else {
        directory.children().asSequence()
    }

/**
 * Retrieves the name of a file, without its directory.
 *
 * ```
 * .filename {docs/report.pdf} extension:{no} <!-- report -->
 * ```
 *
 * @param path path of the file, with extension. Relative paths are resolved from the current file's location
 * @param includeExtension whether to keep the extension, such as `.pdf`, in the name
 * @return the name of the file
 * @throws IllegalArgumentException if the file does not exist
 * @permission [Permission.ProjectRead] to access files located in the project directory
 * @permission [Permission.GlobalRead] to access files located outside the project directory
 * @wiki file-name
 */
@QFunction
@Name("filename")
fun fileName(
    @Injected context: Context,
    path: String,
    @Name("extension") includeExtension: Boolean = true,
): StringValue {
    val file = file(context, path)
    val name = if (includeExtension) file.name else file.nameWithoutExtension
    return StringValue(name)
}

/**
 * Strategies to parse CSV cell content.
 * @param transform function that transforms the cell content string into parsed content
 */
enum class CsvParsingMode(
    val transform: (String, Context) -> InlineContent,
) {
    /** Cell content is treated as plain text. */
    PLAIN({ text, _ -> buildInline { text(text) } }),

    /** Cell content is treated as inline Quarkdown. */
    MARKDOWN({ text, context -> ValueFactory.inlineMarkdown(text, context).unwrappedValue.children }),
}

/**
 * Loads data from a JSON file.
 * A JSON object becomes a [dictionary], and a JSON array becomes a collection, which can be nested.
 *
 * From a JSON array:
 *
 * ```
 * .json {people.json}::foreach
 *     .1::get {name} is from .1::get {address}::get {country}
 * ```
 *
 * From a JSON object:
 *
 * ```
 * .json {config.json}::get {database}::get {host}
 * ```
 *
 * Temporary scoping of a JSON object via [let]:
 *
 * ```
 * .json {user.json}::let
 *     .1::get {name} is .1::get {age} years old
 * ```
 *
 * @param path path of the JSON file, with extension. Relative paths are resolved from the current file's location
 * @return the content of the file, as a dictionary or collection
 * @throws IllegalArgumentException if the file does not exist or is not a valid JSON file
 * @permission [Permission.ProjectRead] to read JSON files located in the project directory
 * @permission [Permission.GlobalRead] to read JSON files located outside the project directory
 * @wiki data-from-json
 */
@QFunction
fun json(
    @Injected context: Context,
    path: String,
): OutputValue<*> {
    val file = file(context, path)
    val jsonObject = Json.parseToJsonElement(file.readText())
    return JsonValueDeserializer.deserialize(jsonObject)!!
}

/**
 * Displays a table loaded from a CSV file. The first row of the file is the header.
 *
 * ```
 * .csv {sales.csv} caption:{Sales in 2026}
 * ```
 *
 * The resulting table is a regular table, so it can be manipulated via functions such as [tableSort].
 *
 * @param path path of the CSV file, with extension. Relative paths are resolved from the current file's location
 * @param mode how cell content is read: `plain` displays it as is, `markdown` renders Markdown formatting such as `**bold**`
 * @param caption caption of the table. If set, the table is numbered according to the current [numbering] format
 * @param referenceId ID to cross-reference the table via [reference]
 * @return the table
 * @permission [Permission.ProjectRead] to read CSV files located in the project directory
 * @permission [Permission.GlobalRead] to read CSV files located outside the project directory
 * @wiki table-from-csv
 */
@QFunction
fun csv(
    @Injected context: Context,
    path: String,
    @LikelyNamed mode: CsvParsingMode = CsvParsingMode.PLAIN,
    @LikelyNamed caption: InlineMarkdownContent? = null,
    @Name("ref") referenceId: String? = null,
): NodeValue {
    val file = file(context, path)
    val columns = mutableListOf<Table.MutableColumn>()
    val source = Buffer().apply { write(file.readBytes()) }
    val rows = csvReader().read(source) { it.withHeader().toList() }

    // CSV is read row-by-row, while the Table is built by columns.
    rows.forEach { row ->
        row.entries.forEachIndexed { index, (header, content) ->
            val cell = mode.transform(content.trim(), context).let(Table::Cell)

            if (index < columns.size) {
                // Adding cell to existing column.
                columns[index].cells += cell
            } else {
                // Pushing new column.
                val headerCell = mode.transform(header.trim(), context).let(Table::Cell)
                columns +=
                    Table.MutableColumn(
                        alignment = Table.Alignment.NONE,
                        header = headerCell,
                        cells = mutableListOf(cell),
                    )
            }
        }
    }

    return Table(
        columns = columns.map { it.toColumn() },
        caption = caption?.children,
        referenceId = referenceId,
    ).wrappedAsValue()
}
