import type {AfterMeasureInput, LayoutNodeInput, NodeLayoutResult} from "pagedjs";

interface NewlineDeficit {
    prev: number;
    next: number;
}

/**
 * Pagination handler that accounts for the true height of multi-line KaTeX display formulas.
 *
 * KaTeX lays out multi-line display formulas as runs of `inline-block` `.katex-base` spans
 * separated by `display: block` `.katex-newline` spans inside `.katex-html`.
 * paged.js 1.0's `AnonymousBlockNode` measures each inline run via `Range.getBoundingClientRect()`,
 * which returns the nominal line-box height rather than the taller rendered height of
 * `.katex-base` spans containing tall operators (e.g. `\sum`, `\frac`).
 *
 * During `afterMeasure`, this handler computes each line's height deficit relative to the
 * nominal line height and records the surrounding lines' deficits on each `.katex-newline`.
 * During `layoutNode`, each `.katex-newline` reserves the next line's deficit (and, when it is
 * the first newline on a page, also the first line's deficit) so pagination breaks multi-line
 * formulas across pages without overflowing.
 */
export class KaTeXLineHeights {
    private readonly newlineDeficits = new WeakMap<Element, NewlineDeficit>();
    private readonly nominalLineHeights = new WeakMap<Element, number>();

    afterMeasure({root}: AfterMeasureInput): void {
        root.querySelectorAll('.katex-html').forEach(html => {
            if (!html.querySelector(':scope > .katex-newline')) return;

            const lineHeight = parseFloat(getComputedStyle(html).lineHeight) || 0;
            const lines: Element[][] = [[]];
            const newlines: Element[] = [];
            for (const child of Array.from(html.children)) {
                if (child.classList.contains('katex-newline')) {
                    newlines.push(child);
                    lines.push([]);
                } else {
                    lines[lines.length - 1].push(child);
                }
            }

            const deficits = lines.map(line => measureLineDeficit(line, lineHeight));
            newlines.forEach((newline, i) => {
                const prev = deficits[i] ?? 0;
                const next = deficits[i + 1] ?? 0;
                if (prev > 0 || next > 0) {
                    this.newlineDeficits.set(newline, {prev, next});
                    this.nominalLineHeights.set(newline, lineHeight);
                }
            });
        });
    }

    layoutNode({node, constraintSpace, layout}: LayoutNodeInput): NodeLayoutResult | void {
        const element = node.element;
        if (!element || !element.classList.contains('katex-newline')) return;

        const deficits = this.newlineDeficits.get(element);
        if (!deficits) return;

        const lineHeight = this.nominalLineHeights.get(element) ?? 0;
        const offset = constraintSpace.blockOffsetInFragmentainer ?? Infinity;
        // When this newline is immediately after the first line on a page, that first line's
        // deficit was not reserved by any preceding newline on this page, so include it here.
        const isFirstNewlineOnPage = offset <= lineHeight * 2.5;
        const extra = deficits.next + (isFirstNewlineOnPage ? deficits.prev : 0);
        if (extra <= 0) return;

        const result = layout();
        if (result.fragment) {
            result.fragment.blockSize += extra;
            result.fragment.isBlockSizeSet = true;
        }
        return result;
    }
}

function measureLineDeficit(lineElements: Element[], lineHeight: number): number {
    if (lineElements.length === 0) return 0;

    let top = Infinity;
    let bottom = -Infinity;
    for (const el of lineElements) {
        const rect = el.getBoundingClientRect();
        if (rect.height > 0) {
            if (rect.top < top) top = rect.top;
            if (rect.bottom > bottom) bottom = rect.bottom;
        }
    }
    if (bottom <= top) return 0;

    return Math.max(0, (bottom - top) - lineHeight);
}
