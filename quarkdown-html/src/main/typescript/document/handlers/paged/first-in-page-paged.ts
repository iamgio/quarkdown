import {DocumentHandler} from "../../document-handler";
import {PagedLikeQuarkdownDocument} from "../../paged-like-quarkdown-document";

const FIRST_IN_PAGE_ATTRIBUTE = 'data-first-in-page';

/**
 * Document handler that marks the first visible element of each page with `data-first-in-page`
 * so CSS can reset its top margin without relying on `:first-child` (which paged.js 1.0's
 * style resolver rewrites to zero-specificity `:where([data-ref~="..."])` against the source DOM).
 *
 * Pre-rendering marks the document's first visible child and forced page-break targets so
 * measurement sees the zeroed top margin during pagination; post-rendering marks any element
 * that landed first on a page due to natural overflow.
 */
export class FirstInPagePaged extends DocumentHandler<PagedLikeQuarkdownDocument<any>> {
    async onPreRendering() {
        const wrapper = document.querySelector('.paged-content-wrapper');
        if (!wrapper) return;

        const children = Array.from(wrapper.children).filter(el => !el.hasAttribute('data-hidden'));
        if (children.length > 0) {
            children[0].setAttribute(FIRST_IN_PAGE_ATTRIBUTE, '');
        }

        children.forEach((child, index) => {
            if (!child.classList.contains('page-break')) return;
            const isEmptyMarker = child.tagName === 'DIV' && child.childNodes.length === 0;
            const target = isEmptyMarker ? children[index + 1] : child;
            target?.setAttribute(FIRST_IN_PAGE_ATTRIBUTE, '');
        });
    }

    async onPostRendering() {
        this.quarkdownDocument.getPages().forEach(page => {
            const wrapper = page.querySelector('.paged-content-wrapper');
            if (!wrapper) return;
            const firstVisible = Array.from(wrapper.children).find(el => !el.hasAttribute('data-hidden'));
            firstVisible?.setAttribute(FIRST_IN_PAGE_ATTRIBUTE, '');
        });
    }
}
