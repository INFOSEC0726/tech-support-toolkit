# Architecture

TECH SUPPORT Toolkit is a single Android application with Kotlin processors and Compose workspaces. `MainActivity` holds navigation and local favourites/history preferences. The registry assigns tool IDs, routes and evidence states. Search aliases and category views use that registry.

```mermaid
flowchart LR
  UI[Compose dashboard and workspaces] --> R[Tool registry]
  R --> P[Local processors]
  P --> A[Android document, media, camera and speech APIs]
  P --> J[PDFBox, ZXing, Gson and RE2/J]
  UI --> U[Play update controller]
  A --> S[User-selected documents and scoped exports]
```

Pure processor calls are tested on the JVM. Android tests cover APIs and real exported files where fixtures exist. Workspaces dispatch blocking work to background coroutines and expose progress and errors in Compose. Private cache files stage output before save or share. The launcher is the exported activity; the FileProvider is non-exported and scoped to the share cache.

See [the original technical notes](../ARCHITECTURE.md), [tool coverage](TOOLS.md) and [test evidence](TEST_REPORT.md).
