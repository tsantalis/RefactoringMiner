package extension.base.lang.rust.tt;

import extension.base.lang.rust.Edition;

/**
 * What the range of a span is relative to: a file with its edition, and a syntax node of the file. Ported from rust-analyzer
 * crates/span/src/lib.rs (MIT OR Apache-2.0), where the file and the edition are packed into an EditionedFileId.
 */
public record SpanAnchor(int fileId, Edition edition, ErasedFileAstId astId) {
}
