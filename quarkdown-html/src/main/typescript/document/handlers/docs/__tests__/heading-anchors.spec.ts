import {beforeEach, describe, expect, it} from 'vitest';
import {HeadingAnchors} from "../heading-anchors";

class DummyDoc {
}

describe('HeadingAnchors', () => {
    beforeEach(() => {
        document.body.innerHTML = '';
        document.body.className = 'quarkdown quarkdown-docs';
    });

    it('adds anchor links to h2-h6 headings with IDs in main content only', async () => {
        document.body.innerHTML = `
            <div class="content-wrapper">
                <main>
                    <h1 id="page-title">Title</h1>
                    <h2 id="overview">Overview</h2>
                    <h3>No ID</h3>
                    <h3 id="details">Details</h3>
                    <footer><h4 id="footer-heading">Footer</h4></footer>
                </main>
            </div>`;

        await new HeadingAnchors(new DummyDoc() as any).onPostRendering();

        expect(document.querySelector('#page-title .heading-anchor')).toBeNull();
        expect(document.querySelector('#overview .heading-anchor')?.getAttribute('href')).toBe('#overview');
        expect(document.querySelector('#details .heading-anchor')?.getAttribute('href')).toBe('#details');
        expect(document.querySelector('#footer-heading .heading-anchor')).toBeNull();
    });

    it('prevents default scroll navigation when clicking an anchor', async () => {
        document.body.innerHTML = `
            <div class="content-wrapper">
                <main>
                    <h2 id="overview">Overview</h2>
                </main>
            </div>`;

        await new HeadingAnchors(new DummyDoc() as any).onPostRendering();

        const anchor = document.querySelector<HTMLAnchorElement>('#overview .heading-anchor')!;
        const event = new MouseEvent('click', {bubbles: true, cancelable: true, button: 0});
        anchor.dispatchEvent(event);

        expect(event.defaultPrevented).toBe(true);
        expect(window.location.hash).toBe('#overview');
    });
});
