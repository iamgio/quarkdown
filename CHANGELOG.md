# Changelog

## [Unreleased]

### Added

#### [Context propagation with `.provide` and `.context`](https://quarkdown.com/wiki/context-propagation)

Use `.provide {key} {value}` to share values down the call stack, and `.context {key}` to read them from nested functions down the stack.

In the following example, the `currency` value is provided from the `.pricing` function down to the `.price` function:

```markdown
.function {plan}
    name price:
    .name is **.price .context {currency}**

.function {pricing}
    currency:
    .provide {currency} {.currency}

    .column
        .plan {Starter} {9}

        .plan {Pro} {29}

.pricing {USD}
```

> Output:
>
> Starter is **9 USD**
> Pro is **29 USD**


#### Language server: dynamic analysis

The language server, powering Quarkdown Studio and the VS Code extension, now:
- suggests functions and variables declared with `.function` and `.var`;
- suggests parameters inside a `.function`'s body;
- autocompletes `.super` calls inside `.extend`'s body;
- shows compilation errors in code.

#### [`_setup.qd` is now doctype-agnostic and repeatable](https://quarkdown.com/wiki/shared-setup)

The optional `_setup.qd` file is now a built-in feature applied to all Quarkdown documents, rather than being `docs`-only.

A `_setup.qd` file can be placed at the project root as well as in any subdirectory. Every document automatically includes all `_setup.qd` files along the path from the project root down to its own directory, making it easy to share layout, styling, and function declarations across the whole project or customize specific subtrees:

```text
main.qd
_setup.qd        # applied to every page
guides/
 |  _setup.qd    # applied to pages in guides/ (after root _setup.qd)
 |  page-1.qd
 |  page-2.qd
```

> `_setup.qd`:
>
> ```markdown
> .cssproperties
>     - link-color: purple
>
> .pagemargin {topleft}
>     My docs
>
> .function {myfunction}
>     My shared logic...
> ```

#### [Extending the document root with `.extend {document}`](https://quarkdown.com/wiki/extending-functions)

The new `.document` primitive function backs the document root. Extending it via `.extend {document}` wraps the entire document and every subdocument it spawns, making it easy to share per-page rules:

```markdown
.extend {document}
    content:
    .super
        This is a header at the beginning of every page.

        .content

        This is a footer at the end of every page.
```

#### [Error positions](https://quarkdown.com/wiki/logging)

Error boxes and stderr now show the stacktrace of the failing function call and their coordinates, as `path:line:column`.

#### [String encoding and decoding with `.encode` and `.decode`](https://quarkdown.com/wiki/encoding)

Added `.encode {string} {format}` and `.decode {string} {format}`, supporting `base64`, `base64url`, `hex`, and `url` formats.

```markdown
.encode {Hello, world!} format:{base64}

.decode {SGVsbG8sIHdvcmxkIQ==} format:{base64}
```

> Output:
>
> SGVsbG8sIHdvcmxkIQ==
> 
> Hello, world!

#### ARM64 Docker image

The Docker image is now published for `linux/arm64` alongside `linux/amd64`.

Thanks @dddanielliu!

### Changed

#### Revamped `docs` layout

