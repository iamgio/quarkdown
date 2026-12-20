import {suite} from "../../quarkdown";

const {test, expect} = suite(__dirname);

test("search command palette opens via trigger and shortcut, shows results and empty state, and closes on Escape", async (page) => {
    const dialog = page.locator("#search-dialog");
    const input = page.locator("#search-input");
    const results = page.locator("#search-results");
    const empty = page.locator("#search-empty");

    await expect(dialog).not.toBeVisible();

    // Open via header trigger
    await page.locator("#search-trigger").click();
    await expect(dialog).toBeVisible();
    await expect(input).toBeFocused();

    // Matching query shows results with first item pre-selected
    await input.fill("Page 2");
    await expect(results).toBeVisible();
    await expect(results.locator(".search-result").first()).toHaveClass(/selected/);

    // Non-matching query shows empty state
    await input.fill("qxzmplkjv");
    await expect(empty).toBeVisible();
    await expect(empty).toContainText("No results");

    // Clear button resets query and hides empty state
    await page.locator("#search-clear").click();
    await expect(input).toHaveValue("");
    await expect(empty).not.toBeVisible();

    // Escape closes dialog
    await page.keyboard.press("Escape");
    await expect(dialog).not.toBeVisible();

    // '/' keyboard shortcut re-opens dialog
    await page.keyboard.press("/");
    await expect(dialog).toBeVisible();
}, {subpath: "page-2"});

test("mobile layout provides navigation drawer and collapsible On this page bar", async (page) => {
    await page.setViewportSize({width: 390, height: 844});

    const toggle = page.locator("#docs-nav-toggle");
    const leftSidebar = page.locator("#margin-area-left");
    const mobileToc = page.locator(".mobile-toc");

    await expect(toggle).toBeVisible();
    await expect(mobileToc).toBeVisible();

    // Open mobile drawer
    await toggle.click();
    await expect(page.locator("body")).toHaveClass(/docs-nav-open/);
    await expect(leftSidebar).toBeVisible();

    // Close on Escape
    await page.keyboard.press("Escape");
    await expect(page.locator("body")).not.toHaveClass(/docs-nav-open/);

    // Expand mobile ToC
    await mobileToc.locator("summary").click();
    await expect(mobileToc).toHaveAttribute("open", "");
    await expect(mobileToc.locator("a").first()).toBeVisible();
}, {subpath: "page-2"});

test("content headings receive hover anchor links", async (page) => {
    const anchors = page.locator(".quarkdown-docs > .content-wrapper > main :is(h2, h3, h4, h5, h6)[id] > a.heading-anchor");
    expect(await anchors.count()).toBeGreaterThan(0);
    await expect(anchors.first()).toHaveAttribute("href", /^#.+/);
}, {subpath: "page-2"});
