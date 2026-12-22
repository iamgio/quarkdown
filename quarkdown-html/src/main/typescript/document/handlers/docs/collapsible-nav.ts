import {DocumentHandler} from "../../document-handler";

const PAGE_LIST_SELECTOR = 'aside nav[data-role="page-list"]';
const STORAGE_KEY = "qd-docs-collapsed-sections";
const SECTION_HEADING_SELECTOR = ":scope > h2, :scope > h3, :scope > h4, :scope > h5, :scope > h6";

/**
 * Document handler that makes section groups (headings followed by a list)
 * in the docs page-list sidebar collapsible, Starlight-style.
 * Sections containing the current page (`[aria-current]`) are always expanded,
 * and manually collapsed sections persist in `sessionStorage`.
 */
export class CollapsibleNav extends DocumentHandler {
    async onPostRendering() {
        const nav = document.querySelector<HTMLElement>(PAGE_LIST_SELECTOR);
        if (!nav) return;

        const collapsedKeys = this.loadCollapsedKeys();
        const headings = nav.querySelectorAll<HTMLElement>(SECTION_HEADING_SELECTOR);
        const labelCounts = new Map<string, number>();

        headings.forEach((heading) => {
            const list = heading.nextElementSibling;
            if (!list || (list.tagName !== "UL" && list.tagName !== "OL")) return;

            const label = (heading.textContent ?? "").trim();
            const occurrence = labelCounts.get(label) ?? 0;
            labelCounts.set(label, occurrence + 1);
            const sectionKey = occurrence === 0 ? label : `${label}#${occurrence}`;
            const containsCurrent = list.querySelector("[aria-current]") !== null;
            const initiallyCollapsed = !containsCurrent && collapsedKeys.has(sectionKey);

            this.setupSection(heading, list as HTMLElement, sectionKey, initiallyCollapsed, collapsedKeys);
        });
    }

    private setupSection(
        heading: HTMLElement,
        list: HTMLElement,
        sectionKey: string,
        initiallyCollapsed: boolean,
        collapsedKeys: Set<string>,
    ): void {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "nav-section-toggle";
        button.setAttribute("aria-expanded", String(!initiallyCollapsed));

        const label = document.createElement("span");
        label.className = "nav-section-label";
        while (heading.firstChild) {
            label.appendChild(heading.firstChild);
        }

        const chevron = document.createElement("i");
        chevron.className = "bi bi-chevron-right nav-section-chevron";
        chevron.setAttribute("aria-hidden", "true");

        button.appendChild(label);
        button.appendChild(chevron);
        heading.appendChild(button);
        heading.classList.add("nav-section-heading");

        list.classList.add("nav-section-list");
        if (initiallyCollapsed) {
            heading.classList.add("is-collapsed");
            list.hidden = true;
        }

        button.addEventListener("click", () => {
            const isNowCollapsed = !list.hidden;
            list.hidden = isNowCollapsed;
            heading.classList.toggle("is-collapsed", isNowCollapsed);
            button.setAttribute("aria-expanded", String(!isNowCollapsed));

            if (isNowCollapsed) {
                collapsedKeys.add(sectionKey);
            } else {
                collapsedKeys.delete(sectionKey);
            }
            this.saveCollapsedKeys(collapsedKeys);
        });
    }

    private loadCollapsedKeys(): Set<string> {
        try {
            const raw = sessionStorage.getItem(STORAGE_KEY);
            if (!raw) return new Set();
            const parsed = JSON.parse(raw);
            return Array.isArray(parsed) ? new Set(parsed) : new Set();
        } catch {
            return new Set();
        }
    }

    private saveCollapsedKeys(keys: Set<string>): void {
        try {
            sessionStorage.setItem(STORAGE_KEY, JSON.stringify([...keys]));
        } catch {
            // Ignore storage quota or private browsing errors.
        }
    }
}
