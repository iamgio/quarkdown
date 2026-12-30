import {PageMarginsDocumentHandler} from "./page-margins-document-handler";

/**
 * Page margins handler for paged documents, which slots page margin content into each `<paged-page>`.
 *
 * `<paged-page>` renders named slots for the margin box names listed in its `margin-boxes` attribute
 * (e.g., `top-center`, `bottom-center`). Each active initializer is slotted into the matching
 * margin box as a light-DOM child so post-rendering handlers (page numbers, persistent headings)
 * can query it directly on the page element.
 */
export class PageMarginsPaged extends PageMarginsDocumentHandler {
    /**
     * Hides initializers without `display: none`, because paged.js 1.0's fragmentation engine
     * omits `display: none` elements from fragments, which would lose track of which page
     * each initializer was declared on.
     */
    async onPreRendering() {
        document.body.querySelectorAll<HTMLElement>('.page-margin-content').forEach(initializer => {
            initializer.setAttribute('data-hidden', 'true');
            initializer.style.position = 'absolute';
            initializer.style.width = '0';
            initializer.style.height = '0';
            initializer.style.overflow = 'hidden';
            initializer.style.margin = '0';
            initializer.style.padding = '0';
            initializer.style.border = '0';
            initializer.style.visibility = 'hidden';
        });
    }

    apply(initializer: HTMLElement, page: HTMLElement, marginPositionName: string): void {
        const existingBoxes = new Set(
            (page.getAttribute('margin-boxes') ?? '')
                .split(/\s+/)
                .filter(Boolean),
        );
        if (!existingBoxes.has(marginPositionName)) {
            existingBoxes.add(marginPositionName);
            page.setAttribute('margin-boxes', Array.from(existingBoxes).join(' '));
        }

        let container = page.querySelector<HTMLElement>(`:scope > [slot="${marginPositionName}"]`);
        if (!container) {
            container = document.createElement('div');
            container.setAttribute('slot', marginPositionName);
            page.appendChild(container);
        }

        container.className = 'paged-margin-content';
        this.pushMarginClassList(container, initializer, marginPositionName);
        container.innerHTML = initializer.innerHTML;
    }
}
