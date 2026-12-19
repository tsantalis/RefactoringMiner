package extension.base.lang.rust;

import java.util.ArrayList;
import java.util.List;

import extension.base.lang.rust.RustParser.Parse;
import extension.base.lang.rust.RustParser.SyntaxError;

/**
 * Builds a syntax tree from nodes and tokens with their text, i.e., the tree of a macro expansion, whose text is made from
 * its tokens. Ported from rust-analyzer crates/syntax/src/syntax_node.rs (MIT OR Apache-2.0), which builds rowan's green tree.
 */
public final class SyntaxTreeBuilder {
	private final StringBuilder text = new StringBuilder();
	private final List<SyntaxError> errors = new ArrayList<>();
	private RustSyntaxNode root;
	private RustSyntaxNode current;

	public void startNode(SyntaxKind kind) {
		RustSyntaxNode node = new RustSyntaxNode(kind, false, text.length(), text.length(), current);
		if(current == null) {
			if(root != null) {
				throw new IllegalStateException("a second root node");
			}
			root = node;
		}
		else {
			current.add(node);
		}
		current = node;
	}

	public void token(SyntaxKind kind, String tokenText) {
		int start = text.length();
		text.append(tokenText);
		current.add(new RustSyntaxNode(kind, true, start, text.length(), current));
	}

	public void finishNode() {
		current.setEnd(text.length());
		current = current.parent();
	}

	/** An error at a UTF-16 offset of the text. */
	public void error(String message, int offset) {
		errors.add(new SyntaxError(message, offset));
	}

	/** The tree; all nodes must be finished. */
	public Parse finish() {
		if(current != null) {
			throw new IllegalStateException("unfinished node " + current.kind());
		}
		return new Parse(root, errors, text.toString());
	}
}
