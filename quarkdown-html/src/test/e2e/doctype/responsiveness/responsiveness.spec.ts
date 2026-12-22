import {SM_WIDTH, TABLET_WIDTH, DESKTOP_WIDTH} from "../../__util/breakpoints";
import {suite} from "../../quarkdown";

const {testMatrix, expect} = suite(__dirname);

testMatrix(
    "plain layout reflows at sm breakpoint",
    ["plain"],
    async (page) => {
        const body = page.locator("body");
        const main = body.locator("> main");
        const leftAside = body.locator("> aside#margin-area-left");
        const rightAside = body.locator("> aside#margin-area-right");

        // Desktop: side-by-side layout
        await page.setViewportSize({width: DESKTOP_WIDTH, height: 800});

        await expect(body).toHaveCSS("flex-direction", "row");
        await expect(leftAside).toBeVisible();

        const mainBoxDesktop = await main.boundingBox();
        const bodyBoxDesktop = await body.boundingBox();
        expect(mainBoxDesktop).not.toBeNull();
        expect(bodyBoxDesktop).not.toBeNull();
        expect(mainBoxDesktop!.width).toBeLessThan(bodyBoxDesktop!.width);

        // Mobile: stacked layout
        await page.setViewportSize({width: SM_WIDTH, height: 800});

        await expect(body).toHaveCSS("flex-direction", "column");

        // Left aside is hidden on mobile
        await expect(leftAside).toHaveCSS("display", "none");

        // Right aside is visible and below main (for footnotes)
        await expect(rightAside).toHaveCSS("display", "block");
        const mainBoxForPosition = await main.boundingBox();
        const rightAsideBox = await rightAside.boundingBox();
        expect(mainBoxForPosition).not.toBeNull();
        expect(rightAsideBox).not.toBeNull();
        expect(rightAsideBox!.y).toBeGreaterThan(mainBoxForPosition!.y + mainBoxForPosition!.height - 1);

        // Main takes full width
        const mainBoxMobile = await main.boundingBox();
        const bodyBoxMobile = await body.boundingBox();
        expect(mainBoxMobile).not.toBeNull();
        expect(bodyBoxMobile).not.toBeNull();
        // Account for padding
        expect(mainBoxMobile!.width).toBeGreaterThan(bodyBoxMobile!.width * 0.9);
    }
);

testMatrix(
    "docs layout adapts across desktop, tablet, and mobile breakpoints",
    ["docs"],
    async (page) => {
        const body = page.locator("body");
        const header = body.locator("> header");
        const contentWrapper = body.locator("> .content-wrapper");
        const headerAsideLeft = header.locator("> aside").first();
        const contentMain = contentWrapper.locator("> main");
        const contentLeftAside = contentWrapper.locator("> aside#margin-area-left");
        const contentRightAside = contentWrapper.locator("> aside#margin-area-right");

        // Desktop: 3-column layout with sticky sidebars
        await page.setViewportSize({width: DESKTOP_WIDTH, height: 800});

        await expect(contentWrapper).toHaveCSS("flex-direction", "row");
        await expect(headerAsideLeft).toBeVisible();
        await expect(contentLeftAside).toHaveCSS("position", "sticky");
        await expect(contentRightAside).toBeVisible();

        const mainBoxDesktop = await contentMain.boundingBox();
        const wrapperBoxDesktop = await contentWrapper.boundingBox();
        expect(mainBoxDesktop).not.toBeNull();
        expect(wrapperBoxDesktop).not.toBeNull();
        expect(mainBoxDesktop!.width).toBeLessThan(wrapperBoxDesktop!.width);

        // Tablet (below md): left sidebar stays sticky, right sidebar collapses
        await page.setViewportSize({width: TABLET_WIDTH, height: 800});

        await expect(contentLeftAside).toHaveCSS("position", "sticky");
        await expect(contentRightAside).not.toBeVisible();

        // Mobile (below sm): left sidebar becomes a fixed slide-over drawer, main spans viewport
        await page.setViewportSize({width: SM_WIDTH, height: 800});

        await expect(contentLeftAside).toHaveCSS("position", "fixed");

        const mainBoxMobile = await contentMain.boundingBox();
        const wrapperBoxMobile = await contentWrapper.boundingBox();
        expect(mainBoxMobile).not.toBeNull();
        expect(wrapperBoxMobile).not.toBeNull();
        expect(mainBoxMobile!.width).toBeGreaterThan(wrapperBoxMobile!.width * 0.85);
    }
);
