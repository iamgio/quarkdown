import {afterEach, beforeEach, describe, expect, it} from 'vitest';
import type {Fragment} from 'pagedjs';
import {PlaceFootnotes} from "../paged/node/place-footnotes";
import {DetachedFootnotes} from "../footnotes/detached-footnotes";

function mockBlockFragment(element: Element, children: Fragment[] = []): Fragment {
    return {
        node: {element, isInlineNode: false},
        blockSize: 100,
        inlineSize: 400,
        childFragments: children,
        breakToken: null,
        inlineElements: () => [],
    };
}

function mockInlineFragment(elements: Element[]): Fragment {
    return {
        node: {isInlineNode: true},
        blockSize: 20,
        inlineSize: 400,
        childFragments: [],
        breakToken: null,
        inlineElements: () => elements.map(element => ({element, isAtomic: false, isContinuation: false})),
    };
}

describe('PlaceFootnotes', () => {
    let handler: PlaceFootnotes;
    let definition: HTMLElement;
    let reference: HTMLElement;
    let originalGetBoundingClientRect: typeof Element.prototype.getBoundingClientRect;

    beforeEach(() => {
        document.body.innerHTML = '';
        const source = document.createElement('p');
        source.innerHTML = 'Text<sup class="footnote-reference" data-definition="def-1">1</sup> more';
        reference = source.querySelector<HTMLElement>('.footnote-reference')!;
        definition = document.createElement('span');
        definition.className = 'footnote-definition';
        definition.id = 'def-1';
        definition.textContent = 'Note';

        const detached = new DetachedFootnotes();
        detached.detach([{reference, definition}]);
        handler = new PlaceFootnotes(detached);

        originalGetBoundingClientRect = Element.prototype.getBoundingClientRect;
        Element.prototype.getBoundingClientRect = function () {
            if (this.classList.contains('footnote-area-measurer')) {
                return {height: 40, width: 400, top: 0, left: 0, right: 400, bottom: 40, x: 0, y: 0, toJSON: () => ({})} as DOMRect;
            }
            return originalGetBoundingClientRect.call(this);
        };
    });

    afterEach(() => {
        Element.prototype.getBoundingClientRect = originalGetBoundingClientRect;
        handler.destroy();
    });

    it('returns null when a fragment has no footnote anchors', () => {
        const plain = document.createElement('p');
        plain.innerHTML = '<sup class="footnote-reference" data-definition="def-1">1</sup>';
        const fragment = mockBlockFragment(plain);

        const result = handler.afterLayout({
            fragment,
            data: undefined,
            breakToken: null,
            constraintSpace: {availableInlineSize: 400, availableBlockSize: 1000, fragmentainerBlockSize: 1000},
        });

        expect(result).toBeNull();
    });

    it('reserves space and renders the definition into a footnote-area with rule', () => {
        const fragment = mockInlineFragment([reference]);
        const layout = handler.afterLayout({
            fragment,
            data: undefined,
            breakToken: null,
            constraintSpace: {availableInlineSize: 400, availableBlockSize: 1000, fragmentainerBlockSize: 1000},
        });

        expect(layout).not.toBeNull();
        expect(layout!.reserved?.blockEnd).toBe(48); // 40px measured + 8px gap

        const container = document.createElement('fragment-container');
        document.body.appendChild(container);
        handler.renderFragment({element: container, fragment, data: layout!.data});

        const area = container.querySelector<HTMLElement>('.footnote-area')!;
        expect(area).not.toBeNull();
        expect(area.querySelector('.footnote-rule')).not.toBeNull();
        expect(area.querySelector('#def-1')).toBe(definition);
        expect(container.style.getPropertyValue('--qd-footnotes-height')).toBe('48px');
    });

    it('deduplicates repeated references to the same footnote on one page', () => {
        const fragment = mockInlineFragment([reference, reference]);
        const layout = handler.afterLayout({
            fragment,
            data: undefined,
            breakToken: null,
            constraintSpace: {availableInlineSize: 400, availableBlockSize: 1000, fragmentainerBlockSize: 1000},
        });

        const container = document.createElement('fragment-container');
        handler.renderFragment({element: container, fragment, data: layout!.data});
        expect(container.querySelectorAll('.footnote-definition')).toHaveLength(1);
    });

    it('caps the footnote area at half the fragmentainer block size', () => {
        const fragment = mockInlineFragment([reference]);
        const layout = handler.afterLayout({
            fragment,
            data: undefined,
            breakToken: null,
            constraintSpace: {availableInlineSize: 400, availableBlockSize: 60, fragmentainerBlockSize: 60},
        });

        expect(layout!.reserved?.blockEnd).toBe(30);
    });
});
