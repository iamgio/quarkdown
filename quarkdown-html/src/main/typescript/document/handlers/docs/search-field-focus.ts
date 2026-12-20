import {DocumentHandler} from "../../document-handler";
import {isMac} from "../../../util/browser";

const SEARCH_SHORTCUT_KEY = "/";
const SEARCH_DIALOG_ID = "search-dialog";
const SEARCH_INPUT_ID = "search-input";

/**
 * Document handler that opens the docs search palette when `Cmd+K`, `Ctrl+K`, or `/` is pressed,
 * and adapts the search shortcut badge for macOS.
 */
export class SearchFieldFocus extends DocumentHandler {
    async onPostRendering() {
        this.adaptShortcutBadge();

        document.addEventListener("keydown", (event) => {
            if (this.isCommandPaletteShortcut(event)) {
                event.preventDefault();
                this.openSearch();
                return;
            }

            if (event.key !== SEARCH_SHORTCUT_KEY || event.metaKey || event.ctrlKey || event.altKey) return;
            if (this.isTypingInField(document.activeElement)) return;

            event.preventDefault();
            this.openSearch();
        });
    }

    private adaptShortcutBadge(): void {
        if (!isMac()) return;
        const badge = document.querySelector<HTMLElement>(".search-shortcut");
        if (badge?.dataset.mac) {
            badge.textContent = badge.dataset.mac;
        }
    }

    private isCommandPaletteShortcut(event: KeyboardEvent): boolean {
        return event.key.toLowerCase() === "k" && (event.metaKey || event.ctrlKey) && !event.altKey;
    }

    private isTypingInField(element: Element | null): boolean {
        if (!element) return false;
        return (
            element instanceof HTMLInputElement ||
            element instanceof HTMLTextAreaElement ||
            element instanceof HTMLSelectElement ||
            (element as HTMLElement).isContentEditable
        );
    }

    private openSearch(): void {
        const dialog = document.getElementById(SEARCH_DIALOG_ID) as HTMLDialogElement | null;
        if (dialog && typeof dialog.showModal === "function") {
            if (!dialog.open) dialog.showModal();
        }
        const input = document.getElementById(SEARCH_INPUT_ID) as HTMLInputElement | null;
        input?.focus();
        input?.select();
    }
}
