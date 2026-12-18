@param String name = null
@param String initialContent = null

@if(name != null)
.docname {${name}}
@endif
@if(name != null && initialContent != null)
${""}
@endif
@if(initialContent != null)
${initialContent}
@endif
