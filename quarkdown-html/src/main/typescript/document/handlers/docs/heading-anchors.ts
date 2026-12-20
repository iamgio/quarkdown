import {DocumentHandler} from "../../document-handler";

const CONTENT_HEADINGS_SELECTOR =
    ".quarkdown-docs > .content-wrapper > main :is(h2, h3, h4, h5, h6)[id]:not(#table-of-contents)";
const COPIED_RESET_MS = 1600;

/**
 * Document handler that adds hover anchor links to content headings in docs pages.
 * Clicking an anchor copies its full URL to the clipboard and updates the hash without scrolling.
 */
export class HeadingAnchors extends DocumentHandler {
    async onPostRendering() {
        const headings = document.querySelectorAll<HTMLElement>(CONTENT_HEADINGS_SELECTOR);

        headings.forEach((heading) => {
            if (heading.closest(".page-margin-content, footer, .mobile-toc")) return;
            if (heading.querySelector(".heading-anchor")) return;

            const id = heading.id;
            const text = (heading.textContent ?? "").trim();
            if (!id || !text) return;

            const anchor = document.createElement("a");
            anchor.className = "heading-anchor";
            anchor.href = `#${id}`;
            anchor.setAttribute("aria-label", `Section titled ${text}`);

            const icon = document.createElement("i");
            icon.className = "bi bi-link-45deg";
            icon.setAttribute("aria-hidden", "true");
            anchor.appendChild(icon);

            anchor.addEventListener("click", (event) => {
                if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) {
                    return;
                }
                event.preventDefault();
                history.replaceState(null, "", `#${id}`);
                this.copyHeadingUrl(id, anchor, icon);
            });

            heading.appendChild(anchor);
        });
    }

    private copyHeadingUrl(id: string, anchor: HTMLAnchorElement, icon: HTMLElement): void {
        if (!navigator.clipboard?.writeText) return;

        const url = new URL(window.location.href);
        url.hash = id;

        navigator.clipboard.writeText(url.toString()).then(() => {
            anchor.classList.add("copied");
            icon.className = "bi bi-check2";
            setTimeout(() => {
                anchor.classList.remove("copied");
                icon.className = "bi bi-link-45deg";
            }, COPIED_RESET_MS);
        }).catch(() => {});
    }
}
