import {DocumentHandler} from "../../document-handler";
import {createSearch, DocumentSearch, DocumentSearchResult} from "../../../search/search";
import {expandResult} from "../../../search/search-result-expander";
import {renderResultItems} from "../../../search/search-result-renderer";
import {getMetaContent, getRootPath} from "../../../util/meta";

const SEARCH_TRIGGER_ID = "search-trigger";
const SEARCH_DIALOG_ID = "search-dialog";
const SEARCH_INPUT_ID = "search-input";
const SEARCH_CLEAR_ID = "search-clear";
const SEARCH_CLOSE_ID = "search-close";
const SEARCH_RESULTS_ID = "search-results";
const SEARCH_EMPTY_ID = "search-empty";
const SEARCH_INDEX_META_NAME = "quarkdown:search-index";

const DEBOUNCE_MS = 120;
const MAX_RESULTS = 10;

/**
 * Document handler that powers the Starlight-style `<dialog>` search command palette
 * for documentation sites: trigger open/close, debounced search, empty state,
 * clear control, and full keyboard navigation.
 */
export class SearchField extends DocumentHandler {
    private search: DocumentSearch | null = null;
    private trigger: HTMLElement | null = null;
    private dialog: HTMLDialogElement | null = null;
    private input: HTMLInputElement | null = null;
    private clearButton: HTMLButtonElement | null = null;
    private closeButton: HTMLButtonElement | null = null;
    private resultsContainer: HTMLElement | null = null;
    private emptyState: HTMLElement | null = null;
    private debounceTimeout: ReturnType<typeof setTimeout> | null = null;
    private selectedIndex = -1;

    async onPostRendering() {
        this.input = document.getElementById(SEARCH_INPUT_ID) as HTMLInputElement | null;
        if (!this.input) return;

        this.trigger = document.getElementById(SEARCH_TRIGGER_ID);
        this.dialog = document.getElementById(SEARCH_DIALOG_ID) as HTMLDialogElement | null;
        this.clearButton = document.getElementById(SEARCH_CLEAR_ID) as HTMLButtonElement | null;
        this.closeButton = document.getElementById(SEARCH_CLOSE_ID) as HTMLButtonElement | null;
        this.resultsContainer = document.getElementById(SEARCH_RESULTS_ID);
        this.emptyState = document.getElementById(SEARCH_EMPTY_ID);

        this.bindEvents();

        const indexPath = getMetaContent(SEARCH_INDEX_META_NAME);
        if (indexPath) {
            await this.initializeSearch(indexPath);
        }
    }

    private async initializeSearch(indexPath: string): Promise<void> {
        try {
            const response = await fetch(indexPath);
            if (!response.ok) return;

            const index = await response.json();
            this.search = createSearch(index, {maxResults: MAX_RESULTS});

            if (this.input?.value.trim()) {
                this.performSearch();
            }
        } catch {
            // Gracefully degrade when search index cannot be fetched (e.g. file:// preview).
        }
    }

    private bindEvents(): void {
        this.trigger?.addEventListener("click", () => this.openDialog());
        this.closeButton?.addEventListener("click", () => this.closeDialog());
        this.clearButton?.addEventListener("click", () => this.clearQuery());

        // Clicking on the backdrop (outside the dialog content box) closes the palette.
        this.dialog?.addEventListener("click", (event) => {
            if (event.target === this.dialog) {
                this.closeDialog();
            }
        });

        this.dialog?.addEventListener("close", () => {
            this.input?.setAttribute("aria-expanded", "false");
            this.input?.removeAttribute("aria-activedescendant");
        });

        this.input!.addEventListener("focus", () => {
            if (this.dialog?.open) {
                this.syncComboboxAria();
            }
        });
        this.input!.addEventListener("input", () => this.onInputChange());
        this.input!.addEventListener("keydown", (event) => this.onKeyDown(event));

        // Close dialog when selecting a result (important for same-page #anchor links).
        this.resultsContainer?.addEventListener("click", (event) => {
            if ((event.target as Element | null)?.closest(".search-result")) {
                this.closeDialog();
            }
        });
    }

    private openDialog(): void {
        if (this.dialog && typeof this.dialog.showModal === "function" && !this.dialog.open) {
            this.dialog.showModal();
        }
        this.syncComboboxAria();
        this.input!.focus();
        this.input!.select();
    }

