# File and image revision

The 1.0.1 baseline had 63 registered tools. This revision adds eight file and integrity workflows and thirteen image workflows. The requested inventory remains 150.

## File workspace

ZIP Creator and File Compressor write ZIP or GZIP files to app-private temporary storage and export with Android's document picker or the sharesheet. Duplicate File Finder and File Comparison compare byte counts and SHA-256 digests. File Extension Inspector shows the filename suffix. File Size Analyzer uses a provider's reported size or reads the stream if the size is missing. File Metadata Viewer shows the selected provider's filename, media type, and size when available. File Integrity Checker compares actual file SHA-256 with a supplied reference digest.

ZIP member names are generated with an index and a sanitized filename. Archive creation and hashing stream input in fixed-size chunks, with cancellation checkpoints and a 512 MiB cumulative read limit. The document picker scopes access to selected files. Temporary archives are discarded when the user leaves the workflow.

## Image workspace

The image screen shows the selected source, dimensions, operation controls, and an original/output toggle. The image processors cover resize, crop, rotate, format conversion, watermarking, metadata removal, coordinate-based color picking, pixelation, grayscale, brightness, contrast, flipping, and borders. Source images are sampled to at most 2048 pixels per side before editing. The dimensions shown in the workspace refer to that working image. JPEG exports use a white background for transparent areas.

The dashboard includes an adaptive category grid and quick access to ZIP Creator and Image Resizer. The existing animated splash and its supplied artwork remain part of this build.

PDF merging, ZIP extraction, folder operations, offline OCR, and video trimming are among the pending tools. The verification matrix lists every outstanding ID.
