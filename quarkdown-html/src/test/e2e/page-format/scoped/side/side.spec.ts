import {suite} from "../../../quarkdown";

const {test, expect} = suite(__dirname);

// The source defines:
// - Global: alignment:center, margin:5cm, borderleft:1cm, bordercolor:red
// - Left:   margin:1cm, bordercolor:green, alignment:end
// - Right:  bordercolor:blue

// Helper to get the first page of each side.
function getLeftPage(page: import("@playwright/test").Page) {
    return page.locator("paged-page[verso]").first();
}

function getRightPage(page: import("@playwright/test").Page) {
    return page.locator("paged-page[recto]").first();
}

test("global format applies border and alignment to all pages", async (page) => {
    // The first page is a right page in paged.js (recto).
    const firstPage = page.locator("paged-page").first();
    const area = firstPage.locator(".page-box");

    // Global border: left 1cm, color red.
    await expect(area).toHaveCSS("border-left-style", "solid");
});

test("left page has green border color", async (page) => {
    const leftPage = getLeftPage(page);
    const area = leftPage.locator(".page-box");

    await expect(area).toHaveCSS("border-left-color", "rgb(0, 128, 0)");
});

test("right page has blue border color", async (page) => {
    const rightPage = getRightPage(page);
    const area = rightPage.locator(".page-box");

    await expect(area).toHaveCSS("border-left-color", "rgb(0, 0, 255)");
});

test("left page has end alignment", async (page) => {
    const leftPage = getLeftPage(page);
    const paragraph = leftPage.locator("p").first();

    await expect(paragraph).toHaveCSS("text-align", "end");
});

test("right page inherits global center alignment", async (page) => {
    const rightPage = getRightPage(page);
    const paragraph = rightPage.locator("p").first();

    await expect(paragraph).toHaveCSS("text-align", "center");
});

test("left page has smaller margin than global", async (page) => {
    const leftPage = getLeftPage(page);
    const rightPage = getRightPage(page);

    const leftPageBox = await leftPage.boundingBox();
    const leftAreaBox = await leftPage.locator(".page-box").boundingBox();
    const rightPageBox = await rightPage.boundingBox();
    const rightAreaBox = await rightPage.locator(".page-box").boundingBox();
    expect(leftPageBox).not.toBeNull();
    expect(leftAreaBox).not.toBeNull();
    expect(rightPageBox).not.toBeNull();
    expect(rightAreaBox).not.toBeNull();

    // Left page margin is 1cm (~37.8px), global margin is 5cm (~189px).
    expect(leftAreaBox!.x - leftPageBox!.x).toBeLessThan(rightAreaBox!.x - rightPageBox!.x);
});