    private syncComboboxAria(): void {
        const hasVisibleResults = Boolean(this.resultsContainer && !this.resultsContainer.hidden);
        this.input?.setAttribute("aria-expanded", String(hasVisibleResults));

        if (hasVisibleResults && this.selectedIndex >= 0) {
            const selected = this.resultsContainer?.querySelectorAll<HTMLElement>(".search-result")[this.selectedIndex];
            if (selected?.id) {
                this.input?.setAttribute("aria-activedescendant", selected.id);
                return;
            }
        }
        this.input?.removeAttribute("aria-activedescendant");
    }

    private closeDialog(): void {
        if (this.dialog?.open) {
            this.dialog.close();
        }
    }

    private clearQuery(): void {
        this.input!.value = "";
        this.syncClearButton();
        this.hideResults();
        this.input!.focus();
    }

    private syncClearButton(): void {
        if (!this.clearButton) return;
        this.clearButton.hidden = this.input!.value.length === 0;
    }

    private onInputChange(): void {
        this.syncClearButton();
        if (this.debounceTimeout) clearTimeout(this.debounceTimeout);
        this.debounceTimeout = setTimeout(() => this.performSearch(), DEBOUNCE_MS);
    }

    private performSearch(): void {
        const query = this.input!.value.trim();
        if (!query) {
            this.hideResults();
            return;
        }

        if (!this.search) {
            this.showEmptyState("Search index is unavailable in this preview.");
            return;
        }

        const results = this.search.search(query);
        this.renderResults(results, query);
    }

    private renderResults(results: DocumentSearchResult[], query: string): void {
        if (results.length === 0) {
            this.hideResultList();
            this.showEmptyState(`No results for “${query}”`);
            return;
        }

        const displayItems = results
            .flatMap((result) => expandResult(result))
            .map((item) => ({...item, url: this.resolveUrl(item.url)}));

        this.hideEmptyState();
        this.selectedIndex = -1;
        if (this.resultsContainer) {
            this.resultsContainer.innerHTML = renderResultItems(displayItems);
            this.resultsContainer.hidden = false;
            this.input!.setAttribute("aria-expanded", "true");

            const items = this.resultsContainer.querySelectorAll<HTMLElement>(".search-result");
            if (items.length > 0) {
                this.selectItem(items, 0);
            }
        }
    }

    private resolveUrl(url: string): string {
        if (!url.startsWith("/")) return url;
        return getRootPath() + url;
    }

    private onKeyDown(event: KeyboardEvent): void {
        if (event.key === "Escape") {
            event.preventDefault();
            this.closeDialog();
            return;
        }

        if (!this.resultsContainer || this.resultsContainer.hidden) return;

        const items = this.resultsContainer.querySelectorAll<HTMLElement>(".search-result");
        if (items.length === 0) return;

        const lastIndex = items.length - 1;

        switch (event.key) {
            case "ArrowDown":
                event.preventDefault();
                this.selectItem(items, this.selectedIndex < lastIndex ? this.selectedIndex + 1 : 0);
                break;
            case "ArrowUp":
                event.preventDefault();
                this.selectItem(items, this.selectedIndex > 0 ? this.selectedIndex - 1 : lastIndex);
                break;
            case "Enter":
                if (event.isComposing || event.keyCode === 229) break;
                if (this.selectedIndex >= 0) {
                    event.preventDefault();
                    items[this.selectedIndex].click();
                }
                break;
        }
    }

    private selectItem(items: NodeListOf<HTMLElement>, index: number): void {
        items.forEach((item, i) => {
            const isSelected = i === index;
            item.classList.toggle("selected", isSelected);
            item.setAttribute("aria-selected", String(isSelected));
            if (!item.id) item.id = `search-result-${i}`;
        });
        this.selectedIndex = index;
        this.input!.setAttribute("aria-activedescendant", items[index].id);
        items[index].scrollIntoView({block: "nearest"});
    }

    private hideResultList(): void {
        if (this.resultsContainer) {
            this.resultsContainer.hidden = true;
            this.resultsContainer.innerHTML = "";
        }
        this.selectedIndex = -1;
        this.input!.setAttribute("aria-expanded", "false");
        this.input!.removeAttribute("aria-activedescendant");
    }

    private showEmptyState(message: string): void {
        if (!this.emptyState) return;
        this.emptyState.textContent = message;
        this.emptyState.hidden = false;
    }

    private hideEmptyState(): void {
        if (!this.emptyState) return;
        this.emptyState.hidden = true;
        this.emptyState.textContent = "";
    }

    private hideResults(): void {
        this.hideResultList();
        this.hideEmptyState();
    }
}
