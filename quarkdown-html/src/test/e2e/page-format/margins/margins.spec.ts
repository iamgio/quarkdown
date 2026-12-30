import {suite} from "../../quarkdown";
import {getPageSizeTarget} from "../index";

const {testMatrix, expect} = suite(__dirname);

testMatrix(
    "applies page margins correctly",
    ["plain", "paged"],
    async (page, docType) => {
        if (docType === "paged") {
            const target = getPageSizeTarget(page, docType);
            const pageBox = await target.boundingBox();
            const areaBox = await target.locator(".page-box").boundingBox();
            expect(pageBox).not.toBeNull();
            expect(areaBox).not.toBeNull();

            // Vertical margin: 50px
            expect(areaBox!.y - pageBox!.y).toBeCloseTo(50, 0);
            // Horizontal margin: 100px
            expect(areaBox!.x - pageBox!.x).toBeCloseTo(100, 0);
        } else {
            const target = page.locator("body");
            await expect(target).toHaveCSS("margin-top", "50px");
            await expect(target).toHaveCSS("margin-bottom", "50px");
            await expect(target).toHaveCSS("margin-left", "100px");
            await expect(target).toHaveCSS("margin-right", "100px");
        }
    }
);
