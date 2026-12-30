import {DocumentHandler} from "../document-handler";
import {postRenderingExecutionQueue, preRenderingExecutionQueue} from "../../queue/execution-queues";
import {Sidebar} from "../handlers/sidebar";
import {PageMarginsPaged} from "../handlers/page-margins/page-margins-paged";
import {FootnotesPaged} from "../handlers/footnotes/footnotes-paged";
import {SplitTablesPaged} from "../handlers/paged/split-tables-paged";
import {SplitFiguresPaged} from "../handlers/paged/split-figures-paged";
import {HeadingBreaksPaged} from "../handlers/paged/heading-breaks-paged";
import {FirstInPagePaged} from "../handlers/paged/first-in-page-paged";
import {PageNumbers} from "../handlers/page-numbers";
import {PagedLikeQuarkdownDocument} from "../paged-like-quarkdown-document";
import {ShowOnReady} from "../handlers/show-on-ready";
import {PersistentHeadings} from "../handlers/persistent-headings";
import {DetachedFootnotes} from "../handlers/footnotes/detached-footnotes";
import {PlaceFootnotes} from "../handlers/paged/node/place-footnotes";
import {KaTeXLineHeights} from "../handlers/paged/katex-line-heights";

declare const Paged: typeof import("pagedjs"); // global Paged at runtime

/**
 * Paged document implementation for paged.js media.
 */
export class PagedDocument implements PagedLikeQuarkdownDocument {
    /** Footnote definitions taken out of the content flow, placed into pages during pagination. */
    private readonly footnotes = new DetachedFootnotes();

    /**
     * @returns The parent page content area of the given element.
     */
    getParentViewport(element: Element): HTMLElement | undefined {
        return element.closest<HTMLElement>('fragment-container') || undefined;
    }

    getPages(): HTMLElement[] {
        return Array.from(document.querySelectorAll<HTMLElement>('paged-page'));
    }

    getPage(element: HTMLElement): HTMLElement | undefined {
        return element.closest<HTMLElement>('paged-page') || undefined;
    }

    getPageNumber(page: HTMLElement): number {
        const index = page.getAttribute('index');
        return index !== null ? parseInt(index, 10) + 1 : 0;
    }

    getDisplayPageNumber(page: HTMLElement): string {
        return page.dataset.displayPageNumber ?? this.getPageNumber(page).toString();
    }

    setDisplayPageNumber(page: HTMLElement, pageNumber: string) {
        page.setAttribute("data-display-page-number", pageNumber);
    }

    getPageType(page: HTMLElement): "left" | "right" {
        return page.hasAttribute("recto") ? "right" : "left";
    }

    /**
     * Sets up pre-rendering to execute when DOM content is loaded,
     * and registers the paged.js handlers that take part in pagination.
     */
    setupPreRenderingHook() {
        document.addEventListener("DOMContentLoaded", async () => await preRenderingExecutionQueue.execute());

        const placeFootnotes = new PlaceFootnotes(this.footnotes);
        class FootnotePlacementHandler extends Paged.Handler {
            afterLayout(input: import("pagedjs").AfterLayoutInput) {
                return placeFootnotes.afterLayout(input);
            }

            renderFragment(input: import("pagedjs").RenderFragmentInput) {
                placeFootnotes.renderFragment(input);
            }

            destroy() {
                placeFootnotes.destroy();
            }
        }

        const katexLineHeights = new KaTeXLineHeights();
        class KaTeXLineHeightsHandler extends Paged.Handler {
            afterMeasure(input: import("pagedjs").AfterMeasureInput) {
                katexLineHeights.afterMeasure(input);
            }

            layoutNode(input: import("pagedjs").LayoutNodeInput) {
                return katexLineHeights.layoutNode(input);
            }
        }

        Paged.registerHandlers(FootnotePlacementHandler, KaTeXLineHeightsHandler);
    }

    /** Sets up post-rendering to execute when paged.js is ready. */
    setupPostRenderingHook(): void {
        class PagedAfterReadyHandler extends Paged.Handler {
            async afterPreview() {
                await postRenderingExecutionQueue.execute();
            }
        }

        Paged.registerHandlers(PagedAfterReadyHandler);
    }

    /**
     * Initializes paged.js rendering.
     */
    initializeRendering(): void {
        const previewer = (window as any).PagedPolyfill;
        if (!previewer) return;

        previewer.preview().then();
    }

    getHandlers(): DocumentHandler[] {
        return [
            new Sidebar(this),
            new ShowOnReady(this),
            new HeadingBreaksPaged(this),
            new FirstInPagePaged(this),
            new SplitTablesPaged(this),
            new SplitFiguresPaged(this),
            new PageMarginsPaged(this),
            new PageNumbers(this),
            new PersistentHeadings(this),
            new FootnotesPaged(this, this.footnotes),
        ];
    }
}
