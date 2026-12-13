package com.techsupport.toolkit

internal enum class EngineEvidence { Jvm, Android, Pending }

internal fun toolRoute(id:Int) = "tool/$id"

internal val Tool.route: String get() = toolRoute(id)
internal val Tool.vectorIcon: String get() = category.name

internal val Tool.engineEvidence: EngineEvidence
    get() = when {
        process != null -> EngineEvidence.Jvm
        file in setOf(FileSpec.PdfCount,FileSpec.PdfView,FileSpec.ImageCompress,FileSpec.VideoFrame,FileSpec.ImageStudio) ->
            EngineEvidence.Android
        id in fileOperations -> EngineEvidence.Jvm
        id in pdfOperations && pdfOperations[id] !in setOf(FileOperation.PdfText,FileOperation.PdfTxt) -> EngineEvidence.Jvm
        else -> EngineEvidence.Pending
    }

internal val toolByRoute: Map<String,Tool> by lazy {
    tools.associateBy(Tool::route).also { check(it.size==tools.size) { "Duplicate tool routes." } }
}
