import {suite} from "../../../quarkdown";

const {testMatrix, expect} = suite(__dirname);

const CUSTOM_COLOR = "rgb(10, 20, 30)";

testMatrix("allows overriding --qd-main-color via .cssproperties", ["plain", "paged"], async (page) => {
    await expect(page.locator("p").first()).toHaveCSS("color", CUSTOM_COLOR);
    await expect(page.locator("h1").first()).toHaveCSS("color", CUSTOM_COLOR);
});
