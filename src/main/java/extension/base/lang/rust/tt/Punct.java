package extension.base.lang.rust.tt;

/** A punctuation character, with its spacing; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public record Punct(char ch, Spacing spacing, Span span) implements Leaf {
	public Punct withSpacing(Spacing spacing) {
		return new Punct(ch, spacing, span);
	}

	@Override
	public String toString() {
		return String.valueOf(ch);
	}

	@Override
	public String debug() {
		return "PUNCT   " + ch + " [" + (spacing == Spacing.ALONE ? "alone" : "joint") + "] " + span;
	}
}