Revamped the `.doctype {docs}` layout, styling, and navigation interactions for a modern documentation experience across desktop, tablet, and mobile viewports. Check it out on [quarkdown.com/wiki](https://quarkdown.com/wiki).

#### Faster `paged` pagination and rendering

Improved runtime performance for `paged` documents, where pagination is now up to ~2x faster on long documents.

#### Language server: smoother completions

The language server's completion engine now provides more accurate and context-aware suggestions, including:
- Context-aware snippets: completions adapt to inline vs. block context, avoid inserting trailing spaces, keep inline parameters before body blocks (e.g. `.heading`, `.link`), and insert only the function name when renaming an existing call.
- Native choice pickers: parameters with fixed allowed values now use snippet choice dropdowns instead of literal `a|b|c` placeholders.
- Smarter parameter suggestions: typing a space now automatically triggers parameter completions, and suggestions no longer leak onto subsequent lines of prose.
- Unclosed-brace value completions: allowed values are now suggested immediately after typing `{`, even before a closing `}` is present.

#### Slimmer math font

Math formulas now use a slimmer font weight that mirrors LaTeX's rendering.

#### Improved text wrapping and hyphenation

Documents now have more natural line breaking and justification across headings, captions, paragraphs, lists, footnotes, and inline code.

<img width="600" alt="Before and after text wrapping and hyphenation" src="https://github.com/user-attachments/assets/a803a1f3-bfe1-4505-934f-22e5ebfec644" />

#### [`.keybinding`](https://quarkdown.com/wiki/keybindings)

- Added the `platform` parameter (`auto`, `pc`, `macos`) to force PC or macOS modifier labels.
- Keybinding labels now use a system sans-serif font instead of monospace.
- `cmd` and `command` now always display `⌘` on all platforms. Use `mod` or `meta` for platform-aware primary modifiers.

### Deprecated

#### `.include {docs}` (breaking change)

`.include {docs}` is now deprecated and will be removed in v3.1.0.

- In `main.qd`, replace `.include {docs}` with `.doctype {docs}`
- On subdocuments, remove `.include {docs}`

>
>  `main.qd`:
>  ```diff
>  .docname {My page}
>  .doclang {English}
>  - .include {docs}
>  + .doctype {docs}
>  
>  My home page...
>  ```
>
>  `mypage.qd`:
>  ```diff
>  .docname {My page}
>  - .include {docs}
>
>  My page content...
>  ```

#### `.include {paper}` and `.include {latex-siunitx}` (breaking change)

The built-in `paper` and `latex-siunitx` library implementations have been removed and replaced by official `@atoms` packages. Existing `.include {paper}` and `.include {latex-siunitx}` calls now emit a deprecation error, and the stub library files will be removed in v3.1.0:

```diff
- .include {paper}
+ .include {@atoms/simple-paper-blocks:1.0.0}
```

```diff
- .include {latex-siunitx}
+ .include {@atoms/siunitx:1.0.0}
```

### Removed

#### `--forbid-function-overwriting` (breaking change)

The `--forbid-function-overwriting` CLI option has been removed.

### Fixed

#### Top margin overrides on first elements of `paged` pages

Custom top margins, set via inline `margin` parameters or `.css`, now apply correctly to the first element of a page in `paged` documents.

#### Cross-subdocument context for `.function` and `.extend`

Custom functions and `.extend` wrappers defined in a parent document now evaluate correctly against the calling subdocument's context. Calls such as `.docname` now target the active subdocument instead of the parent.

#### [LSP] Completions and warnings in chained function calls

In a chained function call, the language server now correctly reads the arguments of the function the cursor is in. This fix includes value completions, parameter suggestions, and diagnostics.

#### [LSP] Outdated content after fast edits

While typing quickly, completions and hover could briefly act on an older version of the document.

#### [LSP] Function completion snippets above an existing indented body

Autocompleting a function call above an already-indented line now omits the body argument placeholder.

## [2.8.0] - 2026-11-26

### Added

#### [Last separator in `.join`](https://quarkdown.com/wiki/loops#join)

`.join` now accepts an optional `last` parameter, the separator placed before the last element, which is useful for natural-language lists:

```markdown
.var {letters}
  - A
  - B
  - C

.letters::join last:{" and "}
```

The output is `A, B and C`. If `last` is not set, `separator` is used.

#### [Preserving whitespace in quoted arguments](https://quarkdown.com/wiki/syntax-of-a-function-call#whitespace-in-arguments)

Leading and trailing whitespace in a function call argument is ignored. You can now keep it by enclosing the argument in double quotes, placed right next to the braces. The quotes are removed from the value:

```markdown
.letters::join separator:{" | "}
```

The content is still evaluated as usual, including Markdown and function calls.

This is a breaking change for arguments that start and end with a double quote, whose quotes are now removed. To keep them, escape them: `{\"Hello\"}`.

### Changed

#### Borderless Mermaid diagrams in `paperwhite`

The `paperwhite` color theme no longer draws a border around Mermaid diagrams. This was a regression introduced in v2.1.2.

#### Latin Modern font in `latex`

The `latex` layout theme now uses Latin Modern Roman instead of Computer Modern, matching the font of modern LaTeX documents, also covering a more characters, at a third of the previous size. The change appears imperceptible to readers.

### Removed

#### `.string` (breaking change)

The `.string` function has been removed. To keep leading and trailing whitespace in an argument, [enclose it in double quotes](https://quarkdown.com/wiki/syntax-of-a-function-call#whitespace-in-arguments) instead: `.uppercase {.string {" hello "}}` becomes `.uppercase {" hello "}`.

### Fixed

#### Text values are no longer evaluated as Quarkdown code when turned dynamic

Fixed an issue that caused a static string value to be evaluated as Quarkdown source when converted to a dynamic value.

For example, suppose the content of `.env {PATH}` contained `/home/user/.cargo/bin`. When passed through a custom function, or dynamic functions like `.otherwise` and `.takeif`, the string `.cargo` was interpreted as a function call.

These values are now always displayed as plain text.

#### [Bibliography](https://quarkdown.com/wiki/bibliography): keeping URLs and DOIs verbatim

In BibTeX bibliographies, `url` and `doi` values containing `--` or `---` had their hyphens turned into dashes, which broke the resulting links. These fields are now kept exactly as written.

As a consequence, TeX escapes in these fields are no longer interpreted. For example, write `~` rather than `\~` in a URL.

See [michel-kraemer/citeproc-java#355](https://github.com/michel-kraemer/citeproc-java/issues/355).

## [2.7.0] - 2026-10-29

This release marks one of Quarkdown's most significant milestones towards becoming a mature, community-driven project!

### Added

#### [Packages & package manager](https://quarkdown.com/wiki/packages)

This release comes with Quarkdown's long-awaited package manager! You can browse the available packages in the new [catalog](https://studio.quarkdown.com/atoms).

A package, called **_atom_**, can be easily included into your document the same way you `.include` any other local Quarkdown file, with the special syntax `@scope/name:version`.

The officially maintained scope, [`@atoms`](https://github.com/quarkdown-labs/atoms), is a GitHub-hosted repository anyone can contribute to.

```markdown
.include {@atoms/cowsay:1.0.0}

.cowsay {Hello, Quarkdown!}
```

We can't wait to see your creations!

#### [Project templates from packages](https://quarkdown.com/wiki/publishing-packages#templates)

`quarkdown create` can now scaffold a project from a template package, via the new `--template` option:

    quarkdown create --template @atoms/simple-cv:1.0.0

#### Linux-ARM support

Quarkdown now runs on Linux-aarch64!

Thanks @maximilianbarg!

#### [Styling options on `.row`, `.column` and `.grid`](https://quarkdown.com/wiki/stacks)

Stack functions now accept the same styling options as `.container`, such as `background`, `foreground`, `border`, `padding`, `radius` and the font options, along with `width` and `height`, without relying on container wrapping.

```markdown
.row gap:{1cm} width:{12cm} background:{teal} foreground:{white} padding:{12px} radius:{8px}
    A

    B
```

#### [Scoped page formatting in slides](https://quarkdown.com/wiki/page-format)

The `pages` and `side` parameters of `.pageformat`, previously available only in `paged` documents, now also work in `slides` documents. A scoped format applies its properties to the selected slides only.

```markdown
.pageformat pages:{2..3} background:{navy} alignment:{start}
```

#### [Page content padding](https://quarkdown.com/wiki/page-format)

`.pageformat` accepts a new `padding` parameter, which adds blank space inside the content area of each page, between its borders and the content.

```markdown
.pageformat padding:{1cm} bordercolor:{red}
```

#### [Color building and derivation](https://quarkdown.com/wiki/color)

The new `.color` function builds a color from its red, green, blue and alpha components, each optional, and a base color:

```markdown
.var {brand} {red}

.container background:{.brand::color alpha:{0.25}}
```

#### [New boolean operations: `and` and `or`](https://quarkdown.com/wiki/boolean#operators)

The new `and` and `or` functions combine two boolean values, complementing the existing `not`.

```markdown
.if {.x::islower than:{10}::and {.x::isgreater than:{0}}}
    x is between 0 and 10
```

#### [New collection operation: `contains`](https://quarkdown.com/wiki/boolean#operators)

The new `contains` function checks whether a string contains some text, a collection contains an element, or a dictionary contains a key.

```markdown
.var {letters}
    - A
    - B

.if {.letters::contains {B}}
    B is in the list
```

#### [New collection operation: `withindices`](https://quarkdown.com/wiki/loops#indices)

The new `withindices` function turns a collection into a dictionary that maps each element's position, starting at 1, to the element itself.
This makes numbered iteration straightforward.

```markdown
.var {letters}
    - A
    - B

.letters::withindices::foreach
    index letter:
    .index .letter
```

> Output:
> 1 A
> 2 B

#### [New collection operations: `findfirst` and `findall`](https://quarkdown.com/wiki/loops#find-elements)

The new `findfirst` function returns the first element of a collection that satisfies a condition, or `none` if there is no such element.
`findall` returns all of them as a new collection instead, like a filter.

```markdown
.var {numbers}
    - 3
    - 8
    - 12

.numbers::findfirst {n: .n::isgreater than:{5}}
```

> Output: `8`

#### [New loop: `join`](https://quarkdown.com/wiki/loops#join)

The new `join` function merges the elements of a collection into a single inline content, separated by `, ` or by a custom `separator`.

```markdown
.var {letters}
    - A
    - B
    - C

.letters::join
```

> Output: A, B, C

Like `foreach`, it also accepts a body that transforms each element before joining.

```markdown
.letters::withindices::join
    index letter:
    .index **.letter**
```

> Output: 1 **A**, 2 **B**, 3 **C**

#### New string operation: `split`

The new `split` function breaks a string into a collection of its parts, delimited by `, ` or by a custom `separator`.

```markdown
.var {date} {2026-10-24}

.date::split separator:{-}::first
```

> Output: `2026`

#### [New factory functions: `emptycollection` and `emptydictionary`](https://quarkdown.com/wiki/iterable)

The new `emptycollection` and `emptydictionary` functions create an empty collection and an empty dictionary, respectively.

```markdown
.emptycollection::size
```

> Output: `0`

### Changed

#### Pure black text in printed `paperwhite` documents

The `paperwhite` color theme now uses pure black as its main text color in `paged` documents and when printing, for a crisper result on paper. On screen, other document types keep the softer black.

#### Sidebar stays hidden while selecting text

In the HTML view of `plain` and `paged` documents, dragging the mouse to select text across the right edge of the page no longer expands the navigation sidebar.

### Fixed

#### Missing lines at page breaks

In `paged` documents, a page could lose its last lines when either:

-   the last line of a page ended with a word hyphenated by the browser
-   a footnote needed more room at the bottom of its page than Quarkdown had reserved for it

Page breaks no longer split words, footnotes are measured correctly, and long links in footnotes now wrap. 

#### [Custom fonts in slides](https://quarkdown.com/wiki/font-configuration)

In `slides` documents, fonts set via `.font` were ignored when the layout theme defined its own fonts.

#### CSS styles on Android

Injecting `!important` into CSS rules used to raise syntax errors on Android's ICU-based `Pattern`.

Thanks @YoannDev90!

#### Stack traces when the export port is taken

When the port used to serve the document during PDF export was already in use, Quarkdown already moved on to the next free port, but printed a `java.net.BindException` stack trace for every occupied port it went through. The scan is now quiet on `info` and higher log levels.

#### Iterating a dictionary stored in a variable

Fixed an issue that caused a dictionary assigned to a variable, such as `.var {x} {.data::dictionary}`, to be rejected by functions that accept a collection, like `.withindices` or `.foreach`.

## [2.6.4] - 2026-10-09

### Added

#### [SI units in TeX formulas](https://quarkdown.com/wiki/tex-formulae#extensions)

The new built-in `latex-siunitx` library brings the commands of LaTeX's `siunitx` package to TeX formulae.

    .include {latex-siunitx}

    $ \qty{9.81}{\meter\per\second\squared} $

### Changed

#### Faster paged document rendering

Paged documents now render up to 6x faster in the browser, live preview, and PDF export.

#### Avoid breaking page inside table rows

Table rows now avoid page breaks by in paged documents, as long as they fit on one page.

Thanks @Ethereal49!

### Fixed

#### Documents with many block function calls compile in linear time

Tokenization of a block-level function call was optimized to be linear rather than quadratic, and more memory-efficient.

#### Faster loops and custom functions

Loops like `.repeat` and `.foreach`, and custom functions defined via `.function`, run up to four times faster when their body calls other functions.

#### Pre-compiled localization

Every compilation is now a few milliseconds faster, as the built-in stdlib [localization table](https://quarkdown.com/wiki/localization) is no longer processed from scratch each time.

#### [Positional page size](https://quarkdown.com/wiki/page-format)

`.pageformat {A4}` sets the page size again, as it did before page sides and ranges were introduced.

## [2.6.3] - 2026-10-01

### Changed

#### Faster source tokenization

Source tokenization is now implemented via scanner rather than regex, making the first stage of compilation up to 5x faster.

### Fixed

#### `.tablebyrows` accepts dynamically typed rows

Rows generated dynamically, such as the output of `.repeat` stored in a variable, can now be used as table rows. Previously, this failed with a type cast error.

```text
.var {rows}
    .repeat {3}
        index:
        - - Cell .index:A
          - Cell .index:B

.tablebyrows rows:{.rows}
```

#### CommonMark emphasis correctness

`***bold italic** still italic*` now renders correctly.

#### Numbered lists past nine items

A line such as `10. item` now correctly starts a new item.

#### A decorative heading interrupts paragraphs

`#! Heading` now closes the preceding paragraph, like regular headings do.

#### A bare `###` line under a heading is its own heading

A line of hashes with nothing after them used to be absorbed by the heading above it, so it disappeared.

#### A line of tabs separates paragraphs

A line containing only tabs now separates paragraphs, as a line containing only spaces always did.

#### Deeply nested link destinations

Parentheses in a link destination now balance correctly at any depth.

#### Multi-line setext headings keep all their lines

A heading underlined by `===` or `---` that spans several lines used to keep only the last line. The whole text now becomes the heading.

#### Flat stack usage for block tokenization

Tokenization of Markdown paragraphs, lists, list items, blockquotes, tables, code, footnotes, and setext headings no longer grows the recursion stack linearly, optimizing resource usage and preventing crashes on small stacks. 

#### REPL prints to console

Fixed a regression that caused `quarkdown repl` to write to file rather than to stdout. 

#### Preview runs no longer re-scan libraries

Preview sessions no longer look for available libraries on each run, slightly improving performance.

#### PDF export no longer fails when its port is busy

Fixed a regression that caused PDF export to fail instead of moving on to the next free port, if the current one was busy.

## [2.6.2] - 2026-09-22

### Fixed

#### Lines of trailing whitespace no longer produce empty code blocks

A line consisting of 4 or more spaces, immediately after content, is no longer tokenized as an indented code block.

#### Empty code blocks no longer error out on the browser

Empty code blocks used to throw a runtime error, which also caused `paged` documents to break. 

#### [Security][Prevent path traversal (CWE-22)](<https://github.com/iamgio/quarkdown/security/advisories/GHSA-w88j-cr92-phcq>)

> [!NOTE]
> The vulnerability was already unexploitable due to existing Ktor (Quarkdown's server library) security measures, and purely theoretical. This patch prevents any future regressions.

Prevented path traversal vulnerabilities that could allow attackers to access files outside the intended directory from the live preview endpoint (`/live/`).

Thanks to the GitLab Security team for reporting!

## [2.6.1] - 2026-09-18

### Changed

#### Tables split across pages repeat their header row

In `paged` documents, when a table is split across two or more pages, each page now repeats the header row.

#### [Log level via `--log-level`](https://quarkdown.com/wiki/cli-options)

The log level is now set through the new `--log-level` option (`debug`, `info`, `warn`, `error`, or `none`) or the `QD_LOG_LEVEL` environment variable, with the option taking precedence. The old `-Dloglevel` JVM property is no longer read.

```shell
quarkdown --log-level debug c main.qd
```

#### PDF compilation hint in `quarkdown create`

After creating a new project via [`quarkdown create`](https://quarkdown.com/wiki/creating-a-project), the summary now also suggests the command to compile the document to PDF.

#### [dev] Bibliography management delegated to `kotlin-bibliographer`

The _Citation Style Language_ processor, bibliography management and style catalog were extracted and offloaded to the new [`kotlin-bibliographer`](https://github.com/quarkdown-labs/kotlin-bibliographer), Quarkdown's own Kotlin Multiplatform open source library.

### Fixed

#### Very long delimited contents no longer crash the compiler

Fixed an issue that caused very long (multi-KB) delimited content, such as emphasized text or LaTeX formulas, to crash the compiler with a stack overflow.

#### Code blocks near page breaks no longer lose content

In `paged` documents, a code block close to a page break could be rendered only partially, or not at all, because syntax highlighting was applied after page breaks were calculated.

#### Content taller than a page after a heading is no longer cut off

In `paged` documents, a code block or table taller than a full page placed right after a heading was not rendered, leaving a blank page and the heading alone. Such content now starts right below its heading and flows across as many pages as needed.

#### Code blocks split in place across pages

In `paged` documents, a code block that does not fit in the remaining space of a page now starts there and continues on the next page, instead of being pushed to a fresh page.

#### Caption position of elements split across pages

In `paged` documents, the caption of a table or code block split across two or more pages now respects its [position](https://quarkdown.com/wiki/caption-position): a `top` caption stays with the first portion of the element, and a `bottom` caption follows the last one. The caption always shares the page with part of the element's content, and is never left alone on a page.

#### Page size in `slides`

In `slides` documents, the page size set via `.pageformat` now correctly defines the presentation's base resolution.

## [2.6.0] - 2026-09-08

The highlights of this release include significant performance improvements, better portability thanks to reduced binary size and less external dependencies, and enhanced `slides` artifacts.

### Added

#### [New layout theme: `focus`](https://quarkdown.com/wiki/themes)

The new `focus` layout theme is an adaptation of the [Focus Beamer theme](https://www.overleaf.com/latex/templates/focus-a-minimalist-beamer-theme/bytzgdfmdpjq). It’s a simple and clean theme well-suited for slides and articles.

Recommended combination:

```text
.theme {paperwhite} layout:{focus}
```

#### [Code block callouts](https://quarkdown.com/wiki/code#callouts)

The new `callouts` argument of the `.code` function attaches numbered markers to specific lines of a code block, each paired with a description displayed right below the block.

```markdown
.code callouts:{
    - 2: Defines the horizontal coordinate.
    - 5: Takes the two coordinates.
    - 6: Assigns the horizontal coordinate.
}
    .read {point.ts}
```

<img width="660" alt="Callout" src="https://github.com/user-attachments/assets/99521edd-4ef0-4566-b114-3027c4fb5c91" />

#### Slides-tailored project creation

Creating a new `slides` project via `quarkdown create` now generates starter content designed for presentations.

#### [New collection operations: `prepended` and `appended`](https://quarkdown.com/wiki/iterable)

The new `prepended` and `appended` functions add an element at the beginning or end of a collection, respectively,
without affecting the original collection.

```markdown
.var {letters}
    - B
    - C

.foreach {.letters::prepended {A}::appended {D}}
    .1
```

> Output:
>
> ```text
> A
> B
> C
> D
> ```

### Changed

#### PDF export without Node.js [ecosystem breaking change]

Exporting to PDF no longer requires Node.js, npm, and Puppeteer. Quarkdown now communicates directly with a Chromium-family browser, which makes PDF generation significantly faster and simpler to set up.

Package manager installations download a headless Chrome shell automatically. If you installed Quarkdown manually, download it from the [Chrome for Testing](https://googlechromelabs.github.io/chrome-for-testing/) page, or point Quarkdown to an existing Chromium-family installation with the new `--chrome-path` option or the `QD_CHROME_PATH` environment variable.

> Migration note: the `--node-path` and `--npm-path` options, along with the `QD_NPM_PREFIX` and `NODE_PATH` environment variables, are no longer used. `quarkdown doctor env` now reports the browser's status.

#### `slides` break page on H2

Unless overridden via `.autopagebreak`, `slides` documents now automatically break page on every H1 and H2.
This release aims at making H1 the standard for title slides, and H2 for content slides.

#### [`.row` and `.column`](https://quarkdown.com/wiki/stacks) inherit global alignment by default

When `alignment` isn't explicitly set, `.row` and `.column` now inherit the parent's alignment (e.g. `center` in centered slides) instead of defaulting to `start`.

#### Improved `beamer` theme

The `beamer` theme's layout was improved for a more consistent look.

#### Reflectionless function calls

Calling a native function no longer involves JVM reflection, improving performance (the official wiki now compiles 10% faster) on function-heavy documents and opening the door to future optimizations.

#### Optimized locale lookup

Locale resolution from `.doclang` was optimized, via a compile-time-generated and efficiently indexed table. Improvements include faster lookups, true platform independence, reduced memory usage, and smaller binary size.

Breaking change: calling `.doclang` without a parameter now returns the _English_ name of the current locale, rather than its localized name.

### Fixed

#### Wide tables in `docs` documents scroll horizontally

In `docs` documents, a table wider than the content area now scrolls horizontally within its own area.

#### `slides` PDF export improvements

PDF artifacts generated from `slides` documents now feature a more polished layout. 
Blank (headerless) slides are now spaced correctly.

#### Block-aware [`.text`](https://quarkdown.com/wiki/text), `.codespan` and `.whitespace`

The `.text`, `.codespan` and `.whitespace` functions now adapt to where they are called.
This fixes spacing issues when invoked as block-level functions.

#### Layout themes: bold weight and leaner font artifacts

Fixed an issue that caused bold text in `minimal` and `beamer` themes to be browser-synthesized. It is now correctly and consistently rendered.

Additionally, the two themes now ship smaller font artifacts that reduce the size of both the HTML output and the Quarkdown distribution.

#### [Scoped function extensions](https://quarkdown.com/wiki/extending-functions)

Function extensions declared in a nested scope now compose with inherited extensions only within that scope, without leaking into parent or sibling scopes.

#### [Bibliography](https://quarkdown.com/wiki/bibliography): bare DOIs now link to doi.org

A DOI given as a plain identifier now links to its absolute `https://doi.org/` address.

#### [LSP] Fixed incorrect parameter completions inside body arguments

When inside a body argument, the language server doesn't suggest other sibling parameters anymore.

## [2.5.1] - 2026-08-12

### Changed

#### [dev] Embedding-friendly pipeline error handling

The programmatic pipeline entry point `runQuarkdown` no longer terminates the host JVM on pipeline errors, in favor of propagation to the caller.

### Fixed

#### Unbalanced parentheses in links

An inline link `[text](url)` followed immediately by a closing parenthesis no longer swallows the trailing `)`. Plain link destinations now require parentheses to be either backslash-escaped or balanced, matching the CommonMark spec.

#### Deeply nested lists with 4-space indentation

Nested lists that use 4 spaces of indentation at every level now render correctly at three or more levels.

#### Subdocument links missing a trailing slash

Links to subdocuments in HTML output now end with a trailing slash, to minimize 404s on hosts that do not redirect to the trailing-slash form. The `<link rel="canonical">` tag, `sitemap.xml`, and the client-side search index now use the same form too.

#### [lsp] Completion crash on out-of-bounds cursor position

The language server no longer crashes when a completion request arrives with a cursor position outside the document bounds.

## [2.5.0] - 2026-08-04

This release focuses on enhanced built-in LLM friendliness of sites produced by Quarkdown.  
Quarkdown's Wiki, written in Quarkdown, now [scores 94/100 on afdocs](https://buildwithfern.com/agent-score/company/quarkdown-com-wiki) (previously 72/100), granting excellent agent readability with minimal setup.

### Added

#### [Markdown export](https://quarkdown.com/wiki/cli-options)

Quarkdown documents can now be exported to GitHub Flavored Markdown via the new `--render markdown` or `--render gfm` option, producing `.md` files.

```bash
quarkdown c document.qd -r markdown
```

This plays an important role in AEO optimization, as AI agents usually prefer Markdown to HTML. Multi-target compilation allows shipping sites in both formats from the same source.  
See [SEO & AEO optimization](https://quarkdown.com/wiki/seo-aeo-optimization) for more details.

The new `.markdown` function lets you include raw Markdown content when exporting to Markdown.

#### [Built-in llms.txt support](https://quarkdown.com/wiki/seo-aeo-optimization)

`llms.txt` is a Markdown file at the root of a site that curates the most useful entry points for AI agents and LLM-based crawlers, giving them a reliable map of the documentation.

The new `.llmstxt` function generates an `llms.txt` at the site root, listing every subdocument as an absolute link.

#### [Code block primitive](https://quarkdown.com/wiki/primitives)

`.code` is now a [primitive](https://quarkdown.com/wiki/primitives), so it can be intercepted via `.extend {code}` to customize the appearance of every code block in the document.

The following snippet hides line numbers on every JavaScript code block:

```markdown
.extend {code} where:{lang: .lang::equals {javascript}}
    .super linenumbers:{no}
```

#### [Load data from JSON files](https://quarkdown.com/wiki/data-from-json)

The new `.json {path}` function loads a JSON file and returns its content in a shape you can query and iterate.

```markdown
.json {config.json}::get {database}::get {host}
```

```markdown
.foreach {.json {people.json}}
    .1::get {name} is from .1::get {address}::get {country}
```

## [2.4.1] - 2026-07-26

### Added

#### [`em` size units](https://quarkdown.com/wiki/sizes)

Size values now support the font-relative `em` unit, including decimal values such as `0.7em` and `0.15em`.

Thanks @arpitagarwal1301!

### Fixed

#### Inline replacement lambdas accept nested function calls

Node-returning function calls, such as `.text`, can now be used in `.match` and other body lambdas as expected.

```markdown
.match {Quarkdown takes its name from quarks} pattern:{[Qq]uark(down|s)?}
    .1::text color:{purple} decoration:{underline}
```

#### Chained `.extend` composes in declaration order

Multiple extensions on the same function now stack in the correct LIFO declaration order. The following snippet now correctly renders the heading in red, rather than blue:

```markdown
.extend {heading}
    .super foreground:{blue}

.extend {heading}
    .super foreground:{green}

.extend {heading}
    .super foreground:{red}

## Heading
```

#### `.match` in chained extensions sees content correctly

Fixed the ability to chain multiple `.match` calls onto the same content:

```markdown
.extend {paragraph}
    content:
    .super
        .content::match {A}
            .1::text color:{blue}

.extend {paragraph}
    content:
    .super
        .content::match {B}
            .1::text color:{red}
```

#### Fixed empty pages on CSS declarations

Fixed an issue that caused `.css` and `.cssproperties` to produce empty pages in `paged` documents when the declaration was before an H1.

Thanks @arpitagarwal1301!

#### Backslashes allowed in [all-in-one footnotes](https://quarkdown.com/wiki/footnotes)

Escape sequences and any content containing a backslash, such as math expressions, are now recognized inside the `[^label: ...]` form of footnote definitions.

## [2.4.0] - 2026-07-13

Quarkdown 2.4 is one of the most impactful releases in the history of the project, introducing a new system for extending Markdown elements behavior and styling.
You can read in detail about this powerful feature in its [blog post](https://quarkdown.com/blog/quarkdown-2-4).

### Added

#### [Element styling](https://quarkdown.com/wiki/element-styling) (show-rules)

> [!NOTE]
> This feature is experimental.

When `.extend` is applied to a function of the [_Primitives_ module](https://quarkdown.com/docs/quarkdown-stdlib/com.quarkdown.stdlib.module.Primitives/index.html), its new behavior is reflected on its Markdown counterpart. For example, extending the `.heading` function affects the `# Heading` Markdown element.

This is one of the biggest milestones for Quarkdown, on par with Typst's `#show` rules.

```markdown
.extend {heading}
    content:
    .super foreground:{blue}
        *.content*

## A heading <!-- Renders blue and italic -->
```

This release ships with a handful of primitives as an experimental feature: headings, paragraphs, links, figures, images, math, page breaks. The plan is to eventually have every Markdown element type backed by a primitive function.

#### [New primitives: `.paragraph`, `.math`, `.link`](https://quarkdown.com/wiki/primitives)

The new `.paragraph` primitive backs Markdown paragraphs, `.math` backs `$`-delimited math blocks, and `.link` backs Markdown links, enabling extensions via `.extend`.

#### [Full styling options on `.heading`, `.paragraph`, `.math` and `.link`](https://quarkdown.com/wiki/element-styling-properties)

`.container`'s styling options, such as `foreground`, `background`, `border`, `padding`, and `fontsize`, are now available on `.heading`, `.paragraph`, `.math` and `.link` as well. This allows for full customization without needing to wrap the element in a container.

```markdown
.heading {Introduction} depth:{1} background:{blue} radius:{8px}
```

This plays particularly well with the new primitive extension system:

```markdown
.extend {heading}
    content:
    .super background:{red} foreground:{white} padding:{10px}
```

#### [Conditional `.extend`](https://quarkdown.com/wiki/extending-functions)

`.extend`'s new `where` parameter defines a condition to meet. If not met, the behavior falls back to the original function definition.

The following snippet applies a teal background to all headings of depth 1 and 2, while leaving deeper headings unchanged:

```markdown
.extend {heading} where:{depth: .depth::islower than:{3}}
    .super background:{teal}
```

The following snippet adds an icon to all external links:

```markdown
.extend {link} where:{url: .url::startswith {https://quarkdown.com}::not}
    content:
    .super
        .content .icon {box-arrow-up-right}
```

#### [Regex match](https://quarkdown.com/wiki/regex-match)

The new `.match` function finds every substring of inline content that matches a regular expression and replaces each match with the inline content produced by a lambda.

```markdown
.match {Quarkdown takes its name from quarks} pattern:{[Qq]uark(down|s)?}
    **.1**
```

Output:

> **Quarkdown** takes its name from **quarks**

This is particularly useful for element styling:

```markdown
.extend {paragraph}
    content:
    .super
        .content::match {[Qq]uark(down|s)?}
            **.1**

Quarkdown takes its name from quarks
```

### Changed

#### [Inline lambdas without `@lambda`](https://quarkdown.com/wiki/lambda#inline-lambda)

Inline lambdas passed as arguments no longer require the `@lambda` prefix. When the target parameter is a `Lambda`, the argument is parsed as a lambda directly.

```markdown
.num::takeif {x: .x::equals {5}}
```

````markdown
.mydictionary::sorted by:{name value: .value}

```markdown
.extend {heading} where:{depth: .depth::islower than:{3}}
    .super background:{teal}
````

The `@lambda` prefix is still accepted for backward compatibility with older documents.

#### [Body argument binding](https://quarkdown.com/wiki/syntax-of-a-function-call#block-vs-inline-function-calls)

Native functions can now explicitly designate a body parameter. Previously, the body argument of a function call always bound to the last parameter of the function.

Affected functions are `.text` and `.heading`.

This means the following now works as expected:

```markdown
.text size:{large} weight:{bold}
    Inline content
```

Inline binding keeps working as before, so the following is still valid:

```markdown
.text {Inline content} size:{large} weight:{bold}
```

#### Optimized argument binding

Parameter lookup now performs a single pass over the arguments, improving performance.

#### Body arguments for inline function calls

Inline function calls now accept body arguments, just like block-level calls do. 

The following is now valid:

```markdown
.heading depth:{1}
    .text size:{large}
        Content
```

Whereas previously, this was the only valid form:

```markdown
.heading {.text {Content} size:{large}} depth:{1}
```

## [2.3.1] - 2026-06-23

### Added

#### GHCR image

An image for Quarkdown is now available on GitHub Container Registry.

Thanks @dddanielliu!

### Fixed

#### Safer `--clean`

The `--clean` flag now refuses to clean the output directory in case it contains source files or git repos, or if it's the filesystem root or home directory. It also stops if the directory would (recursively) contain the source file passed to the command.

## [2.3.0] - 2026-06-18

### Added

#### [Page background color](https://quarkdown.com/wiki/page-format)

`.pageformat` now accepts a `background` parameter to set the background color of each page:

```markdown
.pageformat background:{orange}
```

In `paged` documents, the background can be scoped to specific pages, as usual:

```markdown
.pageformat pages:{1..3} background:{orange}
```

Thanks @gggeon96!

### Changed

#### [Changed `.extend` behavior](https://quarkdown.com/wiki/extending-functions) (breaking change)

`.extend`, introduced in v2.2.0 as experimental, has undergone a shift in behavior.

`super` now exposes the original function, rather than its precomputed output, and no longer needs to be declared as a parameter.

Because `.super` is the original function itself, it accepts the same arguments: anything you pass overrides the corresponding argument the wrapper was called with, while anything you leave out falls through unchanged. This lets the wrapper invoke the original with adjusted inputs.

```markdown
.function {greet}
    greeting name:
    .greeting, .name!

.extend {greet}
    name greeting:
    .super greeting:{.greeting::uppercase}

.greet {Hello} {world}
```

Output:

```markdown
HELLO, world
```

#### Faster live preview

Live preview now references third-party libraries through symbolic links instead of copying them (although already checksum-optimized). Preview rebuilds are faster and use less disk space, especially in documents that include code blocks, equations, or Mermaid diagrams.

Additionally, the live preview connection between the local server and the browser now runs over Server-Sent Events (SSE) instead of WebSockets.

> [!NOTE]
> If you experience errors after launching live preview for the first time after updating, delete the output directory and run again (or run with `--clean`).

### Fixed

#### [Extra spaces in CJK paragraph soft line breaks](https://quarkdown.com/wiki/localization#cjk-locales)

Soft line breaks within paragraphs (newlines in the source that are not preceded by two or more spaces or a backslash) no longer insert a space when the document language is a CJK locale (Chinese, Japanese, Korean) set via [`.doclang`](https://quarkdown.com/wiki/document-metadata).

For example, with `.doclang {zh}`:

```markdown
这是一个
中文段落
```

is now rendered as `这是一个中文段落` instead of `这是一个 中文段落`.

In all other languages, soft line breaks continue to render as a single space, following the CommonMark specification.

Thanks @CarmJos!

#### Orphan headings at the bottom of a page

In `paged` documents, a heading that would otherwise land as the last line of a page is now pushed to the top of the next page, keeping it close to the content it introduces.

#### `.container`'s `foreground` color not applied to headings

`.container foreground:{color}` now correctly applies to headings.

#### [Security] Native content injection via string manipulation

Fixed an issue that allowed string->string functions to let unsanitized HTML through, even when the `native-content` permission was not granted.

#### `.extend` on functions with injected parameters

The `.extend` function now maps parameters correctly when wrapping native functions that feature `@Injected` parameters, such as document metadata functions. 

#### [LSP] Concurrency issue in document state

Document state and request dispatching now run through thread-safe primitives, ensuring consistent behavior even under heavy load.

## [2.2.0] - 2026-06-03

### Added

#### [Extending functions](https://quarkdown.com/wiki/extending-functions)

The new `.extend` function lets you wrap any previously-declared function, transforming or replacing its output without losing the original definition:

```markdown
.function {greet}
    greeting name:
    .greeting, .name!

.greet {Hello} {world}

.extend {greet}
    super name:
    .if {.name::equals {world}}
        .super::uppercase
    .ifnot {.name::equals {world}}
        .super

.greet {Hello} {world}

.greet {Hey} {everyone}
```

Output:

```markdown
Hello, world!

HELLO, WORLD!

Hey, everyone!
```

The wrapper body receives the result of the original function (conventionally called `super`) as its first parameter, followed by the original function's parameters.

#### [Function overwriting](https://quarkdown.com/wiki/declaring-functions#overwriting-functions)

It is now possible to overwrite any previously-declared function:

```markdown
.uppercase {Quarkdown}
            
.function {uppercase}
    text:
    .text::lowercase
            
.uppercase {Quarkdown}
```

Output:

```markdown
QUARKDOWN

quarkdown
```

This behavior can be turned off with the new [`--forbid-function-overwriting`](https://quarkdown.com/wiki/cli-compiler#function-overwriting) CLI flag, which raises a compilation error instead.

Unlike `.extend`, which wraps the previous function and keeps its output reachable via `super`, this fully replaces the previous definition, so its return value and parameters are no longer accessible.

#### [Custom HTML title](https://quarkdown.com/wiki/html-options#custom-title)

The new `title` parameter of [`.htmloptions`](https://quarkdown.com/wiki/html-options) lets you override the text that appears in the browser tab and in search engine results, independently of the document name:

```markdown
.docname {Quarkdown}
.htmloptions title:{Quarkdown | Markdown with superpowers}
```

The `docs` project creator was also updated to automatically include this attribute on each page as `.docname | My project name`.

#### [File tree explicit directories](https://quarkdown.com/wiki/file-tree)

The `.filetree` block now accepts a trailing slash (`/`) marker so you can explicitly render directories, including empty ones.

For example:

```markdown
.filetree
    - src/
      - main.c
    - target/
    - docs
      - guide.md
    - README.md
```

In this example, `target/` is now rendered as an empty folder, while entries with children still work as directories without needing the slash.

Thanks @CarmJos!

#### [`listfiles` recursive traversal and name filtering](https://quarkdown.com/wiki/listing-files)

The `.listfiles` function now supports two new optional parameters:

-   `recursive:{yes}` to include files from nested subdirectories.
-   `pattern:{regex}` to keep only entries whose file name matches the given regular expression.

This makes it easier to target files in deep folder trees and build pattern-based inclusion flows.

Thanks @CarmJos!

### Changed

#### [Dictionary lookup chaining](https://quarkdown.com/wiki/dictionary) (breaking change)

The `.get` function now takes the dictionary as its first argument, making chained lookups feel natural:

```markdown
.docauthors
  - John
    - country: USA
  - Maria
    - country: Italy

.docauthors::get {John}::get {country}
```

Output:

```markdown
USA
```

Previously, the dictionary had to be passed as a named `from` argument (`.get {John} from:{.docauthors}`). Existing documents using that form will need to switch to the new positional or chained syntax.

#### Unique anchor identifiers for duplicate headings

Two or more headings sharing the same title used to produce the same HTML anchor identifier, making in-document links (such as table of contents entries and cross-references) always navigate to the first match.

Each subsequent occurrence now receives an automatic `-2`, `-3`, ... suffix on its identifier, so links target the intended heading.

For example, the following:

```markdown
# Chapter 1

## Examples

# Chapter 2

## Examples
```

now generates the identifiers `examples` and `examples-2` for the two `Examples` headings, and any link or table of contents entry points to the correct one.

### Fixed

#### Preserve Unicode characters in output names

Output file names now preserve Unicode letters and numbers instead of replacing them with dashes.

For example, this command now keeps the Chinese characters in the file name:

```shell
quarkdown c main.qd --pdf --out-name abc123我爱你
```

The generated PDF file is now `abc123我爱你.pdf`.

Thanks @CarmJos!

#### File tree font size shrinking at nested levels

Entries in a `.filetree` block used to incorrectly get progressively smaller at each level of nesting.

## [2.1.2] - 2026-05-24

### Changed

#### Precompiled templates

Templates, used in `quarkdown create` and live preview, are now precompiled at build time. This results in a smaller distribution size and faster startup times for these features.

### Fixed

#### Preserve rich formatting in iterated lists

The following snippet now correctly preserves formatting when iterating over a Markdown list, rather than treating entries as plain text:

```markdown
.var {mylist}
  - text
  - *italic*
  - **bold**

.row alignment:{spacearound}
    .foreach {.mylist}
        .1
```

#### Fixed live preview sometimes failing on edit

Fixed an issue that caused live preview to crash with an _"Address already in use"_ error on recompile.

#### [theme/paperwhite] Cleaned up border around code snippets in error boxes

Fixed unexpected borders around code snippets in error boxes when using the `paperwhite` color theme.

## [2.1.1] - 2026-05-23

### Fixed

#### Fixed project creator and live preview crashing on bundled Java runtime

Fixed an issue that caused `quarkdown create` and live preview to crash with a template compilation error on distributions that use the bundled Java runtime. 

## [2.1.0] - 2026-05-23

### Added

#### [AI agent skill](https://quarkdown.com/wiki/agent-skill)

Quarkdown now ships with an agent skill, so tools can author `.qd` documents on your behalf.

To install on Claude Code: 

```shell
ln -s "$(quarkdown doctor get agent-skill)" ~/.claude/skills/quarkdown
```

See the [agent skill documentation](https://quarkdown.com/wiki/agent-skill) for more details.

#### [Read environment variables](https://quarkdown.com/wiki/environment)

The new `.env {name}` function reads an environment variable from the host system, returning its value as a string or `none` if unset.

```markdown
The home directory is .env {HOME}::otherwise {unknown}
```

#### [`process` permission](https://quarkdown.com/wiki/cli-compiler#permissions)

A new `process` permission gates access to the host process environment. Reading environment variables requires this permission to be explicitly granted:

```shell
quarkdown c main.qd --allow process
```

#### [`doctor` command](https://quarkdown.com/wiki/cli-doctor)

The new `quarkdown doctor` command group reports information about the current Quarkdown installation:

-   `doctor env` checks the runtime environment for possible issues.

-   `doctor get *` commands are intended for scripting and tooling that need to introspect Quarkdown's environment:

    ```shell
    INSTALL="$(quarkdown doctor get install-dir)"
    ls "$INSTALL/docs"
    ```

### Changed

#### Bundled Java runtime

The Quarkdown distribution now includes a minimal (~50MB) Java runtime, so the CLI runs out of the box without requiring a separate Java installation on your system.

Each release ships a per-platform executable (`linux-x64`, `macos-x64`, `macos-aarch64`, `windows-x64`).

#### Improved function call performance

Function call-heavy documents now compile faster, by extracting metadata once at function load time.

### Fixed

#### PDF size and generation time reduction in `paged` documents

For `paged` documents, PDF generation now produces output that is:

-   up to 90% smaller,
-   generated up to 2x faster.

Thanks @philipredstone!

#### Fixed inline code inside compact footnote definitions

Compact footnotes like ``[^: text with `code`]`` were incorrectly parsed as plain text instead of footnotes. The definition pattern now allows backtick-enclosed spans inside the footnote body.

Thanks @Shreyansh-Kushwaha!

## [2.0.1] - 2026-05-04

### Added

#### [Execution timeout](https://quarkdown.com/wiki/cli-options#other-options)

The new `--timeout` flag sets the maximum time, in seconds, allowed for the entire program execution to complete. Defaults to 30 seconds; `0` disables the timeout.

```shell
quarkdown c main.qd --pdf --timeout 120
```

#### New locales

New locales have been added: Polish, Portuguese, Russian and Ukrainian.

Thanks @emsspree!

### Changed

#### Added link-to-root in new docs projects

When creating a `docs` project, `quarkdown create` now links the top-left title to the root document, for easier navigation back to the home page.

### Fixed

#### Fixed trailing `\` in Quarkdoc multiline signatures

When a function signature in Quarkdoc was long enough to split across multiple lines, the last parameter line incorrectly displayed a trailing `\` before the return type. 

## [2.0.0] - 2026-04-23

### Added

#### [Permission system](https://quarkdown.com/wiki/cli-compiler#permissions)

Quarkdown's permission system controls what a document can access during compilation, for increased safety.
If the compiler attempts an action that requires a permission it doesn't have, an error is raised.

You can grant or revoke permissions with the `--allow` and `--deny` flags:

```shell
quarkdown c main.qd --allow global-read --deny native-content
```

Available permissions: `project-read` (default), `global-read`, `network`, `native-content` (default), `all`. See the wiki page for more details.

#### [Line continuation in function calls](https://quarkdown.com/wiki/syntax-of-a-function-call#line-continuation)

A backslash (`\`) at the end of a line lets you split a function call's arguments across multiple lines.
This improves readability for calls with many parameters:

```markdown
.container alignment:{center} \
           background:{red} \
           padding:{1px}
```

#### [HTML static assets](https://quarkdown.com/wiki/html-static-assets)

A `public/` directory in your project root lets you ship arbitrary files, such as `robots.txt` or `CNAME`, alongside the compiled output. Quarkdown copies the entire contents into the root of the output directory, preserving the original structure, without any processing.

#### [HTML options, sitemap and canonical links](https://quarkdown.com/wiki/html-options)

The new `.htmloptions` function configures HTML-specific generation settings. It accepts a `baseurl` parameter which, when set:

-   Emits a `<link rel="canonical">` tag in each page's `<head>`, pointing to the canonical URL of the root document or subdocument.
-   Generates a `sitemap.xml` with absolute URLs for the root and all subdocuments, enabling search engine discovery.

```markdown
.htmloptions baseurl:{https://quarkdown.com/wiki}
```

#### [Keybindings](https://quarkdown.com/wiki/keybindings)

The new `.keybinding {keys}` function displays a keyboard shortcut as styled key labels.
Modifier keys are platform-aware: on macOS, they automatically display native symbols (e.g. `⌘` instead of `Ctrl`).

```markdown
Press .keybinding {Mod+Shift+K} to delete the line.
```

#### [Linked cross-references for all referenceable types](https://quarkdown.com/wiki/cross-references)

Cross-references (`.ref`) to figures, tables, code blocks, math equations, and custom numbered blocks are now rendered as clickable links that navigate to the referenced element. Previously, only heading references were linked.

#### Root path symbol (`@`) in links and images

When compiling to HTML, the `@` symbol at the start of a URL resolves to the root of the output, where the main HTML file is located. This makes it easy to reference shared assets from any subdocument, particularly useful in combination with the new `public/` directory.

```markdown
[Home](@)

![Logo](@/assets/logo.png)
```

In the previous example, `@/assets/logo.png` resolves to `./assets/logo.png`, which is where `public/assets/logo.png` is copied from the source to the output.

This `@` symbol is internally called _media passthrough prefix_, as it prevents the media storage system from registering the path as a media reference, and instead treats it as a passthrough to be copied verbatim.

#### [`.image` primitive function](https://quarkdown.com/wiki/primitives#images)

The new `.image` function creates images with fine-grained control over their properties, including media storage opt-out. The `mediastorage:{no}` parameter lets an image reference a fixed relative path, useful in combination with the new `public/` directory for shared assets.

```markdown
.image {photo.jpg} label:{A photo} title:{A caption} width:{200px} mediastorage:{no}
```

### Changed

#### Changed default output directory to `./quarkdown-output` (breaking change)

The default output directory (`--out`) was changed from `./output` to `./quarkdown-output` to avoid conflicts and ambiguity. If you were relying on the old default, please update your workflow accordingly or compile with `--out ./output` explicitly.

#### Fully offline HTML output

HTML documents now render entirely offline. Assets such as fonts, opt-in libraries and code highlighting themes, are now bundled in the Quarkdown installation and copied to each generated document. Previously, the output relied on CDNs and Google Fonts, which meant that opening a document without an internet connection could lead to broken styling and missing features.

With this change, output directory size is larger, but it comes with more predictable rendering and significantly faster page loads. First-time compilations may take slightly longer due to the additional copying step, but subsequent compilation times should be unaffected thanks to checksum validation.

As before, opt-in libraries, such as Mermaid and KaTeX, are still only included if used in the document, so they don't affect performance or output size if not needed.

> [!NOTE]
> Due to the excessive file size, Chinese-specific fonts (loaded from `.doclang {zh}`) are still loaded remotely.

> [!NOTE]
> User-picked fonts from Google Fonts are still loaded remotely.

#### Parallel rendering

Rendering now runs in parallel across sibling elements, improving performance on large documents.

#### Static preview output file name (breaking change)

When launching with `--preview` (without `--out-name`), the output directory name no longer matches `.docname`, because its dynamic nature may easily break the preview. Instead, it's now `preview-<mainfile>-<hash>`.  
In order to get the `.docname`-based output name, consider compiling without `--preview`.

#### Lightweight media storage IO

IO over the media storage system is now more lightweight and secure, as media files are now copied by reference rather than by content. Each media export now also comes with a checksum that's validated on subsequent exports to avoid unnecessary copying.

#### Renamed `Injection` stdlib module to `Html`

The `Injection` module, which contains functions related to raw HTML injection, was renamed to `Html`.
This change breaks previous references to the documentation of the module and its functions.

### Fixed

#### Fixed live preview flashing with dark themes

Fixed an issue that caused live preview to display white flashes when using dark color themes, during the crossfade transition.
The transition background now matches the target's background color.

#### Fixed broken wiki links in Quarkdoc

Wiki links at [/docs](https://quarkdown.com/docs) now correctly point to the new wiki.

## [1.15.1] - 2026-03-31

### Changed

#### Subdocument link to nonexistent file now produces a visual error

A subdocument link pointing to a nonexistent file now produces a clear visual error in the output document, rather than silently rendering `[???]`.

#### Reduced code block font size on small screens

Code blocks in `plain` and `docs` documents now use a smaller font size when viewed on small screens, improving readability on mobile devices.

#### Plain documents are start-aligned on small screens

Text alignment in `plain` documents switches from justified to start-aligned on small screens.

#### Reduced caption font size on small screens

Captions for figures and tables in `plain` and `docs` documents now use a smaller font size on small screens.

#### Upgraded to Reveal.js 6

Upgraded Reveal.js, the library powering `slides` documents, to v6.0.0. 
No breaking changes are expected in the rendered output.

### Fixed

#### Split paragraphs in `paged` documents now justify the last line correctly

When a paragraph is auto-split across a page break in a `paged` document, the last line of the first part is now correctly justified, rather than start-aligned.

Thanks @OverSamu!

#### Fixed live preview not updating when an anchor is present

Fixed an issue that caused live preview to skip updates when navigating to an anchor link of the same document, e.g. from the navigation sidebar.

Thanks @OverSamu!

#### Fixed `.filetree`'s 'ellipsis' text color

Ellipsis (`...`) items in file trees now display the correct color.

Thanks @cyphercodes!

#### Fixed captions not following global line spacing

Captions now follow the global configuration for line spacing and letter spacing.

#### Fixed Quarkdoc `Wiki page` broken links if they contain anchors

The `@wiki` documentation tag now correctly preserves `#` anchor separators in wiki URLs.

## [1.15.0] - 2026-03-24

### Added

#### [CSL bibliography styles](https://quarkdown.com/wiki/bibliography) (breaking change)

Quarkdown's internal bibliography management is now powered by [CSL](https://citationstyles.org) (Citation Style Language).

-   A curated selection of citation styles from the [CSL Style Repository](https://github.com/citation-style-language/styles) is now supported. The `style` parameter now accepts a CSL style identifier (e.g. `ieee`, `apa`, `chicago-author-date`, `nature`). The default style is now `ieee`.

    **Breaking change:** `plain` and `ieeetr` styles do not exist anymore, and have been replaced by `ieee`.

-   Along with BibTeX (`.bib`) files, the following file formats are now accepted:
    -   CSL JSON (`.json`)
    -   YAML (`.yaml`/`.yml`)
    -   EndNote (`.enl`)
    -   RIS (`.ris`)

-   Rendered bibliography entries are now localized to the document locale, set via `.doclang`.

#### [Multi-key citations](https://quarkdown.com/wiki/bibliography#citations)

`.cite` now accepts a comma-separated list of keys (e.g. `.cite {einstein, hawking}`) to produce a single combined citation label, whose format depends on the active citation style (e.g. `[1], [2]` for IEEE, `(Einstein, 1905; Hawking, 1988)` for APA).

#### Formatted captions

Captions for all supported elements now accept inline formatting (including inline function calls), rather than plain text. 

```markdown
![Pi](pi.png "The symbol of *pi*, which approximately equals .pi")
```

<img width="500" alt="Formatted caption" src="https://github.com/user-attachments/assets/589241b1-9273-41fa-9ffc-54104671a389" />

#### [Scoped page formatting](https://quarkdown.com/wiki/page-format#scoped-formatting)

`.pageformat` now supports scoping formats to specific pages in `paged` documents via two combinable parameters:

-   `side` (`left` or `right`): restricts formatting to recto or verso pages, enabling mirrored margins and other asymmetric layouts.
-   `pages` (e.g. `2..5`): restricts formatting to an inclusive range of page indices.

```markdown
.pageformat size:{A4}
.pageformat side:{left} margin:{2cm 3cm 2cm 1cm}
.pageformat side:{right} margin:{2cm 1cm 2cm 3cm}
```

```markdown
.pageformat pages:{1..3} borderbottom:{4px}
```

#### New syntax: [Tight function calls](https://quarkdown.com/wiki/syntax-of-a-function-call#tight-function-calls)

Inline function calls can now be wrapped in curly braces to delimit them from surrounding content, without relying on whitespace.

```markdown
abc{.uppercase {def}}ghi
```

#### [`.heading` primitive function](https://quarkdown.com/wiki/headings)

The new `.heading` function creates headings with granular control over their behavior, unlike standard Markdown headings (`#`, `##`, ...).
It allows explicit control over numbering (`numbered`), table of contents indexing (`indexed`), page breaks (`breakpage`), depth, and reference ID (`ref`).

#### [`.pagebreak` primitive function](https://quarkdown.com/wiki/page-break)

The new `.pagebreak` function provides an explicit way to insert a page break as an alternative to the `<<<` syntax.

#### [File tree](https://quarkdown.com/wiki/file-tree)

The new `.filetree` function renders a visual file tree from a Markdown list.

```markdown
.filetree
    - src
      - main.ts
      - ...
    - README.md
```

Bold entries (`**name**`) are highlighted with a distinct background color, useful for drawing attention to specific items.

```markdown
.filetree
    - src
      - **main.ts**
      - utils.ts
    - README.md
```

#### [Better heading configuration for table of contents and bibliography](https://quarkdown.com/wiki/table-of-contents)

Both `.tableofcontents` and `.bibliography` now accept the following optional parameters to control the heading that precedes them:

-   `breakpage`: controls whether the heading triggers an automatic page break.
-   `headingdepth`: the depth of the heading (1-6).
-   `numberheading`: controls whether the heading is numbered in the document hierarchy.
-   `indexheading`: when enabled, the heading is included in the document's own table of contents.

#### [Subscript and superscript text](https://quarkdown.com/wiki/text)

The `.text` function now accepts a `script` parameter with `sub` and `sup` values for subscript and superscript text.

### Changed

#### Removed `includeunnumbered` parameter from `.tableofcontents` (breaking change)

The `includeunnumbered` parameter has been removed, in favor of the more granular heading configuration previously mentioned.
Now all indexable headings are included in the ToC by default, regardless of their numbering.

#### `.container`'s `margin` now suppresses children's margins

When an explicit margin is applied to a `.container`, it now suppresses the margins of its direct children, for a more intuitive and flexible layout configuration.

#### `.fullspan` now relies on `.container`

`.fullspan`, used to create a block spanning over multiple columns in a multi-column layout, is now shorthand for `.container fullspan:{yes}`.

### Fixed

#### Stabilized multi-column layout

The [multi-column layout](https://quarkdown.com/wiki/multi-column-layout) via `.pageformat columns:{N}` is no longer experimental, and now works reliably across all document types.

#### Added call stack limit

Infinite recursion in function calls is now detected and reported as a clear error.

#### Fixed default browser not opening on Linux (Wayland and XDG environments)

On Linux systems where the Java AWT Desktop API does not support the BROWSE action (e.g., Wayland), `--browser default` now falls back to `xdg-open` automatically.
Additionally, `--browser xdg` is now a supported named choice for the `--browser` CLI option.

Thanks @szy1840!

#### Fixed scroll position not fully restored during live preview on long paged documents

When editing long paged documents with live preview, the scroll position could sometimes be restored only partially because of long paged.js load times. The swap now reliably waits for the content to be fully loaded.

#### Fixed Mermaid diagrams preventing page breaks

Fixed an issue that caused Mermaid diagrams in `paged` documents to cause subsequent content to overflow instead of being pushed to the next page.

#### Fixed tree traversal not reaching non-body nodes

Fixed an issue that caused tree traversal-dependent features, such as cross-references, to not work in titles of `.box` and `.collapse`, and in block quote attributions.

#### Improved lexer performance

The lexer has been optimized to reduce regex builds to a minimum, resulting in significantly improved performance for large documents.

## [1.14.1] - 2026-03-06

### Added

#### [Escaped characters in numbering formats](https://quarkdown.com/wiki/numbering)

A backslash (`\`) in a numbering format string now escapes the next character, treating it as a fixed symbol. For example, `\1` produces a literal `1` instead of a decimal counter.

### Fixed

#### Fixed live preview sometimes timing out on Windows

Fixed an IPv6-related issue that caused connections to Quarkdown's server to time out on Windows. _Please also update to the latest version of the VS Code extension to v1.1.2 or later._

#### Fixed block function call incorrectly matching lines with trailing content

Fixed an issue that caused a line like `.sum {1} {2} .sum {3} {4}` to be incorrectly lexed as two block function calls rather than a single paragraph with two inline function calls.

### Changed

#### Improved lexer performance

The lexer no longer restarts its regex search from scratch when a function call advances the scan position, resulting in slightly improved performance, especially for documents with many function calls.

## [1.14.0] - 2026-02-19

This version is the biggest release to date, with a large number of new features and improvements, and a [new official wiki](https://quarkdown.com/wiki), written in Quarkdown, that fully replaces the GitHub wiki for a better experience.

> Going forward, next minor releases will be smaller and more frequent.

### Added

#### [`docs` document type](https://quarkdown.com/wiki/document-types#docs-docs)

`docs` is the fourth document type available in Quarkdown, alongside `plain`, `paged` and `slides`. It is designed for technical documentation, wikis and knowledge bases.

It derives from `plain`, and adds a customizable navigation sidebar, a ToC sidebar, a header, accurate client-side search, and next/previous page navigation buttons.

You can see it in action in the [new official wiki](https://quarkdown.com/wiki)! To get started with a new `docs` document, you can rely on `quarkdown create` as usual.

#### New themes: Galactic (color) and Hyperlegible (layout)

Inspired by Astro, this new theme combination is the one used in the new wiki for improved readability and modern look.

<img width="606" height="350" alt="Galactic+Hyperlegible" src="https://github.com/user-attachments/assets/d8609d22-fb57-4db9-8b4a-98fa28cda421" />

#### [GitHub-style alerts](https://quarkdown.com/wiki/quote-types)

GitHub's alert syntax is now supported, making it easier to migrate from other tools:

```markdown
> [!NOTE]
> This is a note
```

Note that Quarkdown's original syntax is still supported _and recommended_, especially for English documents:

```markdown
> Note: This is a note
```

#### [Subdocument links now allow anchors](https://quarkdown.com/wiki/subdocuments)

Links to Quarkdown subdocuments now support anchors, to link to specific sections:

```markdown
[Page](page.qd#section)
```

#### [Customizable page numbering format](https://quarkdown.com/wiki/page-counter#formatting-the-page-number)

The `.formatpagenumber {format}` function overrides the page numbering format from the current page onward. It accepts the same format specifiers as `.numbering`, and applies to both page counters and table of contents.

```markdown
.pagemargin {topcenter}
    .currentpage

# First page

.formatpagenumber {i}

# Second page

# Third page
```

<img width="550" alt="Page number format example" src="https://raw.githubusercontent.com/iamgio/quarkdown/main/docs/page-counter/format.png" />

Thanks @OverSamu!

#### [Horizontal/vertical gap customization of `.grid`](https://quarkdown.com/wiki/stacks#parameters)

The `.grid` function now accepts `hgap` and `vgap` parameters to customize the horizontal and vertical gaps between grid items. `gap` still works as a shorthand for both.

Thanks @OverSamu!

#### [`none` is now converted to `null`](https://quarkdown.com/wiki/none#passing-none-to-functions)

When invoking a native function from the stdlib, [`none`](https://quarkdown.com/wiki/none) is now supported by nullable parameters, and converted to `null`.

Before:

```markdown
.function {rectangle}
    width height background?:
    .if {.background::isnone}
        .container width:{.width} height:{.height}
    .ifnot {.background::isnone}
        .container width:{.width} height:{.height} background:{.background}
```

After:

```markdown
.function {rectangle}
    width height background?:
    .container width:{.width} height:{.height} background:{.background}
```

#### [Icons](https://quarkdown.com/wiki/icons)

The new `.icon {name}` function relies on [Bootstrap Icons](https://icons.getbootstrap.com/#icons) to display pixel-perfect icons in your documents.

```markdown
Quarkdown is on .icon {github}
```

#### New output target: plain text

Quarkdown can now render to plain text (`.txt`) via `--render plaintext`.

This has no particular use case. It was needed to implement the docs search feature in the first place.

#### Get path to root directory

The new `.pathtoroot {granularity?}` function returns the relative path from the current source file to the parent directory of:

-   the root document, if `granularity` is `project` (default)
-   the subdocument, if `granularity` is `subdocument`

### Changed

#### `.css` doesn't require `!important` anymore

The `.css` function now applies `!important` automatically at the end of each rule.

#### Revised navigation sidebar

The navigation sidebar, visible in `plain` and `paged` documents on web view, is now easier to navigate, with all entries visible at once, and more accessible for screen readers.

<img width="208" height="632" alt="Sidebar" src="https://github.com/user-attachments/assets/54956e66-db34-486f-bb9a-275271ae7a7e" />

Additionally, its generation is now performed at compile time rather than runtime, providing major performance improvements for large documents.

#### Flexible naming strategy for subdocument output files

`--no-subdoc-collisions` was removed in favor of `--subdoc-naming <strategy>`, which is a flexible way to choose how subdocument output files are named:

-   `file-name` (default): each subdocument output file is named after its source file
-   `document-name`: each subdocument output file is named after its `.docname` value
-   `collision-proof`: former `--no-subdoc-collisions`

#### Revamped `create` CLI

The `quarkdown create` command is now more intuitive, for a smoother onboarding experience.

#### Libraries now include content

`.include {library}` now also includes top-level Markdown content from the library, just like `.include {file.qd}` does for regular files.

#### Page content border adjustments

Page content border (`.pageformat bordercolor`) is now supported in `plain` documents, and refined for `slides` documents, especially in PDF output.

#### Improved code diff styling

Code blocks using the `diff` language now have improved and clearer styling for added and removed lines.

### Fixed

#### Major improvements to live preview

Live preview has undergone major performance improvements and increased reliability, especially in combination with the new VS Code extension update.

Live reloading not being performed when editing subdocuments has also been fixed.

#### Fixed subdocument resolution from included files

Linking to subdocuments from files included via `.include` from a different directory now correctly resolves the subdocument path.

#### Fixed unresolved reference of local variables in body arguments

The following snippet used to cause an unresolved reference error for `y`:

```markdown
.function {a}
    x:
    .x

.function {b}
    y:
    .a
        .y

.b {hello}
```

#### Fixed paragraph spacing with floating element

Fixed an issue that caused no spacing to be present between two paragraphs if a floating element was in-between, via `.float`.

#### Fixed ToC with no level 1 headings

Table of contents are no longer empty if no level 1 headings are present, or if all are decorative.

#### Fixed line spacing in table cells

Table cells now correctly apply the same line spacing as paragraphs and lists.

[Unreleased]: https://github.com/iamgio/quarkdown/compare/v2.8.0...HEAD

[2.8.0]: https://github.com/iamgio/quarkdown/compare/v2.7.0...v2.8.0

[2.7.0]: https://github.com/iamgio/quarkdown/compare/v2.6.4...v2.7.0

[2.6.4]: https://github.com/iamgio/quarkdown/compare/v2.6.3...v2.6.4

[2.6.3]: https://github.com/iamgio/quarkdown/compare/v2.6.2...v2.6.3

[2.6.2]: https://github.com/iamgio/quarkdown/compare/v2.6.1...v2.6.2

[2.6.1]: https://github.com/iamgio/quarkdown/compare/v2.6.0...v2.6.1

[2.6.0]: https://github.com/iamgio/quarkdown/compare/v2.5.1...v2.6.0

[2.5.1]: https://github.com/iamgio/quarkdown/compare/v2.5.0...v2.5.1

[2.5.0]: https://github.com/iamgio/quarkdown/compare/v2.4.1...v2.5.0

[2.4.1]: https://github.com/iamgio/quarkdown/compare/v2.4.0...v2.4.1

[2.4.0]: https://github.com/iamgio/quarkdown/compare/v2.3.1...v2.4.0

[2.3.1]: https://github.com/iamgio/quarkdown/compare/v2.3.0...v2.3.1

[2.3.0]: https://github.com/iamgio/quarkdown/compare/v2.2.0...v2.3.0

[2.2.0]: https://github.com/iamgio/quarkdown/compare/v2.1.2...v2.2.0

[2.1.2]: https://github.com/iamgio/quarkdown/compare/v2.1.1...v2.1.2

[2.1.1]: https://github.com/iamgio/quarkdown/compare/v2.1.0...v2.1.1

[2.1.0]: https://github.com/iamgio/quarkdown/compare/v2.0.1...v2.1.0

[2.0.1]: https://github.com/iamgio/quarkdown/compare/v2.0.0...v2.0.1

[2.0.0]: https://github.com/iamgio/quarkdown/compare/v1.15.1...v2.0.0

[1.15.1]: https://github.com/iamgio/quarkdown/compare/v1.15.0...v1.15.1

[1.15.0]: https://github.com/iamgio/quarkdown/compare/v1.14.1...v1.15.0

[1.14.1]: https://github.com/iamgio/quarkdown/compare/v1.14.0...v1.14.1

[1.14.0]: https://github.com/iamgio/quarkdown/compare/36ef163d22c13e51edfca12739b99aa6aa1368b4...v1.14.0
