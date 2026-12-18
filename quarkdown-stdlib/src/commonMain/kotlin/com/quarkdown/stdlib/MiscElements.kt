@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.base.block.list.ListBlock
import com.quarkdown.core.ast.quarkdown.block.FileTree
import com.quarkdown.core.ast.quarkdown.inline.Keybinding
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.util.trimEntries
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.fileTreeFromList

/**
 * Displays a file tree, such as a project structure, from a Markdown list.
 * An item with a nested list is displayed as a directory, and any other item as a file,
 * except for `...`, which is displayed as an ellipsis representing omitted content.
 *
 * To display an item without children as a directory, add a trailing slash (`/`). In HTML output, the slash itself is not displayed.
 *
 * Example:
 * ```
 * .filetree
 *     - src
 *       - main.ts
 *       - utils.ts
 *     - target/
 *     - README.md
 * ```
 * @param content Markdown list of file and directory names
 * @return the file tree
 * @throws IllegalArgumentException if [content] does not start with a list
 */
@QFunction
@Name("filetree")
fun fileTree(
    @Body content: MarkdownContent,
): NodeValue {
    val rawListNode =
        content.children.firstOrNull() as? ListBlock
            ?: throw IllegalArgumentException("Content of file tree must be a list.")

    return FileTree(fileTreeFromList(rawListNode)).wrappedAsValue()
}

/**
 * Displays a keyboard shortcut, adapted to the reader's operating system:
 * on macOS, modifier keys use their native symbols, such as `⌘` for Command and `⌥` for Option.
 *
 * Keys are separated by `+`, `,`, or `-`.
 *
 * Recognized modifiers, case-insensitive:
 * - `mod`, `meta`: the primary modifier, which is `⌘` on macOS and `Ctrl` elsewhere.
 * - `cmd`, `command`: `⌘` (macOS Command key) on all platforms.
 * - `ctrl`, `control`: Ctrl, or `⌃` on macOS.
 * - `alt`, `option`: Alt, or `⌥` on macOS.
 * - `shift`: Shift.
 *
 * Since `+`, `,`, and `-` are separators, the corresponding keys are written as
 * `plus`, `comma`, and `dash` (or `minus`). `dot` (or `period`) is also available.
 *
 * Any other key is displayed as written, with its first letter capitalized.
 *
 * Example:
 * ```markdown
 * Press .keybinding {Ctrl+Shift+K} to delete the line.
 *
 * Press .keybinding {Cmd+C} to copy.
 *
 * Press .keybinding {Mod+C} platform:{macos} to always display macOS symbols.
 *
 * Press .keybinding {Ctrl+plus} to zoom in.
 * ```
 *
 * @param input keys to press, separated by `+`, `,`, or `-`
 * @param platform target platform that determines how modifier keys are displayed:
 *                 `auto` (adapts to the reader's OS), `pc` (always Windows/Linux labels), or `macos` (always macOS symbols)
 * @return the keyboard shortcut
 * @throws IllegalArgumentException if the input does not contain any key
 */
@QFunction
fun keybinding(
    input: String,
    platform: Keybinding.Platform = Keybinding.Platform.AUTO,
): NodeValue {
    val keys = input.split(Regex("[+,-]")).trimEntries()

    require(keys.isNotEmpty()) { "At least one key must be specified." }

    val parts: List<Keybinding.Part> =
        keys.map {
            when (it.lowercase()) {
                "meta", "mod" -> Keybinding.PrimaryModifier
                "cmd", "command" -> Keybinding.CmdModifier
                "ctrl", "control" -> Keybinding.CtrlModifier
                "alt", "option" -> Keybinding.AltModifier
                "shift" -> Keybinding.ShiftModifier
                "plus" -> Keybinding.Key("+")
                "comma" -> Keybinding.Key(",")
                "dash", "minus" -> Keybinding.Key("-")
                "dot", "period" -> Keybinding.Key(".")
                else -> Keybinding.Key(it.replaceFirstChar(Char::titlecase))
            }
        }
    return Keybinding(parts, platform).wrappedAsValue()
}
