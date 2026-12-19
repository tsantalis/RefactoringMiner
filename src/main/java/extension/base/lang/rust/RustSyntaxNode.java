package extension.base.lang.rust;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A node or token of the lossless Rust syntax tree, with UTF-16 offsets of the text. Tokens have no children. */
public final class RustSyntaxNode {
	private final SyntaxKind kind;
	private final boolean token;
	private final int start;
	private int end;
	private final RustSyntaxNode parent;
	private List<RustSyntaxNode> children;
	/** The index of the node among the children of its parent. */
	private int index;

	RustSyntaxNode(SyntaxKind kind, boolean token, int start, int end, RustSyntaxNode parent) {
		this.kind = kind;
		this.token = token;
		this.start = start;
		this.end = end;
		this.parent = parent;
	}

	public SyntaxKind kind() {
		return kind;
	}

	public boolean isToken() {
		return token;
	}

	public int start() {
		return start;
	}

	public int end() {
		return end;
	}

	public RustSyntaxNode parent() {
		return parent;
	}

	public List<RustSyntaxNode> children() {
		return children == null ? Collections.emptyList() : children;
	}

	void add(RustSyntaxNode child) {
		if(children == null) {
			children = new ArrayList<>(4);
		}
		child.index = children.size();
		children.add(child);
	}

	/** The next sibling, null if the node is the last child or the root. */
	public RustSyntaxNode nextSibling() {
		if(parent == null || index + 1 >= parent.children.size()) {
			return null;
		}
		return parent.children.get(index + 1);
	}

	/** The previous sibling, null if the node is the first child or the root. */
	public RustSyntaxNode prevSibling() {
		if(parent == null || index == 0) {
			return null;
		}
		return parent.children.get(index - 1);
	}

	public RustSyntaxNode firstChild() {
		return children == null || children.isEmpty() ? null : children.get(0);
	}

	public RustSyntaxNode lastChild() {
		return children == null || children.isEmpty() ? null : children.get(children.size() - 1);
	}

	/** The first token of the node (the token itself for a token), null for a node without tokens. */
	public RustSyntaxNode firstToken() {
		if(token) {
			return this;
		}
		for(RustSyntaxNode child : children()) {
			RustSyntaxNode first = child.firstToken();
			if(first != null) {
				return first;
			}
		}
		return null;
	}

	/** The last token of the node (the token itself for a token), null for a node without tokens. */
	public RustSyntaxNode lastToken() {
		if(token) {
			return this;
		}
		List<RustSyntaxNode> list = children();
		for(int i = list.size() - 1; i >= 0; i--) {
			RustSyntaxNode last = list.get(i).lastToken();
			if(last != null) {
				return last;
			}
		}
		return null;
	}

	/** The token after this node in the tree (trivia included), null at the end: rowan's next_token. */
	public RustSyntaxNode nextToken() {
		for(RustSyntaxNode node = this; node != null; node = node.parent) {
			for(RustSyntaxNode sibling = node.nextSibling(); sibling != null; sibling = sibling.nextSibling()) {
				RustSyntaxNode first = sibling.firstToken();
				if(first != null) {
					return first;
				}
			}
		}
		return null;
	}

	/** The token before this node in the tree (trivia included), null at the start: rowan's prev_token. */
	public RustSyntaxNode prevToken() {
		for(RustSyntaxNode node = this; node != null; node = node.parent) {
			for(RustSyntaxNode sibling = node.prevSibling(); sibling != null; sibling = sibling.prevSibling()) {
				RustSyntaxNode last = sibling.lastToken();
				if(last != null) {
					return last;
				}
			}
		}
		return null;
	}

	void setEnd(int end) {
		this.end = end;
	}

	@Override
	public String toString() {
		return kind + "@" + start + ".." + end;
	}
}
