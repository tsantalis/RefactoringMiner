package extension.base.lang.rust.mbe;

import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.tt.Span;

/** An error of a macro expansion, at a span. Ported from rust-analyzer crates/mbe/src/lib.rs (MIT OR Apache-2.0). */
public record ExpandError(Span span, Kind kind, String detail) {
	public enum Kind {
		BINDING_ERROR("BindingError"), UNRESOLVED_BINDING("UnresolvedBinding"), LEFTOVER_TOKENS("LeftoverTokens"),
		LIMIT_EXCEEDED("LimitExceeded"), NO_MATCHING_RULE("NoMatchingRule"), UNEXPECTED_TOKEN("UnexpectedToken");

		private final String debugName;

		Kind(String debugName) {
			this.debugName = debugName;
		}
	}

	static ExpandError of(Span span, Kind kind) {
		return new ExpandError(span, kind, null);
	}

	static ExpandError bindingError(Span span, String message) {
		return new ExpandError(span, Kind.BINDING_ERROR, message);
	}

	static ExpandError unresolvedBinding(Span span, String name) {
		return new ExpandError(span, Kind.UNRESOLVED_BINDING, name);
	}

	/** The message (Display). */
	@Override
	public String toString() {
		switch(kind) {
		case NO_MATCHING_RULE: return "no rule matches input tokens";
		case UNEXPECTED_TOKEN: return "unexpected token in input";
		case BINDING_ERROR: return detail;
		case UNRESOLVED_BINDING: return "could not find binding " + detail;
		case LIMIT_EXCEEDED: return "Expand exceed limit";
		default: return "leftover tokens";
		}
	}

	/** rust-analyzer's pretty debug form ({:#?}). */
	public String debug() {
		StringBuilder sb = new StringBuilder("ExpandError {\n    inner: (\n        ").append(span).append(",\n        ").append(kind.debugName);
		if(detail != null) {
			sb.append("(\n            ").append(RustParser.debugString(detail)).append(",\n        )");
		}
		return sb.append(",\n    ),\n}").toString();
	}
}
