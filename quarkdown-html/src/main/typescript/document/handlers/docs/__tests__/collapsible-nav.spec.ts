import {beforeEach, describe, expect, it} from 'vitest';
import {CollapsibleNav} from "../collapsible-nav";

class DummyDoc {
}

describe('CollapsibleNav', () => {
    beforeEach(() => {
        document.body.innerHTML = '';
        sessionStorage.clear();
    });

    it('turns section headings followed by lists into collapsible toggles', async () => {
        document.body.innerHTML = `
            <aside>
                <nav data-role="page-list">
                    <h3>Getting started</h3>
                    <ul>
                        <li><a href="/a" aria-current="page">Intro</a></li>
                    </ul>
                    <h3>Reference</h3>
                    <ul>
                        <li><a href="/b">API</a></li>
                    </ul>
                </nav>
            </aside>`;

        await new CollapsibleNav(new DummyDoc() as any).onPostRendering();

        const toggles = document.querySelectorAll<HTMLButtonElement>('.nav-section-toggle');
        expect(toggles).toHaveLength(2);
        expect(toggles[0].getAttribute('aria-expanded')).toBe('true');
        expect(toggles[1].getAttribute('aria-expanded')).toBe('true');

        // Collapse second section
        toggles[1].click();
        const lists = document.querySelectorAll<HTMLElement>('nav ul');
        expect(lists[1].hidden).toBe(true);
        expect(toggles[1].getAttribute('aria-expanded')).toBe('false');

        // Re-expand second section
        toggles[1].click();
        expect(lists[1].hidden).toBe(false);
        expect(toggles[1].getAttribute('aria-expanded')).toBe('true');
    });

    it('keeps section containing current page expanded even if previously collapsed', async () => {
        sessionStorage.setItem('qd-docs-collapsed-sections', JSON.stringify(['Getting started', 'Reference']));
        document.body.innerHTML = `
            <aside>
                <nav data-role="page-list">
                    <h3>Getting started</h3>
                    <ul>
                        <li><a href="/a" aria-current="page">Intro</a></li>
                    </ul>
                    <h3>Reference</h3>
                    <ul>
                        <li><a href="/b">API</a></li>
                    </ul>
                </nav>
            </aside>`;

        await new CollapsibleNav(new DummyDoc() as any).onPostRendering();

        const lists = document.querySelectorAll<HTMLElement>('nav ul');
        expect(lists[0].hidden).toBe(false);
        expect(lists[1].hidden).toBe(true);
    });
});
