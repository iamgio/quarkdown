import {DocumentHandler} from "../../document-handler";

const SPLIT_ID_ATTRIBUTE = 'data-qd-split-id';

/**
 * Represents a pair of elements where one was split from the other due to page breaks.
 */
export interface SplitElement<T extends HTMLElement = HTMLElement> {
    /** The original element that was split */
    from: T;
    /** The new element created from the split */
    split: T;
}

/**
 * Base document handler for elements that have been split across page breaks in paged media.
 *
 * Before pagination, matching elements are stamped with a unique `data-qd-split-id` attribute,
 * which paged.js clones onto every split fragment. After rendering, continuations marked with
 * `data-split-from` are paired with their original element by that id, and subclasses apply
 * element-specific adjustments.
 *
 * @template T - The type of element this handler adjusts
 */
export abstract class SplitElementsPaged<T extends HTMLElement = HTMLElement> extends DocumentHandler {
    /**
     * CSS selector matching the kind of element this handler adjusts (e.g. `figure`, `table`).
     */
    protected abstract readonly selector: string;

    /**
     * Applies element-specific adjustments to the given split element pairs.
     *
     * @param splitElements Array of split element pairs, each containing the original element and its split counterpart
     */
    protected abstract adjust(splitElements: SplitElement<T>[]): void;

    async onPreRendering() {
        document.querySelectorAll<T>(this.selector).forEach((element, index) => {
            if (!element.hasAttribute(SPLIT_ID_ATTRIBUTE)) {
                element.setAttribute(SPLIT_ID_ATTRIBUTE, `${this.selector}-${index}`);
            }
        });
    }

    /**
     * Identifies and returns all elements matching [selector] that were split due to page breaks.
     *
     * @returns An array of split element pairs, each containing the original element and its split counterpart
     */
    private getSplitElements(): SplitElement<T>[] {
        const splitElements: SplitElement<T>[] = [];
        const originals = new Map<string, T>();

        document.querySelectorAll<T>(`${this.selector}[${SPLIT_ID_ATTRIBUTE}]`).forEach(element => {
            const id = element.getAttribute(SPLIT_ID_ATTRIBUTE)!;
            if (!element.hasAttribute('data-split-from')) {
                originals.set(id, element);
            } else {
                const from = originals.get(id);
                if (from) {
                    splitElements.push({from, split: element});
                }
            }
        });

        return splitElements;
    }

    /**
     * Executes the split element adjustments after document rendering is complete,
     * once page breaks have been determined.
     */
    async onPostRendering() {
        this.adjust(this.getSplitElements());
    }
}
