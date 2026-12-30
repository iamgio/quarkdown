import type {AfterLayoutInput, BreakToken, Fragment, FragmentLayoutResult, RenderFragmentInput} from "pagedjs";
import {DetachedFootnotes, FOOTNOTE_ANCHOR_ATTRIBUTE} from "../../footnotes/detached-footnotes";
import {getOrCreateFootnoteRule} from "../../../../footnotes/footnote-dom";

const ANCHOR_SELECTOR = `.footnote-reference[${FOOTNOTE_ANCHOR_ATTRIBUTE}]`;

/** Fraction of the page area a footnote area may take at most, so that a huge footnote cannot starve the page of content. */
const MAX_AREA_RATIO = 0.5;

/** Gap between the main page content and the footnote area. */
const FOOTNOTE_AREA_GAP_PX = 8;

/** Data passed from `afterLayout` to `renderFragment` for a page that holds footnotes. */
export interface FootnotePlacementData {
    definitions: HTMLElement[];
    reservedHeight: number;
}

/**
 * Pagination handler that reserves space at the bottom of each page for the footnotes
 * referenced on that page, and renders their definitions into a `.footnote-area` at the
 * bottom of the `<fragment-container>`.
 *
 * When a page's `afterLayout` returns a changed `reserved.blockEnd`, paged.js 1.0's
 * fragmentation engine automatically retries that page with the reduced block size.
 * If retrying pushes a reference to the next page, the next `afterLayout` recalculates
 * the reservation for only the references that remain.
 */
export class PlaceFootnotes {
    private measurer: HTMLElement | null = null;

    constructor(private readonly footnotes: DetachedFootnotes) {}

    afterLayout({fragment, breakToken, constraintSpace}: AfterLayoutInput): FragmentLayoutResult | null {
        const anchors = collectAnchors(fragment, breakToken);
        if (anchors.length === 0) return null;

        const definitions = uniqueDefinitions(anchors, this.footnotes);
        if (definitions.length === 0) return null;

        const measured = this.measureHeight(definitions, constraintSpace.availableInlineSize);
        const maxHeight = constraintSpace.fragmentainerBlockSize * MAX_AREA_RATIO;
        const reservedHeight = Math.min(measured + FOOTNOTE_AREA_GAP_PX, maxHeight);

        return {
            reserved: {blockEnd: reservedHeight},
            data: {definitions, reservedHeight} satisfies FootnotePlacementData,
        };
    }

    renderFragment({element, data}: RenderFragmentInput): void {
        const placement = data as FootnotePlacementData | undefined;
        if (!placement || placement.definitions.length === 0) return;

        const area = document.createElement('div');
        area.className = 'footnote-area';
        area.style.maxHeight = `${placement.reservedHeight}px`;

        getOrCreateFootnoteRule(area);
        placement.definitions.forEach(definition => area.appendChild(definition));

        element.style.setProperty('--qd-footnotes-height', `${placement.reservedHeight}px`);
        element.appendChild(area);
    }

    destroy(): void {
        this.measurer?.remove();
        this.measurer = null;
    }

    private measureHeight(definitions: HTMLElement[], inlineSize: number): number {
        const measurer = this.getOrCreateMeasurer();
        measurer.style.width = `${inlineSize}px`;
        measurer.replaceChildren();

        const area = document.createElement('div');
        area.className = 'footnote-area footnote-area-measurer';
        getOrCreateFootnoteRule(area);
        definitions.forEach(definition => area.appendChild(definition.cloneNode(true)));
        measurer.appendChild(area);

        const styles = getComputedStyle(area);
        const margins = (parseFloat(styles.marginTop) || 0) + (parseFloat(styles.marginBottom) || 0);
        const height = Math.ceil(area.getBoundingClientRect().height + margins);
        measurer.replaceChildren();
        return height;
    }

    private getOrCreateMeasurer(): HTMLElement {
        if (this.measurer && this.measurer.isConnected) return this.measurer;
        const el = document.createElement('div');
        el.setAttribute('aria-hidden', 'true');
        el.style.position = 'fixed';
        el.style.visibility = 'hidden';
        el.style.pointerEvents = 'none';
        el.style.top = '-99999px';
        el.style.left = '0';
        el.style.boxSizing = 'border-box';
        document.body.appendChild(el);
        this.measurer = el;
        return el;
    }
}

/**
 * Walks a laid-out {@link Fragment} tree and collects every footnote anchor element
 * that landed on this fragmentainer, in document order.
 */
export function collectAnchors(fragment: Fragment, inputBreakToken: BreakToken | null): Element[] {
    const anchors: Element[] = [];
    walkFragment(fragment, inputBreakToken, anchors);
    return anchors;
}

function walkFragment(fragment: Fragment, inputBreakToken: BreakToken | null, out: Element[]): void {
    const node = fragment.node;
    if (node?.isInlineNode) {
        for (const {element, isAtomic} of fragment.inlineElements(inputBreakToken)) {
            if (element.matches(ANCHOR_SELECTOR)) {
                out.push(element);
            } else if (isAtomic) {
                element.querySelectorAll(ANCHOR_SELECTOR).forEach(match => out.push(match));
            }
        }
        return;
    }

    if (fragment.childFragments.length > 0) {
        const childTokens = inputBreakToken?.childBreakTokens ?? [];
        for (const child of fragment.childFragments) {
            const childToken = child.node ? childTokens.find(t => t.node === child.node) ?? null : null;
            walkFragment(child, childToken, out);
        }
        return;
    }

    const element = node?.element;
    if (element) {
        if (element.matches(ANCHOR_SELECTOR)) {
            out.push(element);
        } else {
            element.querySelectorAll(ANCHOR_SELECTOR).forEach(match => out.push(match));
        }
    }
}

function uniqueDefinitions(anchors: Element[], footnotes: DetachedFootnotes): HTMLElement[] {
    const seen = new Set<HTMLElement>();
    const result: HTMLElement[] = [];
    for (const anchor of anchors) {
        const definition = footnotes.definitionOf(anchor);
        if (definition && !seen.has(definition)) {
            seen.add(definition);
            result.push(definition);
        }
    }
    return result;
}
