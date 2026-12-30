import {Page} from "@playwright/test";

/**
 * Collects the text of nodes that overflow outside their `<fragment-container>` box.
 * @param page - Playwright page showing a paged document
 * @returns The trimmed text of each overflowing text node, empty when no page lost content
 */
export async function overflowingTexts(page: Page): Promise<string[]> {
    return page.evaluate(() =>
        Array.from(document.querySelectorAll<HTMLElement>("fragment-container")).flatMap(content => {
            const bounds = content.getBoundingClientRect();
            const walker = document.createTreeWalker(content, NodeFilter.SHOW_TEXT);
            const texts: string[] = [];
            for (let node = walker.nextNode(); node; node = walker.nextNode()) {
                const range = document.createRange();
                range.selectNodeContents(node);
                if (Array.from(range.getClientRects()).some(rect =>
                    rect.width > 0 && (rect.left >= bounds.right + 1 || rect.top >= bounds.bottom + 1),
                )) {
                    texts.push(range.toString().trim());
                }
            }
            return texts;
        }),
    );
}
