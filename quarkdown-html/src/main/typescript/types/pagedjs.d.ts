/** Type definitions for pagedjs 1.0 */
declare module "pagedjs" {
    export interface BreakToken {
        node?: LayoutNode;
        childBreakTokens?: BreakToken[];
    }

    export interface LayoutNode {
        element?: Element;
        isInlineNode?: boolean;
        childNodes?: Node[];
        inlineItemsData?: {
            items: Array<{ element?: Element }>;
        };
    }

    export interface InlineElementEntry {
        element: Element;
        isAtomic: boolean;
        isContinuation: boolean;
    }

    export interface Fragment {
        node: LayoutNode | null;
        blockSize: number;
        isBlockSizeSet?: boolean;
        inlineSize: number;
        childFragments: Fragment[];
        breakToken: BreakToken | null;
        inlineElements(inputBreakToken: BreakToken | null): Iterable<InlineElementEntry>;
    }

    export interface ConstraintSpace {
        availableInlineSize: number;
        availableBlockSize: number;
        fragmentainerBlockSize: number;
        blockOffsetInFragmentainer?: number;
    }

    export interface FragmentLayoutResult {
        reserved?: {
            blockStart?: number | null;
            blockEnd?: number | null;
        } | null;
        data?: unknown;
        breakData?: unknown;
        hasPending?: boolean;
        placed?: Element[];
    }

    export interface AfterLayoutInput {
        fragment: Fragment;
        data: unknown;
        constraintSpace: ConstraintSpace;
        breakToken: BreakToken | null;
    }

    export interface RenderFragmentInput {
        element: HTMLElement;
        fragment: Fragment;
        data: unknown;
    }

    export interface AfterPreviewInput {
        pages: HTMLElement[];
        flow: unknown;
    }

    export interface AfterMeasureInput {
        root: Element;
        segment: number;
        pass: number;
    }

    export interface NodeLayoutResult {
        fragment: Fragment | null;
        breakToken?: BreakToken | null;
    }

    export interface LayoutNodeInput {
        node: LayoutNode;
        constraintSpace: ConstraintSpace;
        breakToken: BreakToken | null;
        isRoot: boolean;
        layout: (options?: { constraintSpace?: ConstraintSpace }) => NodeLayoutResult;
    }

    /**
     * Base class for paged.js 1.0 handlers, whose hook methods
     * are called during the pagination lifecycle.
     */
    export class Handler {
        afterMeasure?(input: AfterMeasureInput): void;
        layoutNode?(input: LayoutNodeInput): NodeLayoutResult | null | void;
        afterLayout?(input: AfterLayoutInput): FragmentLayoutResult | { relayout: true } | null | void;
        renderFragment?(input: RenderFragmentInput): void;
        afterPreview?(input: AfterPreviewInput): void | Promise<void>;
        destroy?(): void;
    }

    export function registerHandlers(...handlers: (typeof Handler)[]): void;

    const Paged: {
        Handler: typeof Handler;
        registerHandlers: typeof registerHandlers;
    };

    export default Paged;
}
