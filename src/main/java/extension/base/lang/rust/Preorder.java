package extension.base.lang.rust;

/**
 * The preorder walk over the nodes and tokens of a subtree, with an event when an element is entered and when it is left
 * (tokens too): ported from rowan's PreorderWithTokens (MIT OR Apache-2.0), used by rust-analyzer's syntax crate.
 */
public final class Preorder {
	/** Entering or leaving a node or token. */
	public record WalkEvent(boolean enter, RustSyntaxNode element) {
	}

	private final RustSyntaxNode start;
	private WalkEvent next;

	public Preorder(RustSyntaxNode start) {
		this.start = start;
		this.next = new WalkEvent(true, start);
	}

	/** The next event, null at the end of the walk. */
	public WalkEvent next() {
		WalkEvent current = next;
		if(current == null) {
			return null;
		}
		RustSyntaxNode element = current.element;
		if(current.enter) {
			RustSyntaxNode firstChild = element.isToken() ? null : element.firstChild();
			next = firstChild != null ? new WalkEvent(true, firstChild) : new WalkEvent(false, element);
		}
		else if(element == start) {
			next = null;
		}
		else {
			RustSyntaxNode sibling = element.nextSibling();
			if(sibling != null) {
				next = new WalkEvent(true, sibling);
			}
			else {
				next = element.parent() != null ? new WalkEvent(false, element.parent()) : null;
			}
		}
		return current;
	}

	/** Skips the children of the node just entered: the next event leaves it. */
	public void skipSubtree() {
		if(next == null) {
			return;
		}
		if(next.enter) {
			next = new WalkEvent(false, next.element.parent());
		}
	}
}
