import {beforeEach, describe, expect, it} from 'vitest';
import {DocsResponsiveNavigation} from "../responsive-navigation";
import {ACTIVE_HEADING_EVENT} from "../../../../navigation/active-tracking";

class DummyDoc {
}

describe('DocsResponsiveNavigation', () => {
    beforeEach(() => {
        document.body.innerHTML = '';
        document.body.className = 'quarkdown quarkdown-docs';
    });

    it('toggles mobile navigation drawer and closes on Escape', async () => {
        document.body.innerHTML = `
            <header>
                <aside><button id="docs-nav-toggle" aria-expanded="false"><i class="bi bi-list"></i></button></aside>
                <main></main>
                <aside></aside>
            </header>
            <div class="content-wrapper">
                <aside id="margin-area-left"><div class="page-margin-content"><nav data-role="page-list"><ul><li><a href="/a">A</a></li></ul></nav></div></aside>
                <main><h1 id="top">Top</h1></main>
                <aside id="margin-area-right"></aside>
            </div>`;

        await new DocsResponsiveNavigation(new DummyDoc() as any).onPostRendering();

        const toggle = document.getElementById('docs-nav-toggle') as HTMLButtonElement;
        const backdrop = document.querySelector('.docs-nav-backdrop') as HTMLElement;

        toggle.click();
        expect(document.body.classList.contains('docs-nav-open')).toBe(true);
        expect(toggle.getAttribute('aria-expanded')).toBe('true');
        expect(backdrop.hidden).toBe(false);

        document.dispatchEvent(new KeyboardEvent('keydown', {key: 'Escape'}));
        expect(document.body.classList.contains('docs-nav-open')).toBe(false);
        expect(toggle.getAttribute('aria-expanded')).toBe('false');
        expect(backdrop.hidden).toBe(true);
    });

    it('creates mobile ToC bar mirroring right-sidebar ToC and updates active heading label', async () => {
        document.body.innerHTML = `
            <header>
                <aside><button id="docs-nav-toggle"></button></aside>
                <main></main>
                <aside></aside>
            </header>
            <div class="content-wrapper">
                <aside id="margin-area-left"></aside>
                <main><h1 id="top">Top</h1></main>
                <aside id="margin-area-right">
                    <h3 id="table-of-contents">On this page</h3>
                    <nav data-role="table-of-contents">
                        <ol>
                            <li data-target-id="sec-1"><a href="#sec-1">Section 1</a></li>
                        </ol>
                    </nav>
                </aside>
            </div>`;

        await new DocsResponsiveNavigation(new DummyDoc() as any).onPostRendering();

        const mobileToc = document.querySelector<HTMLDetailsElement>('.mobile-toc');
        expect(mobileToc).not.toBeNull();
        expect(mobileToc!.querySelector('.mobile-toc-title')?.textContent).toBe('On this page');
        expect(mobileToc!.querySelectorAll('a')).toHaveLength(1);

        document.dispatchEvent(new CustomEvent(ACTIVE_HEADING_EVENT, {detail: {id: 'sec-1', text: 'Section 1'}}));
        expect(mobileToc!.querySelector('.mobile-toc-current')?.textContent).toBe('Section 1');
    });
});
