import {suite} from "../../quarkdown";

const {testMatrix, expect} = suite(__dirname);

testMatrix(
    "first heading respects inline margin while unstyled first elements keep zero margin-top",
    ["paged"],
    async (page) => {
        const pages = page.locator(".pagedjs_page");
        await expect(pages).toHaveCount(4);

        // Page 1: .heading with explicit margin-top
        await expect(pages.nth(0).locator("h1")).toHaveCSS("margin-top", "40px");

        // Page 2: default h1 still has its top margin reset
        await expect(pages.nth(1).locator("h1")).toHaveCSS("margin-top", "0px");

        // Page 3: .heading styled without margin still has its top margin reset
        await expect(pages.nth(2).locator("h1")).toHaveCSS("margin-top", "0px");

        // Page 4: top-of-page stack still has its top margin reset
        await expect(pages.nth(3).locator(".stack")).toHaveCSS("margin-top", "0px");
    },
);
