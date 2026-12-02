package com.quarkdown.core

import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.document.size.Size
import com.quarkdown.core.document.size.Sizes
import com.quarkdown.core.document.size.cm
import com.quarkdown.core.document.size.mm
import com.quarkdown.core.document.size.px
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.function.error.InvalidLambdaArgumentCountException
import com.quarkdown.core.function.value.BooleanValue
import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.LambdaValue
import com.quarkdown.core.function.value.NumberValue
import com.quarkdown.core.function.value.OrderedCollectionValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.factory.IllegalRawValueException
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.misc.color.Color
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.slice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Tests of retrieval of value wrappers from raw strings.
 */
class ValueFactoryTest {
    private fun newContext() = MutableContext(QuarkdownFlavor).apply { attachMockPipeline() }

    @Test
    fun `body argument is lexed in place`() {
        // A body argument holds its input, not a copy of its text: what it parses into keeps source positions.
        val body = SourceInput.of("xx Hello .func {x}").let { it.slice(3, it.end) }
        val context = newContext()
        val content = ValueFactory.inlineMarkdown(DynamicValue(body), context).unwrappedValue.children
        val call = content.filterIsInstance<FunctionCallNode>().single()
        assertEquals(9 until 18, context.locationOf(call)?.let { it.start until it.endExclusive })
    }

    @Test
    fun string() {
        assertEquals(StringValue("Hello, world!"), ValueFactory.string("Hello, world!"))
    }

    @Test
    fun number() {
        assertEquals(NumberValue(42), ValueFactory.number("42"))
        assertEquals(16.3F, ValueFactory.number("16.3").unwrappedValue)
        assertFails { ValueFactory.number("num") }
        assertFails { ValueFactory.number("16.3.2") }
    }

    @Test
    fun boolean() {
        assertEquals(BooleanValue(false), ValueFactory.boolean("false"))
        assertEquals(BooleanValue(false), ValueFactory.boolean("no"))
        assertEquals(BooleanValue(true), ValueFactory.boolean("true"))
        assertEquals(BooleanValue(true), ValueFactory.boolean("yes"))
        assertFails { ValueFactory.boolean("y") }
    }

    @Test
    fun range() {
        assertEquals(Range(1, 9), ValueFactory.range("1..9").unwrappedValue)
        assertEquals(Range(null, 11), ValueFactory.range("..11").unwrappedValue)
        assertEquals(Range(14, null), ValueFactory.range("14..").unwrappedValue)
        assertEquals(Range(null, null), ValueFactory.range("..").unwrappedValue)
    }

    @Test
    fun size() {
        assertEquals(Size(10.0, Size.Unit.PIXELS), ValueFactory.size("10px").unwrappedValue)
        assertEquals(Size(8.0, Size.Unit.POINTS), ValueFactory.size("8pt").unwrappedValue)
        assertEquals(Size(16.2, Size.Unit.CENTIMETERS), ValueFactory.size("16.2cm").unwrappedValue)
        assertEquals(Size(-16.2, Size.Unit.CENTIMETERS), ValueFactory.size("-16.2cm").unwrappedValue)
        assertEquals(Size(1.4, Size.Unit.MILLIMETERS), ValueFactory.size("1.4mm").unwrappedValue)
        assertEquals(Size(8.2, Size.Unit.INCHES), ValueFactory.size("8.2in").unwrappedValue)
        assertEquals(Size(0.7, Size.Unit.EMS), ValueFactory.size("0.7em").unwrappedValue)
        assertEquals(Size(-0.7, Size.Unit.EMS), ValueFactory.size("-0.7em").unwrappedValue)
        assertEquals(Size(20.2, Size.Unit.PERCENTAGE), ValueFactory.size("20.2%").unwrappedValue)
        assertEquals(Size(32.95, Size.Unit.PIXELS), ValueFactory.size("32.95").unwrappedValue)
        assertEquals(32.95.px, ValueFactory.size("32.95").unwrappedValue)
        assertFails { ValueFactory.size("px") }
        assertFails { ValueFactory.size("abc") }
        assertFails { ValueFactory.size("3abc") }
        assertFails { ValueFactory.size("10.10.2cm") }
        assertFails { ValueFactory.size("--10cm") }
        assertFails { ValueFactory.size("") }
    }

    @Test
    fun sizes() {
        assertEquals(
            Sizes(
                Size(10.0, Size.Unit.PIXELS),
                Size(10.0, Size.Unit.PIXELS),
                Size(10.0, Size.Unit.PIXELS),
                Size(10.0, Size.Unit.PIXELS),
            ),
            ValueFactory.sizes("10px").unwrappedValue,
        )
        assertEquals(
            Sizes(all = Size(10.0, Size.Unit.PIXELS)),
            ValueFactory.sizes("10px").unwrappedValue,
        )
        assertEquals(
            Sizes(all = Size(13.2, Size.Unit.CENTIMETERS)),
            ValueFactory.sizes("13.2cm").unwrappedValue,
        )
        assertEquals(
            Sizes(
                9.2.cm,
                3.8.mm,
                9.2.cm,
                3.8.mm,
            ),
            ValueFactory.sizes("9.2cm 3.8mm").unwrappedValue,
        )
        assertEquals(
            Sizes(
                vertical = Size(9.2, Size.Unit.CENTIMETERS),
                horizontal = Size(3.8, Size.Unit.MILLIMETERS),
            ),
            ValueFactory.sizes("9.2cm 3.8mm").unwrappedValue,
        )
        assertEquals(
            Sizes(
                vertical = Size(9.2, Size.Unit.PERCENTAGE),
                horizontal = Size(20.0, Size.Unit.PERCENTAGE),
            ),
            ValueFactory.sizes("9.2% 20.0%").unwrappedValue,
        )

        assertFails { ValueFactory.sizes("10px 12px 8px") }
        assertFails { ValueFactory.sizes("2xy") }
    }

