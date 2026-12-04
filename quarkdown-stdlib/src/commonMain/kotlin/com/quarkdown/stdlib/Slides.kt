@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.quarkdown.block.SlidesFragment
import com.quarkdown.core.ast.quarkdown.block.SlidesSpeakerNote
import com.quarkdown.core.ast.quarkdown.invisible.SlidesConfigurationInitializer
import com.quarkdown.core.document.DocumentType
import com.quarkdown.core.document.slides.Transition
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.reflect.annotation.OnlyForDocumentType
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Configures the behavior of a `slides` document.
 *
 * ```
 * .slides transition:{zoom} speed:{fast} controls:{no}
 * ```
 *
 * Settings that are not specified keep their default.
 *
 * @param center whether the content of each slide is vertically centered
 * @param showControls whether navigation arrows are displayed
 * @param showNotes whether [speakerNote]s are displayed to the audience, outside of the speaker view
 * @param transitionStyle animation between slides
 * @param transitionSpeed speed of the animation between slides. Has no effect if [transitionStyle] is unset
 * @return an invisible element that applies the configuration
 * @wiki slides-configuration
 */
@QFunction
@OnlyForDocumentType(DocumentType.SLIDES)
@Name("slides")
fun setSlidesConfiguration(
    @LikelyNamed center: Boolean? = null,
    @Name("controls") showControls: Boolean? = null,
    @Name("speakernotes") showNotes: Boolean? = null,
    @Name("transition") transitionStyle: Transition.Style? = null,
    @Name("speed") transitionSpeed: Transition.Speed = Transition.Speed.DEFAULT,
): NodeValue =
    SlidesConfigurationInitializer(
        center,
        showControls,
        showNotes,
        transitionStyle?.let { Transition(it, transitionSpeed) },
    ).wrappedAsValue()

/**
 * Reveals content step by step within a slide: the content appears, or changes,
 * when the presenter advances, before moving to the next slide.
 * Multiple fragments in the same slide are revealed in order.
 *
 * ```
 * .fragment
 *     This appears on the next click.
 * ```
 *
 * @param behavior how the content reacts when the presenter advances, such as appearing or disappearing
 * @param content content to reveal
 * @return the fragment
 * @wiki slides-fragment
 */
@QFunction
@OnlyForDocumentType(DocumentType.SLIDES)
fun fragment(
    behavior: SlidesFragment.Behavior = SlidesFragment.Behavior.SHOW,
    @Body content: MarkdownContent,
) = SlidesFragment(behavior, content.children).wrappedAsValue()

/**
 * Adds a note to the current slide, visible only to the presenter.
 * Notes are displayed in the speaker view, which is opened by pressing `S` during the presentation.
 *
 * ```
 * .speakernote
 *     Remember to mention the survey results.
 * ```
 *
 * @param content content of the note
 * @return the note, which is not displayed on the slide
 * @wiki slides-speaker-notes
 */
@QFunction
@OnlyForDocumentType(DocumentType.SLIDES)
@Name("speakernote")
fun speakerNote(
    @LikelyBody content: MarkdownContent,
): NodeValue = SlidesSpeakerNote(content.children).wrappedAsValue()
