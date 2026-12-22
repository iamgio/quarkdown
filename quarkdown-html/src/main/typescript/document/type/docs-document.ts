import {DocumentHandler} from "../document-handler";
import {PlainDocument} from "./plain-document";
import {PageMarginsDocs} from "../handlers/page-margins/page-margins-docs";
import {SearchFieldFocus} from "../handlers/docs/search-field-focus";
import {SearchField} from "../handlers/docs/search-field";
import {FootnotesDocs} from "../handlers/footnotes/footnotes-docs";
import {SiblingPagesButtons} from "../handlers/docs/sibling-pages-buttons";
import {PageListAutoscroll} from "../handlers/docs/page-list-autoscroll";
import {TocActiveTracking} from "../handlers/docs/toc-active-tracking";
import {ScrollableTables} from "../handlers/docs/scrollable-tables";
import {CollapsibleNav} from "../handlers/docs/collapsible-nav";
import {DocsResponsiveNavigation} from "../handlers/docs/responsive-navigation";
import {HeadingAnchors} from "../handlers/docs/heading-anchors";

/**
 * 'Docs' document implementation for HTML documents targeting documentation sites and wikis.
 * This implementation relies on PlainDocument for most functionality.
 */
export class DocsDocument extends PlainDocument {
    getHandlers(): DocumentHandler[] {
        return [
            new PageMarginsDocs(this),
            new SearchFieldFocus(this),
            new SearchField(this),
            new CollapsibleNav(this),
            new DocsResponsiveNavigation(this),
            new SiblingPagesButtons(this),
            new FootnotesDocs(this),
            new PageListAutoscroll(this),
            new TocActiveTracking(this),
            new ScrollableTables(this),
            new HeadingAnchors(this),
        ];
    }
}
