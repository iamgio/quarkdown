import {DocumentHandler} from "../../document-handler";
import {ACTIVE_HEADING_EVENT} from "../../../navigation/active-tracking";

const NAV_TOGGLE_ID = "docs-nav-toggle";
const LEFT_SIDEBAR_ID = "margin-area-left";
const RIGHT_SIDEBAR_ID = "margin-area-right";
const MOBILE_BREAKPOINT_PX = 800;

/**
 * Document handler that powers Starlight-style responsive docs navigation:
 * - On mobile (<= 800px), toggles the left sidebar as a slide-over drawer with a backdrop.
 * - On tablet and mobile (<= 1200px), injects a collapsible "On this page" ToC bar at the top
 *   of `<main>` mirroring the right-sidebar table of contents and tracking the active heading.
 */
export class DocsResponsiveNavigation extends DocumentHandler {
    private navToggle: HTMLButtonElement | null = null;
    private leftSidebar: HTMLElement | null = null;
    private mainContent: HTMLElement | null = null;
    private backdrop: HTMLElement | null = null;

    async onPostRendering() {
        this.setupMobileDrawer();
        this.setupMobileToc();
    }

    private setupMobileDrawer(): void {
        this.navToggle = document.getElementById(NAV_TOGGLE_ID) as HTMLButtonElement | null;
        this.leftSidebar = document.getElementById(LEFT_SIDEBAR_ID);
        this.mainContent = document.querySelector<HTMLElement>(".quarkdown-docs > .content-wrapper > main");
        if (!this.navToggle || !this.leftSidebar) return;

        // Hide toggle button if the left sidebar has no navigation or margin content.
        const hasSidebarContent = this.leftSidebar.querySelector(".page-margin-content") !== null;
        if (!hasSidebarContent) {
            this.navToggle.hidden = true;
            return;
        }

        this.backdrop = document.createElement("div");
        this.backdrop.className = "docs-nav-backdrop";
        this.backdrop.hidden = true;
        document.body.appendChild(this.backdrop);

        this.navToggle.addEventListener("click", () => this.toggleDrawer());
        this.backdrop.addEventListener("click", () => this.setDrawerOpen(false));

        // Close drawer on Escape or when navigating via a link inside the drawer.
        document.addEventListener("keydown", (event) => {
            if (event.key === "Escape" && document.body.classList.contains("docs-nav-open")) {
                this.setDrawerOpen(false);
                this.navToggle?.focus();
            }
        });

        this.leftSidebar.addEventListener("click", (event) => {
            if ((event.target as Element | null)?.closest("a")) {
                this.setDrawerOpen(false);
            }
        });

        window.addEventListener("resize", () => {
            if (window.innerWidth > MOBILE_BREAKPOINT_PX && document.body.classList.contains("docs-nav-open")) {
                this.setDrawerOpen(false);
            }
        });
    }

    private toggleDrawer(): void {
        const isOpen = document.body.classList.contains("docs-nav-open");
        this.setDrawerOpen(!isOpen);
    }

    private setDrawerOpen(open: boolean): void {
        document.body.classList.toggle("docs-nav-open", open);
        this.navToggle?.setAttribute("aria-expanded", String(open));
        this.mainContent?.toggleAttribute("inert", open);
        if (this.backdrop) {
            this.backdrop.hidden = !open;
        }

        const icon = this.navToggle?.querySelector("i");
        if (icon) {
            icon.className = open ? "bi bi-x-lg" : "bi bi-list";
        }

        if (open) {
            const firstFocusable = this.leftSidebar?.querySelector<HTMLElement>("a[href], button:not([disabled])");
            firstFocusable?.focus();
        }
    }

    private setupMobileToc(): void {
        const rightSidebar = document.getElementById(RIGHT_SIDEBAR_ID);
        const tocNav = rightSidebar?.querySelector<HTMLElement>('nav[data-role="table-of-contents"]');
        if (!tocNav || tocNav.querySelectorAll("li").length === 0) return;

        const main = document.querySelector<HTMLElement>(".quarkdown-docs > .content-wrapper > main");
        if (!main) return;

        const tocTitle = rightSidebar?.querySelector("#table-of-contents")?.textContent?.trim() || "On this page";

        const details = document.createElement("details");
        details.className = "mobile-toc";

        const summary = document.createElement("summary");
        summary.className = "mobile-toc-summary";

        const titleSpan = document.createElement("span");
        titleSpan.className = "mobile-toc-title";
        titleSpan.textContent = tocTitle;

        const activeSpan = document.createElement("span");
        activeSpan.className = "mobile-toc-current";

        const chevron = document.createElement("i");
        chevron.className = "bi bi-chevron-down mobile-toc-chevron";
        chevron.setAttribute("aria-hidden", "true");

        summary.appendChild(titleSpan);
        summary.appendChild(activeSpan);
        summary.appendChild(chevron);

        const clonedNav = tocNav.cloneNode(true) as HTMLElement;
        clonedNav.removeAttribute("data-role");
        clonedNav.classList.add("mobile-toc-nav");

        clonedNav.addEventListener("click", (event) => {
            if ((event.target as Element | null)?.closest("a")) {
                details.open = false;
            }
        });

        details.appendChild(summary);
        details.appendChild(clonedNav);
        main.insertBefore(details, main.firstChild);

        // Keep the active section title in sync with scroll-based ToC tracking.
        document.addEventListener(ACTIVE_HEADING_EVENT, (event) => {
            const detail = (event as CustomEvent<{id: string; text: string}>).detail;
            activeSpan.textContent = detail?.text ?? "";
        });
    }
}
