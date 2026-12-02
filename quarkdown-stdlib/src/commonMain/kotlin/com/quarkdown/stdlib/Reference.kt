@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.quarkdown.reference.CrossReference
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Creates a cross-reference to an element of the document, linking to it.
 * It is displayed as the element's label and number, such as *Figure 1.2*,
 * or, if the element is not numbered, as its caption or text.
 *
 * Elements that can be referenced, by assigning them an ID, include:
 *
 * - Headings
 *
 *   ```markdown
 *   # Heading {#id}
 *   ```
 *
 * - Figures
 *
 *   ```markdown
 *   ![Alt](image.png "Caption"){#id}
 *   ```
 *
 * - Tables
 *
 *   ```markdown
 *   | Header | Header |
 *   |--------|--------|
 *   | Cell   | Cell   |
 *   {#id}
 *   ```
 *
 * - Code blocks
 *
 *   ~~~markdown
 *   ```python {#id}
 *   print("Hello, World!")
 *   ```
 *   ~~~
 *
 * - Custom [numbered] blocks
 *
 *   ```markdown
 *   .numbered {key} ref:{id}
 *   ```
 *
 * The element can then be referenced anywhere in the document, even before it appears:
 *
 * ```
 * As shown in .ref {id}, ...
 * ```
 *
 * If no element has the given ID, `[???]` is displayed instead.
 *
 * @param id ID of the element to reference
 * @return the cross-reference
 * @wiki cross-references
 */
@QFunction
@Name("ref")
fun reference(id: String) = CrossReference(id).wrappedAsValue()