    @Test
    fun color() {
        assertEquals(Color(255, 0, 0), ValueFactory.color("#FF0000").unwrappedValue)
        assertEquals(Color(255, 0, 0), ValueFactory.color("red").unwrappedValue)
        assertEquals(Color(0, 0, 0), ValueFactory.color("#000000").unwrappedValue)
        assertEquals(Color(0, 0, 0), ValueFactory.color("BLACK").unwrappedValue)
        assertEquals(Color(255, 99, 71), ValueFactory.color("ToMaTo").unwrappedValue)
        assertEquals(Color(145, 168, 50), ValueFactory.color("#91a832").unwrappedValue)
        assertEquals(Color(145, 168, 50), ValueFactory.color("rgb(145, 168, 50)").unwrappedValue)
        assertEquals(Color(120, 111, 93), ValueFactory.color("rgb(120,111,93)").unwrappedValue)
        assertEquals(Color(120, 111, 93, 0.5), ValueFactory.color("rgba(120, 111, 93, 0.5)").unwrappedValue)
        assertEquals(Color(50, 113, 168), ValueFactory.color("hsv(208, 70, 66)").unwrappedValue)
        assertEquals(Color(50, 113, 168), ValueFactory.color("hsv(568, 70, 66)").unwrappedValue)
        assertEquals(Color(50, 113, 168), ValueFactory.color("hsl(208, 54, 43)").unwrappedValue)
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("abc") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("#hello") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("rgb(300, 200, 200)") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("rgb(300, 200, 200, 0.8)") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("rgba(100, 200, 200, 1.5)") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("hsl(120, 105, 20)") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("hsv(120, 10,200)") }
        assertFailsWith<IllegalRawValueException> { ValueFactory.color("hsv(20, 10, 50, 10)") }
    }

    @Test
    fun enum() {
        @Suppress("UNCHECKED_CAST")
        val values = Size.Unit.entries.toTypedArray() as Array<Enum<*>>

        assertEquals(Size.Unit.PIXELS, ValueFactory.enum("pixels", values).unwrappedValue)
        assertEquals(Size.Unit.CENTIMETERS, ValueFactory.enum("centimeters", values).unwrappedValue)
        assertEquals(Size.Unit.MILLIMETERS, ValueFactory.enum("milliMeTers", values).unwrappedValue)
        assertNull(ValueFactory.tryOrNull { enum("abc", values) })
    }

    @Test
    fun `no arguments lambda`() {
        with(ValueFactory.lambda("hello", newContext())) {
            assertIs<LambdaValue>(this)
            assertEquals("hello", unwrappedValue.invoke<String, StringValue> { ValueFactory.string(it) }.unwrappedValue)
        }
    }

    @Test
    fun `two implicit arguments lambda`() {
        assertEquals(
            "hello world from iamgio",
            ValueFactory
                .lambda("hello .1 from .2", newContext())
                .unwrappedValue
                .invoke<String, StringValue>(
                    StringValue("world"),
                    StringValue("iamgio"),
                ) { ValueFactory.string(it) }
                .unwrappedValue,
        )
    }

    @Test
    fun `two explicit arguments lambda`() {
        assertEquals(
            "hello world from iamgio",
            ValueFactory
                .lambda(
                    "to from: hello .to from .from",
                    newContext(),
                ).unwrappedValue
                .invoke<String, StringValue>(
                    StringValue("world"),
                    StringValue("iamgio"),
                ) { ValueFactory.string(it) }
                .unwrappedValue,
        )
    }

    @Test
    fun `present optional parameter lambda`() {
        assertEquals(
            "hello world from iamgio",
            ValueFactory
                .lambda(
                    "to?: hello .to from iamgio",
                    newContext(),
                ).unwrappedValue
                .invoke<String, StringValue>(
                    StringValue("world"),
                ) { ValueFactory.string(it) }
                .unwrappedValue,
        )
    }

    @Test
    fun `unpassed optional parameter lambda`() {
        assertEquals(
            "hello None from iamgio",
            ValueFactory
                .lambda(
                    "to?: hello .to from iamgio",
                    newContext(),
                ).unwrappedValue
                .invoke<String, StringValue> { ValueFactory.string(it) }
                .unwrappedValue,
        )
    }

    @Test
    fun `one-passed two optional parameters lambda`() {
        assertEquals(
            "hello world from None",
            ValueFactory
                .lambda(
                    "to from?: hello .to from .from",
                    newContext(),
                ).unwrappedValue
                .invoke<String, StringValue>(
                    StringValue("world"),
                ) { ValueFactory.string(it) }
                .unwrappedValue,
        )
    }

    @Test
    fun `unallowed mixing of explicit and implicit arguments in lambda`() {
        assertFailsWith<InvalidLambdaArgumentCountException> {
            ValueFactory
                .lambda("to: hello .to from .2", newContext())
                .unwrappedValue
                .invoke<String, StringValue>(
                    StringValue("world"),
                    StringValue("iamgio"),
                ) { ValueFactory.string(it) }
                .unwrappedValue
        }
    }

    @Test
    fun `simple iterable`() {
        val context = newContext()
        assertEquals(
            listOf(DynamicValue("1", context), DynamicValue("2", context), DynamicValue("3", context)),
            ValueFactory
                .iterable(
                    """
                    - 1
                    - 2
                    - 3
                    """.trimIndent(),
                    context,
                ).unwrappedValue,
        )
    }

    @Test
    fun `nested iterable, compact`() {
        val context = newContext()
        assertEquals(
            listOf(
                OrderedCollectionValue(
                    listOf(DynamicValue("11", context), DynamicValue("12", context)),
                ),
                OrderedCollectionValue(
                    listOf(DynamicValue("22", context)),
                ),
            ),
            ValueFactory
                .iterable(
                    """
                    - - 11
                      - 12
                    - - 22
                    """.trimIndent(),
                    context,
                ).unwrappedValue,
        )
    }

    private fun complexIterableResult(context: Context) =
        listOf(
            OrderedCollectionValue(
                listOf(
                    DynamicValue("11", context),
                    DynamicValue("12", context),
                    OrderedCollectionValue(
                        listOf(
                            DynamicValue("121", context),
                            DynamicValue("122", context),
                        ),
                    ),
                ),
            ),
            OrderedCollectionValue(
                listOf(
                    OrderedCollectionValue(
                        listOf(DynamicValue("211", context)),
                    ),
                    DynamicValue("22", context),
                ),
            ),
        )

    @Test
    fun `complex nested iterable, compact`() {
        val context = newContext()
        assertEquals(
            complexIterableResult(context),
            ValueFactory
                .iterable(
                    """
                    - - 11
                      - 12
                      - - 121
                        - 122
                    - - - 211
                      - 22
                    """.trimIndent(),
                    context,
                ).unwrappedValue,
        )
    }

    @Test
    fun `complex nested iterable, extended syntax`() {
        val context = newContext()
        assertEquals(
            complexIterableResult(context),
            ValueFactory
                .iterable(
                    """
                    - :
                      - 11
                      - 12
                      - :
                        - 121
                        - 122
                    - :
                      - :
                        - 211
                      - 22
                    """.trimIndent(),
                    context,
                ).unwrappedValue,
        )
    }

    @Test
    fun `simple dictionary`() {
        assertEquals(
            DictionaryValue(
                mutableMapOf(
                    "abc" to DynamicValue("1"),
                    "def" to DynamicValue("2"),
                    "ghi" to DynamicValue("3"),
                ),
            ),
            ValueFactory.dictionary(
                """
                - abc: 1
                - def: 2
                - ghi: 3
                """.trimIndent(),
                newContext(),
            ),
        )
    }

    @Test
    fun `nested dictionary`() {
        assertEquals(
            DictionaryValue(
                mutableMapOf(
                    "abc" to
                        DictionaryValue(
                            mutableMapOf(
                                "def" to DynamicValue("1"),
                                "ghi" to DynamicValue("2"),
                            ),
                        ),
                ),
            ),
            ValueFactory.dictionary(
                """
                - abc
                  - def: 1
                  - ghi: 2
                """.trimIndent(),
                newContext(),
            ),
        )
    }

    @Test
    fun `complex nested dictionary`() {
        assertEquals(
            DictionaryValue(
                mutableMapOf(
                    "a" to DynamicValue("1"),
                    "b" to
                        DictionaryValue(
                            mutableMapOf(
                                "c" to DynamicValue("2"),
                                "d" to DynamicValue("3"),
                            ),
                        ),
                    "e" to DynamicValue("4"),
                    "f" to
                        DictionaryValue(
                            mutableMapOf(
                                "g" to
                                    DictionaryValue(
                                        mutableMapOf(
                                            "h" to DynamicValue("5"),
                                            "i" to
                                                DictionaryValue(
                                                    mutableMapOf(
                                                        "j" to DynamicValue("6"),
                                                    ),
                                                ),
                                        ),
                                    ),
                                "k" to DynamicValue("7"),
                            ),
                        ),
                    "l" to DynamicValue("8"),
                ),
            ),
            ValueFactory.dictionary(
                """
                - a: 1
                - b
                  - c: 2
                  - d: 3
                - e: 4
                - f
                    - g:
                      - h: 5
                      - i
                        - j: 6
                    - k: 7
                - l: 8
                """.trimIndent(),
                newContext(),
            ),
        )
    }
}
