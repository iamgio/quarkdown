import {evaluateComputedStyle} from "../../__util/css";
import {suite} from "../../quarkdown";

const {test, testMatrix, expect} = suite(__dirname);

test("applies correct default paragraph typography", async (page) => {
    const paragraph = page.locator("p").first();
    await expect(paragraph).toBeAttached();

    const style = await evaluateComputedStyle(paragraph);

    // --qd-line-height is unitless (e.g., 1.5), so compare the ratio
    const lineHeightRatio = parseFloat(style.lineHeight) / parseFloat(style.fontSize);
    const expectedRatio = await page.evaluate(() =>
        parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--qd-line-height"))
    );
    expect(lineHeightRatio).toBeCloseTo(expectedRatio, 1);

    expect(style.letterSpacing).toBe("normal");
    expect(style.textIndent).toBe("0px");
    expect(style.fontKerning).toBe("normal");
    expect(style.fontVariantLigatures).toContain("common-ligatures");
    expect(style.fontVariantLigatures).toContain("contextual");
});

testMatrix(
    "applies hyphenation, text-wrap, and code hyphenation rules",
    ["plain", "paged", "slides", "docs"],
    async (page, docType) => {
        const paragraph = page.locator("p").first();
        const listItem = page.locator("ul > li").first();
        const heading = page.locator("h2").first();
        const caption = page.locator("figcaption").first();
        const code = paragraph.locator("code").first();
        const footnote = page.locator(".footnote-definition").first();

        await expect(paragraph).toBeAttached();
        await expect(listItem).toBeAttached();
        await expect(heading).toBeAttached();
        await expect(caption).toBeAttached();
        await expect(code).toBeAttached();
        await expect(footnote).toBeAttached();

        const [pStyle, liStyle, hStyle, captionStyle, codeStyle, footnoteStyle] = await Promise.all([
            evaluateComputedStyle(paragraph),
            evaluateComputedStyle(listItem),
            evaluateComputedStyle(heading),
            evaluateComputedStyle(caption),
            evaluateComputedStyle(code),
            evaluateComputedStyle(footnote),
        ]);

        const expectedHyphens = docType === "slides" ? "manual" : "auto";
        expect(pStyle.hyphens).toBe(expectedHyphens);
        expect(liStyle.hyphens).toBe(expectedHyphens);
        expect(captionStyle.hyphens).toBe(expectedHyphens);
        expect(footnoteStyle.hyphens).toBe(expectedHyphens);

        if (docType !== "slides") {
            expect(pStyle.hyphenateLimitChars).toBe("6 3 2");
            expect(liStyle.hyphenateLimitChars).toBe("6 3 2");
            expect(captionStyle.hyphenateLimitChars).toBe("6 3 2");
            expect(footnoteStyle.hyphenateLimitChars).toBe("6 3 2");
        }

        expect(pStyle.textWrap).toBe("pretty");
        expect(liStyle.textWrap).toBe("pretty");
        expect(footnoteStyle.textWrap).toBe("pretty");
        expect(hStyle.textWrap).toBe("balance");
        expect(captionStyle.textWrap).toBe("balance");
        expect(codeStyle.hyphens).toBe("none");
    }
);
