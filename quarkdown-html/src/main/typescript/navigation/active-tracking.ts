export const ACTIVE_HEADING_EVENT = "qd:active-heading-change";

/**
 * Initializes active state tracking for navigation items.
 * Tracks the currently active heading across both downward and upward scrolling,
 * keeps the active item visible in scrollable sidebars, and emits `qd:active-heading-change`.
 *
 * @param navigation - The navigation element containing items with `data-target-id` attributes
 */
export function initNavigationActiveTracking(navigation: HTMLElement): void {
    const items = navigation.querySelectorAll<HTMLLIElement>("li[data-target-id]");
    if (items.length === 0) return;

    const tracked: Array<{id: string; heading: HTMLElement; item: HTMLLIElement}> = [];
    items.forEach((item) => {
        const id = item.dataset.targetId;
        if (!id) return;
        const heading = document.getElementById(id);
        if (heading) {
            tracked.push({id, heading, item});
        }
    });
    if (tracked.length === 0) return;

    let currentActiveItem: HTMLLIElement | null = null;
    let rafId: number | null = null;

    function getStickyTopOffset(): number {
        const header = document.querySelector<HTMLElement>(".quarkdown-docs > header");
        const mobileToc = document.querySelector<HTMLElement>(".quarkdown-docs .mobile-toc");
        const headerHeight = header ? header.getBoundingClientRect().height : 0;
        const mobileTocHeight = mobileToc ? mobileToc.getBoundingClientRect().height : 0;
        return headerHeight + mobileTocHeight;
    }

    function setActive(entry: {id: string; heading: HTMLElement; item: HTMLLIElement}): void {
        if (entry.item === currentActiveItem) return;

        currentActiveItem?.classList.remove("active");
        entry.item.classList.add("active");
        currentActiveItem = entry.item;

        const text = entry.item.querySelector("a")?.textContent?.trim() ?? "";
        document.dispatchEvent(new CustomEvent(ACTIVE_HEADING_EVENT, {detail: {id: entry.id, text}}));
    }

    function computeActive(): void {
        rafId = null;

        // Active band below the fixed header / sticky mobile ToC bar.
        const topBound = getStickyTopOffset();
        const bottomBound = Math.min(
            Math.max(topBound + 80, window.innerHeight * 0.35),
            window.innerHeight * 0.5,
        );

        const visible = tracked.filter(({heading}) => heading.getClientRects().length > 0);
        if (visible.length === 0) return;

        // Prefer the topmost heading inside the active band; otherwise fall back to the last heading above it.
        const inBand = visible.find(({heading}) => {
            const top = heading.getBoundingClientRect().top;
            return top >= topBound - 2 && top <= bottomBound;
        });

        let activeEntry = inBand ?? visible[0];
        if (!inBand) {
            for (const entry of visible) {
                if (entry.heading.getBoundingClientRect().top < topBound - 2) {
                    activeEntry = entry;
                } else {
                    break;
                }
            }
        }

        setActive(activeEntry);
    }

    function scheduleUpdate(): void {
        if (rafId === null) {
            rafId = requestAnimationFrame(computeActive);
        }
    }

    window.addEventListener("scroll", scheduleUpdate, {passive: true});
    window.addEventListener("resize", scheduleUpdate, {passive: true});

    // Also react immediately when headings cross the viewport (e.g. programmatic scrollIntoView).
    const observer = new IntersectionObserver(scheduleUpdate, {
        rootMargin: "-10% 0px -60% 0px",
        threshold: 0,
    });
    tracked.forEach(({heading}) => observer.observe(heading));

    // Initial active state.
    requestAnimationFrame(computeActive);
}
