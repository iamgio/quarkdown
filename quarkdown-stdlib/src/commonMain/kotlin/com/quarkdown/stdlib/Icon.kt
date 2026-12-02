@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.quarkdown.inline.IconImage
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Displays an icon from the icon library, by its name.
 *
 * HTML and PDF output use the [Bootstrap Icons](https://icons.getbootstrap.com/#icons) library.
 * Icon names are not validated: an unknown name results in an empty or broken icon, with no error.
 *
 * ```
 * .icon {github} Star us on GitHub!
 * ```
 *
 * @param name name of the icon, as listed by the icon library, without the `bi-` prefix
 * @return the icon, which can be inlined in text
 */
@QFunction
fun icon(name: String) = IconImage(name).wrappedAsValue()
