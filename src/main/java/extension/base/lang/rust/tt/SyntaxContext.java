package extension.base.lang.rust.tt;

import extension.base.lang.rust.Edition;

/**
 * The hygiene context of a span: ported from rust-analyzer crates/span/src/hygiene.rs (MIT OR Apache-2.0). rust-analyzer
 * interns the contexts in its database; a root context is the context of the code of a file, one per edition, and the
 * others are made by macro expansions. Here a context is an id with, for a root context, its edition, and the other
 * contexts are made by the expansion (step 7 of documentation/rust-parser-spike.md) with their parent and edition.
 */
public final class SyntaxContext {
	/** The id of the root context of the first edition; the root contexts take the largest ids, one per edition, as in hygiene.rs. */
	private static final int MAX_ROOT_ID = Integer.MAX_VALUE;
	private static final SyntaxContext[] ROOTS = new SyntaxContext[Edition.values().length];
	static {
		for(Edition edition : Edition.values()) {
			ROOTS[edition.ordinal()] = new SyntaxContext(MAX_ROOT_ID - edition.ordinal(), edition, null);
		}
	}

	private final int id;
	private final Edition edition;
	private final SyntaxContext parent;

	private SyntaxContext(int id, Edition edition, SyntaxContext parent) {
		this.id = id;
		this.edition = edition;
		this.parent = parent;
	}

	/** The root context of the code of a file of the edition. */
	public static SyntaxContext root(Edition edition) {
		return ROOTS[edition.ordinal()];
	}

	/** A context made by a macro expansion, with its id (not a root id), its edition and its parent context. */
	public static SyntaxContext of(int id, Edition edition, SyntaxContext parent) {
		if(id >= MAX_ROOT_ID - Edition.values().length + 1) {
			throw new IllegalArgumentException("root context id " + id);
		}
		return new SyntaxContext(id, edition, parent);
	}

	public boolean isRoot() {
		return parent == null;
	}

	public int id() {
		return id;
	}

	public Edition edition() {
		return edition;
	}

	/** The parent context, null for a root context. */
	public SyntaxContext parent() {
		return parent;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof SyntaxContext && ((SyntaxContext)o).id == id;
	}

	@Override
	public int hashCode() {
		return id;
	}

	/** The form of `{:#?}` and Display: ROOT2024 for a root context, the id otherwise. */
	@Override
	public String toString() {
		return isRoot() ? "ROOT" + edition.number() : Integer.toString(id);
	}
}
