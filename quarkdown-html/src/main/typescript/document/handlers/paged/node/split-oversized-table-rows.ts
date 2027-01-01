import {PagedNodeHandler} from "./paged-node-handler";

/**
 * Node handler that allows an otherwise unbreakable table row to split when
 * it cannot fit on a page, including the space occupied by its repeated header.
 */
export class SplitOversizedTableRows extends PagedNodeHandler<HTMLTableCellElement | Text> {
    /** Rows known not to have `break-inside: avoid`, so repeated cell/text clones skip `getComputedStyle`. */
    private readonly nonAvoidRows = new WeakSet<HTMLTableRowElement>();
    /** Cached heights of `.pagedjs_area` boxes to avoid redundant layout queries per cell. */
    private readonly areaHeights = new WeakMap<HTMLElement, number>();

    accepts(clone: Node): clone is HTMLTableCellElement | Text {
        return (clone instanceof HTMLTableCellElement && clone.firstChild !== null) || clone instanceof Text;
    }

    render(clone: HTMLTableCellElement | Text, source: Node) {
        const element = clone instanceof HTMLElement ? clone : clone.parentElement;
        const row = element?.closest<HTMLTableRowElement>('tbody > tr');
        if (!row || row.style.breakInside === 'auto' || this.nonAvoidRows.has(row)) return;

        const area = element?.closest<HTMLElement>('.pagedjs_area');
        if (!area) return;

        if (row.dataset.breakInside !== 'avoid' && getComputedStyle(row).breakInside !== 'avoid') {
            this.nonAvoidRows.add(row);
            return;
        }

        const header = row.closest('table')?.tHead;
        const availableHeight = this.cachedAreaHeight(area) - (header?.getBoundingClientRect().height ?? 0);
        // The browser may already fragment the row across overflow columns,
        // so its bounding box alone does not expose its full height.
        const height = Array.from(row.getClientRects()).reduce((sum, rect) => sum + rect.height, 0);
        if (height > availableHeight) {
            const sourceRow = (source instanceof HTMLElement ? source : source.parentElement)
                ?.closest<HTMLTableRowElement>('tbody > tr');
            // Continuations are cloned from the source, including its break metadata.
            for (const candidate of [row, sourceRow]) {
                if (!candidate) continue;
                candidate.style.setProperty('break-inside', 'auto', 'important');
                delete candidate.dataset.breakInside;
            }
        }
    }

    private cachedAreaHeight(area: HTMLElement): number {
        let height = this.areaHeights.get(area);
        if (height === undefined) {
            height = area.getBoundingClientRect().height;
            this.areaHeights.set(area, height);
        }
        return height;
    }
}
