package extension.base.lang.rust.mbe;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import extension.base.lang.rust.mbe.MetaTemplate.MetaVarKind;
import extension.base.lang.rust.tt.TokenTreesView;
import extension.base.lang.rust.tt.TopSubtree;

/**
 * The bindings of the metavariables of a matched pattern: a metavariable maps to a fragment, or, in a repetition, to the list of
 * the bindings of each round (nested as deep as the repetitions). Ported from rust-analyzer crates/mbe/src/expander.rs (MIT OR
 * Apache-2.0).
 */
final class Bindings {
	final Map<String, Binding> inner = new HashMap<>();

	sealed interface Binding {
	}

	record FragmentBinding(Fragment fragment) implements Binding {
	}

	/** The bindings of the rounds of a repetition; mutable while the bindings are built. */
	record Nested(List<Binding> bindings) implements Binding {
	}

	/** A metavariable of a repetition that matched no round. */
	record Empty() implements Binding {
	}

	/** A metavariable that failed to match, transcribed with a default. */
	record Missing(MetaVarKind kind) implements Binding {
	}

	enum TokensOrigin {
		RAW, AST
	}

	sealed interface Fragment {
		boolean isEmpty();
	}

	/** An optional fragment (a $vis) that matched nothing. */
	record EmptyFragment() implements Fragment {
		public boolean isEmpty() {
			return true;
		}
	}

	/** Token fragments are copied into the output. */
	record Tokens(TokenTreesView tree, TokensOrigin origin) implements Fragment {
		public boolean isEmpty() {
			return tree.len() == 0;
		}
	}

	/** An expression, put in parentheses in the output to keep its precedence. */
	record Expr(TokenTreesView tree) implements Fragment {
		public boolean isEmpty() {
			return tree.len() == 0;
		}
	}

	/** A path, which gets :: before its generic arguments in the output, as a type path may lack it. */
	record Path(TokenTreesView tree) implements Fragment {
		public boolean isEmpty() {
			return tree.len() == 0;
		}
	}

	record TokensOwned(TopSubtree tree) implements Fragment {
		public boolean isEmpty() {
			return false;
		}
	}

	static final Fragment EMPTY_FRAGMENT = new EmptyFragment();
	static final Binding EMPTY = new Empty();
}
