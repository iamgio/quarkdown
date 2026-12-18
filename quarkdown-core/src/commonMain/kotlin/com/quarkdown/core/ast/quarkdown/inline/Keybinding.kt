package com.quarkdown.core.ast.quarkdown.inline

import com.quarkdown.core.ast.Node
import com.quarkdown.core.visitor.node.NodeVisitor

/**
 * A keyboard shortcut or key combination, rendered as a sequence of key labels.
 * Each [Part] represents a single key or modifier in the combination.
 * @param parts the ordered list of keys and modifiers in the combination
 * @param platform target platform that determines how modifier keys are displayed
 */
class Keybinding(
    val parts: List<Part>,
    val platform: Platform = Platform.AUTO,
) : Node {
    /**
     * The target platform that determines how modifier keys are displayed.
     */
    enum class Platform {
        /**
         * Adapts modifier labels to the reader's operating system (e.g. `⌘` on macOS, `Ctrl` elsewhere).
         */
        AUTO,

        /**
         * Always displays standard PC (Windows/Linux) modifier labels (e.g. `Ctrl`, `Alt`, `Shift`).
         */
        PC,

        /**
         * Always displays macOS modifier symbols (e.g. `⌘`, `⌃`, `⌥`, `⇧`).
         */
        MACOS,
        ;

        /**
         * Resolves the primary display label of [part] for this platform.
         */
        fun displayName(part: Part): String =
            when (this) {
                AUTO, PC -> part.displayName
                MACOS -> part.macDisplayName
            }

        /**
         * Resolves the macOS-specific override label of [part], or `null` if no runtime platform swap should occur.
         */
        fun macOverride(part: Part): String? =
            when (this) {
                AUTO -> part.macDisplayName.takeIf { it != part.displayName }
                PC, MACOS -> null
            }

        /**
         * Resolves a single static display label for [part] in non-interactive outputs (such as Markdown or plain text).
         */
        fun staticDisplayName(part: Part): String {
            val primary = displayName(part)
            val mac = macOverride(part)
            return when {
                mac == null || part is ShiftModifier -> primary
                else -> "$primary/$mac"
            }
        }
    }

    /**
     * A single part of a keybinding, representing either a regular key or a modifier key.
     */
    sealed interface Part {
        /**
         * The display name of this part.
         */
        val displayName: String

        /**
         * The display name of this part on macOS. By default, this is the same as [displayName].
         */
        val macDisplayName: String
            get() = displayName
    }

    /**
     * A regular (non-modifier) key.
     * @param name the display name of this key, as-is
     */
    data class Key(
        val name: String,
    ) : Part {
        override val displayName: String
            get() = name
    }

    /**
     * `Ctrl` on Windows/Linux, `Cmd` on macOS.
     */
    data object PrimaryModifier : Part {
        override val displayName: String
            get() = "Ctrl"

        override val macDisplayName: String
            get() = CmdModifier.displayName
    }

    /**
     * `⌘` (macOS Command key) on all platforms.
     */
    data object CmdModifier : Part {
        override val displayName: String
            get() = "\u2318"
    }

    /**
     * `Ctrl` on Windows/Linux/macOS.
     */
    data object CtrlModifier : Part {
        override val displayName: String
            get() = "Ctrl"

        override val macDisplayName: String
            get() = "\u2303"
    }

    /**
     * `Alt` on Windows/Linux, `Option` on macOS.
     */
    data object AltModifier : Part {
        override val displayName: String
            get() = "Alt"

        override val macDisplayName: String
            get() = "\u2325"
    }

    /**
     * `Shift` on Windows/Linux/macOS.
     */
    data object ShiftModifier : Part {
        override val displayName: String
            get() = "Shift"

        override val macDisplayName: String
            get() = "\u21E7"
    }

    override fun <T> accept(visitor: NodeVisitor<T>): T = visitor.visit(this)
}
