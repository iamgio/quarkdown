@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import org.kodein.emoji.Emoji
import org.kodein.emoji.EmojiTemplateCatalog
import org.kodein.emoji.list

private val allEmojis by lazy { Emoji.list() }

private val emojiCatalog by lazy { EmojiTemplateCatalog(allEmojis) }

/**
 * Inserts an emoji by its shortcode, such as `smile`.
 *
 * An emoji can be described with:
 *
 * - A simple short-code: `.emoji {wink}` produces 😉
 * - A short-code with one skin tone: `.emoji {waving-hand~medium-dark}` produces 👋🏾
 * - A short-code with two skin tones: `.emoji {people-holding-hands~medium-light,medium-dark}` produces 🧑🏼‍🤝‍🧑🏾
 *
 * A complete list of shortcodes can be found at [quarkdown.com/tools/emoji](https://quarkdown.com/tools/emoji).
 *
 * The first call may take a moment, as the emoji catalog is loaded. Subsequent calls are faster.
 *
 * @param shortcode shortcode of the emoji, without surrounding colons.
 *                  Skin tones can be appended after `~`, separated by a comma if two are given
 * @return the emoji. If no emoji matches, the shortcode surrounded by colons as plain text, such as `:unknown:`
 * @wiki emojis
 */
@QFunction
fun emoji(shortcode: String) = emojiCatalog.replaceShortcodes(":$shortcode:").wrappedAsValue()

/**
 * Lists all available emojis, each mapped to its shortest shortcode.
 * ```
 * .foreach {.allemojis}
 *     emoji shortcode:
 *     The emoji .emoji has the shortcode .shortcode
 * ```
 *
 * > Did you know?
 * > [quarkdown.com/tools/emoji](https://quarkdown.com/tools/emoji) is generated from this function!
 *
 * @return a dictionary whose keys are emoji characters, and whose values are their shortest shortcodes
 * @wiki emojis
 */
@QFunction
@Name("allemojis")
fun allEmojis(): DictionaryValue<StringValue> =
    allEmojis
        .associate { it.details.string to (it.details.aliases.minByOrNull { alias -> alias.length } ?: "").wrappedAsValue() }
        .toMutableMap()
        .let(::DictionaryValue)
