package extension.base.lang.rust.tt;

import java.util.function.BinaryOperator;

/**
 * A region of code, which links the tokens of a macro expansion to the tokens of its input: ported from rust-analyzer
 * crates/span/src/lib.rs (MIT OR Apache-2.0). The range [start, end) is relative to the anchor, in UTF-16 units (rust-analyzer's
 * are UTF-8 bytes, and are converted where they are compared).
 */
public record Span(int start, int end, SpanAnchor anchor, SyntaxContext ctx) {

	/** The span covering both, if they have the same anchor, this span otherwise. */
	public Span cover(Span other) {
		if(!anchor.equals(other.anchor)) {
			return this;
		}
		return new Span(Math.min(start, other.start), Math.max(end, other.end), anchor, ctx);
	}

	/**
	 * The span covering both, with the anchor and context of the other: a fixup span gives way to the other span, spans with
	 * other anchors are joined by differingAnchor, and spans with other contexts are not joined (null).
	 */
	public Span join(Span other, BinaryOperator<Span> differingAnchor) {
		if(anchor.astId().equals(ErasedFileAstId.FIXUP)) {
			return other;
		}
		if(other.anchor.astId().equals(ErasedFileAstId.FIXUP)) {
			return this;
		}
		if(!anchor.equals(other.anchor)) {
			return differingAnchor.apply(this, other);
		}
		if(!ctx.equals(other.ctx)) {
			//rust-analyzer prefers the non-root context only with its database (feature salsa); without it, as in its tests, None
			return null;
		}
		return new Span(Math.min(start, other.start), Math.max(end, other.end), other.anchor, other.ctx);
	}

	public boolean eqIgnoringCtx(Span other) {
		return anchor.equals(other.anchor) && start == other.start && end == other.end;
	}

	/** The form of `{:#?}` and Display: 1:Root[0000, 0]@0..3#ROOT2024. */
	@Override
	public String toString() {
		return anchor.fileId() + ":" + anchor.astId() + "@" + start + ".." + end + "#" + ctx;
	}
}
