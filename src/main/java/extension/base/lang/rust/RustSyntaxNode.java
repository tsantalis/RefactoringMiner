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
		children.add(child);
	}

	void setEnd(int end) {
		this.end = end;
	}

	@Override
	public String toString() {
		return kind + "@" + start + ".." + end;
	}
}
