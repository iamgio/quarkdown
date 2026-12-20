import {suite} from "../../quarkdown";

const {testMatrix, expect} = suite(__dirname);

testMatrix(
    "first heading on each page respects margin-top set via .css",
    ["paged"],
    async (page) => {
        const pages = page.locator(".pagedjs_page");
        await expect(pages).toHaveCount(3);

        await expect(pages.nth(0).locator("h1")).toHaveCSS("margin-top", "60px");
        await expect(pages.nth(1).locator("h1")).toHaveCSS("margin-top", "60px");
        await expect(pages.nth(2).locator("h2")).toHaveCSS("margin-top", "0px");
    },
);
