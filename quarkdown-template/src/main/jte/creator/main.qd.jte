@param String name = null
@param String description = null
@param java.util.List<String> keywords = java.util.Collections.emptyList()
@param java.util.List<String> authors = java.util.Collections.emptyList()
@param String type = null
@param boolean docs = false
@param String lang = null
@param boolean theme = false
@param String colorTheme = null
@param String layoutTheme = null
@param java.util.List<String> includes = java.util.Collections.emptyList()
@param String initialContent = null

@if(name != null)
.docname {${name}}
@endif
@if(description != null)
.docdescription {${description}}
@endif
@if(type != null)
.doctype {${type}}
@endif
@if(lang != null)
.doclang {${lang}}
@endif
@if(theme)
.theme@if(colorTheme != null) {${colorTheme}}@endif@if(layoutTheme != null) layout:{${layoutTheme}}@endif
@endif
@for(String item : includes)
.include {${item}}
@endfor
@if(!keywords.isEmpty())
${""}
.dockeywords
@for(String item : keywords)
${"  "}- ${item}
@endfor
@endif
@if(!authors.isEmpty())
${""}
.docauthors
@for(String item : authors)
${"  "}- ${item}
@endfor
@endif
@if(docs)
${""}
.htmloptions baseurl:{https://example.com/docs}
@endif
@if(docs && name != null)
${""}
.extend {document}
    content:
    .ifnot {.docname::equals {${name}}}
        .htmloptions title:{.docname | ${name}}

    .super
        .pagemargin {topleft}
            [${name}](@)

        .content
@endif
@if(initialContent != null)
${""}
${initialContent}
@endif
