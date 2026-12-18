@param String name = null
@param boolean docs = false
@param String initialContent = null
@param String mainFile = null
@param boolean pageCounter = false

@if(pageCounter)
.pagemargin {bottomcenter}
    .currentpage

@endif
@if(!docs && name != null)
# ${name}

@endif

@template.creator.gettingstarted(docs = docs, mainFile = mainFile)
@if(!docs)
!(50%)[Quarkdown](image/logo.png)
@else
## Structure

- `_setup.qd`: shared project setup (doctype, theme, functions, margins), automatically applied to every page.
- `_nav.qd`: navigation tree, displayed in the sidebar.
@endif
