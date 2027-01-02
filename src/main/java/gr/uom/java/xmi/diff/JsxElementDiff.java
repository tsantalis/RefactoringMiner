package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.tuple.Pair;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.decomposition.JsxElement;
import gr.uom.java.xmi.decomposition.JsxElement.JsxAttribute;
import gr.uom.java.xmi.decomposition.JsxElement.JsxChild;

/**
 * The difference between two JSX elements: the attributes are paired by name (common, changed value, removed, added),
 * and the children in order, i.e., the identical children in their longest common subsequence,
 * and between them the nested elements with the same tag (compared recursively) and the other children by position,
 * where the children of an element added or removed around them are compared in place of it.
 */
public class JsxElementDiff {
	private final JsxElement element1;
	private final JsxElement element2;
	private final List<Pair<JsxAttribute, JsxAttribute>> commonAttributes = new ArrayList<>();
	private final List<Pair<JsxAttribute, JsxAttribute>> changedAttributes = new ArrayList<>();
	private final List<JsxAttribute> removedAttributes = new ArrayList<>();
	private final List<JsxAttribute> addedAttributes = new ArrayList<>();
	private final List<Pair<JsxChild, JsxChild>> commonChildren = new ArrayList<>();
	private final List<Pair<JsxChild, JsxChild>> changedChildren = new ArrayList<>();
	private final List<JsxElementDiff> childElementDiffs = new ArrayList<>();
	private final List<JsxChild> removedChildren = new ArrayList<>();
	private final List<JsxChild> addedChildren = new ArrayList<>();
	//the elements around children of the other element, i.e., <View style={content}> added around the unchanged <View style={header}>
	private final List<JsxElement> removedWrappers = new ArrayList<>();
	private final List<JsxElement> addedWrappers = new ArrayList<>();

	public JsxElementDiff(JsxElement element1, JsxElement element2) {
		this.element1 = element1;
		this.element2 = element2;
		diffAttributes();
		diffChildren();
	}

	private void diffAttributes() {
		Map<String, JsxAttribute> attributes2 = new LinkedHashMap<>();
		for(JsxAttribute attribute2 : element2.getAttributes()) {
			attributes2.putIfAbsent(key(attribute2), attribute2);
		}
		for(JsxAttribute attribute1 : element1.getAttributes()) {
			JsxAttribute attribute2 = attributes2.remove(key(attribute1));
			if(attribute2 == null)
				removedAttributes.add(attribute1);
			else if(attribute1.equals(attribute2))
				commonAttributes.add(Pair.of(attribute1, attribute2));
			else
				changedAttributes.add(Pair.of(attribute1, attribute2));
		}
		addedAttributes.addAll(attributes2.values());
	}

	//the attributes are paired by name, and the spread attributes by their expression
	private static String key(JsxAttribute attribute) {
		return attribute.spread() ? "{..." + attribute.name() + "}" : attribute.name();
	}

	private void diffChildren() {
		List<JsxChild> children1 = withoutWrappers(element1.getChildren(), element2.getChildren(), removedWrappers);
		List<JsxChild> children2 = withoutWrappers(element2.getChildren(), element1.getChildren(), addedWrappers);
		int[][] lcs = new int[children1.size() + 1][children2.size() + 1];
		for(int i = children1.size() - 1; i >= 0; i--) {
			for(int j = children2.size() - 1; j >= 0; j--) {
				lcs[i][j] = children1.get(i).string().equals(children2.get(j).string()) ? lcs[i + 1][j + 1] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
			}
		}
		int i = 0, j = 0, gapStart1 = 0, gapStart2 = 0;
		while(i < children1.size() && j < children2.size()) {
			if(children1.get(i).string().equals(children2.get(j).string())) {
				diffGap(children1.subList(gapStart1, i), children2.subList(gapStart2, j));
				commonChildren.add(Pair.of(children1.get(i), children2.get(j)));
				i++;
				j++;
				gapStart1 = i;
				gapStart2 = j;
			}
			else if(lcs[i + 1][j] >= lcs[i][j + 1]) {
				i++;
			}
			else {
				j++;
			}
		}
		diffGap(children1.subList(gapStart1, children1.size()), children2.subList(gapStart2, children2.size()));
	}

	//the children, where each element wrapping a child of the other element is replaced with its own children, i.e., the children of PopupTemplate
	//<Pressable style={card}><View style={content}><View style={header}>...</View>{renderBody()}</View></Pressable> compared with the original
	//<Pressable style={card}><View style={header}>...</View>...</Pressable>
	private static List<JsxChild> withoutWrappers(List<JsxChild> children, List<JsxChild> otherChildren, List<JsxElement> wrappers) {
		List<JsxChild> unwrapped = new ArrayList<>();
		for(JsxChild child : children) {
			if(child.isElement() && !containsSameElement(otherChildren, child) && child.element().getChildren().stream()
					.anyMatch(nested -> containsSameElement(otherChildren, nested) && !containsSameElement(children, nested))) {
				wrappers.add(child.element());
				unwrapped.addAll(child.element().getChildren());
			}
			else {
				unwrapped.add(child);
			}
		}
		return unwrapped;
	}

	//an element with the same tag and attributes, or an identical element when it has no attributes, regardless of the changes in its children
	private static boolean containsSameElement(List<JsxChild> children, JsxChild child) {
		return child.isElement() && children.stream().anyMatch(other -> other.isElement() && (other.string().equals(child.string()) ||
				(!child.element().getAttributes().isEmpty() && other.element().getTag().equals(child.element().getTag()) &&
				other.element().getAttributes().equals(child.element().getAttributes()))));
	}

	//the changed children between two identical ones: the nested elements with the same tag, then the other children by position when equally many
	private void diffGap(List<JsxChild> gap1, List<JsxChild> gap2) {
		List<JsxChild> remaining1 = new ArrayList<>(gap1);
		List<JsxChild> remaining2 = new ArrayList<>(gap2);
		diffElements(gap1.stream().filter(JsxChild::isElement).toList(), gap2.stream().filter(JsxChild::isElement).toList());
		remaining1.removeIf(c -> changedChildren.stream().anyMatch(pair -> pair.getLeft() == c));
		remaining2.removeIf(c -> changedChildren.stream().anyMatch(pair -> pair.getRight() == c));
		List<JsxChild> others1 = remaining1.stream().filter(c -> !c.isElement()).toList();
		List<JsxChild> others2 = remaining2.stream().filter(c -> !c.isElement()).toList();
		if(others1.size() == others2.size()) {
			for(int k = 0; k < others1.size(); k++) {
				changedChildren.add(Pair.of(others1.get(k), others2.get(k)));
			}
			remaining1.removeIf(c -> others1.stream().anyMatch(o -> o == c));
			remaining2.removeIf(c -> others2.stream().anyMatch(o -> o == c));
		}
		removedChildren.addAll(remaining1);
		addedChildren.addAll(remaining2);
	}

	//the nested elements with the same tag, paired in the order having the most parts in common, i.e., the original <Text>Appearance</Text> and <Text>Account</Text>
	//compared with the remaining <Text>Account</Text> (soen390-commit-and-pray 5f98a8aa)
	private void diffElements(List<JsxChild> elements1, List<JsxChild> elements2) {
		JsxElementDiff[][] diffs = new JsxElementDiff[elements1.size()][elements2.size()];
		int[][] commonParts = new int[elements1.size() + 1][elements2.size() + 1];
		for(int i = elements1.size() - 1; i >= 0; i--) {
			for(int j = elements2.size() - 1; j >= 0; j--) {
				commonParts[i][j] = Math.max(commonParts[i + 1][j], commonParts[i][j + 1]);
				if(elements1.get(i).element().getTag().equals(elements2.get(j).element().getTag())) {
					diffs[i][j] = new JsxElementDiff(elements1.get(i).element(), elements2.get(j).element());
					commonParts[i][j] = Math.max(commonParts[i][j], diffs[i][j].commonParts() + commonParts[i + 1][j + 1]);
				}
			}
		}
		int i = 0, j = 0;
		while(i < elements1.size() && j < elements2.size()) {
			if(diffs[i][j] != null && commonParts[i][j] == diffs[i][j].commonParts() + commonParts[i + 1][j + 1]) {
				changedChildren.add(Pair.of(elements1.get(i), elements2.get(j)));
				childElementDiffs.add(diffs[i][j]);
				i++;
				j++;
			}
			else if(commonParts[i][j] == commonParts[i][j + 1]) {
				j++;
			}
			else {
				i++;
			}
		}
	}

	//the elements are counterparts when they have the same tag, or a renamed tag with at least half of their attributes and children in common
	public boolean isCounterpart() {
		if(element1.getTag().equals(element2.getTag()))
			return true;
		int common = commonAttributes.size() + commonChildren.size();
		int parts = Math.max(element1.getAttributes().size() + element1.getChildren().size(), element2.getAttributes().size() + element2.getChildren().size());
		return common > 0 && 2*common >= parts;
	}

	//the parts of an element are its tag, its attributes, and the parts of its children
	public int commonParts() {
		return (isTagChanged() ? 0 : 1) + commonAttributes.size() + parts(commonChildren.stream().map(Pair::getRight).toList()) +
				childElementDiffs.stream().mapToInt(JsxElementDiff::commonParts).sum();
	}

	public int addedParts() {
		return (isTagChanged() ? 1 : 0) + changedAttributes.size() + addedAttributes.size() + changedExpressions() + parts(addedChildren) + wrapperParts(addedWrappers) +
				childElementDiffs.stream().mapToInt(JsxElementDiff::addedParts).sum();
	}

	public int removedParts() {
		return (isTagChanged() ? 1 : 0) + changedAttributes.size() + removedAttributes.size() + changedExpressions() + parts(removedChildren) + wrapperParts(removedWrappers) +
				childElementDiffs.stream().mapToInt(JsxElementDiff::removedParts).sum();
	}

	//the nested elements with a counterpart having more in common than added, each of which corresponds to a mapped statement
	public int matchedNestedElements() {
		int matched = elements(commonChildren.stream().map(Pair::getRight).toList());
		for(JsxElementDiff childDiff : childElementDiffs) {
			matched += childDiff.matchedNestedElements() + (childDiff.hasMoreCommonThanAddedParts() ? 1 : 0);
		}
		return matched;
	}

	private static int elements(List<JsxChild> children) {
		return children.stream().filter(JsxChild::isElement).mapToInt(child -> 1 + elements(child.element().getChildren())).sum();
	}

	//the element at the location has no counterpart, as it is in a removed child or in a changed expression
	public boolean isRemoved(LocationInfo location) {
		return removedChildren.stream().anyMatch(child -> child.location().subsumes(location)) ||
				removedWrappers.stream().anyMatch(wrapper -> wrapper.getLocationInfo().equals(location)) ||
				changedChildren.stream().anyMatch(pair -> !pair.getLeft().isElement() && pair.getLeft().location().subsumes(location)) ||
				childElementDiffs.stream().anyMatch(childDiff -> childDiff.isRemoved(location));
	}

	//the values in place of other values in the original element, i.e., dotColor for style={{ backgroundColor: '#4CAF50' }} -> style={{ backgroundColor: dotColor }}
	public List<String> changedValues() {
		List<String> values = new ArrayList<>();
		for(Pair<JsxAttribute, JsxAttribute> pair : changedAttributes)
			if(pair.getRight().value() != null)
				values.add(pair.getRight().value());
		for(Pair<JsxChild, JsxChild> pair : changedChildren)
			if(!pair.getRight().isElement())
				values.add(pair.getRight().string());
		for(JsxElementDiff childDiff : childElementDiffs)
			values.addAll(childDiff.changedValues());
		return values;
	}

	private int changedExpressions() {
		return changedChildren.size() - childElementDiffs.size();
	}

	private static int parts(List<JsxChild> children) {
		return children.stream().mapToInt(child -> child.isElement() ? parts(child.element()) : 1).sum();
	}

	private static int wrapperParts(List<JsxElement> wrappers) {
		return wrappers.stream().mapToInt(wrapper -> 1 + wrapper.getAttributes().size()).sum();
	}

	private static int parts(JsxElement element) {
		return 1 + element.getAttributes().size() + parts(element.getChildren());
	}

	//the tag alone is no evidence that the elements are related, i.e., <View>{children}</View>
	public boolean hasMoreCommonThanAddedParts() {
		int commonParts = commonParts();
		return commonParts > 1 && commonParts > addedParts();
	}

	//the locations of the corresponding attributes, and of the children which are not elements
	public List<Pair<LocationInfo, LocationInfo>> pairedExpressions() {
		List<Pair<LocationInfo, LocationInfo>> expressions = new ArrayList<>();
		for(List<Pair<JsxAttribute, JsxAttribute>> attributes : List.of(commonAttributes, changedAttributes))
			for(Pair<JsxAttribute, JsxAttribute> pair : attributes)
				expressions.add(Pair.of(pair.getLeft().location(), pair.getRight().location()));
		for(Pair<JsxChild, JsxChild> pair : commonChildren) {
			if(pair.getLeft().isElement() && pair.getRight().isElement())
				expressions.addAll(new JsxElementDiff(pair.getLeft().element(), pair.getRight().element()).pairedExpressions());
			else
				expressions.add(Pair.of(pair.getLeft().location(), pair.getRight().location()));
		}
		for(Pair<JsxChild, JsxChild> pair : changedChildren)
			if(!pair.getLeft().isElement())
				expressions.add(Pair.of(pair.getLeft().location(), pair.getRight().location()));
		for(JsxElementDiff childDiff : childElementDiffs)
			expressions.addAll(childDiff.pairedExpressions());
		return expressions;
	}

	public boolean isTagChanged() {
		return !element1.getTag().equals(element2.getTag());
	}

	public boolean isEmpty() {
		return !isTagChanged() && changedAttributes.isEmpty() && removedAttributes.isEmpty() && addedAttributes.isEmpty() &&
				changedChildren.isEmpty() && removedChildren.isEmpty() && addedChildren.isEmpty() && removedWrappers.isEmpty() && addedWrappers.isEmpty();
	}

	public JsxElement getElement1() {
		return element1;
	}

	public JsxElement getElement2() {
		return element2;
	}

	public List<Pair<JsxAttribute, JsxAttribute>> getCommonAttributes() {
		return commonAttributes;
	}

	public List<Pair<JsxAttribute, JsxAttribute>> getChangedAttributes() {
		return changedAttributes;
	}

	public List<JsxAttribute> getRemovedAttributes() {
		return removedAttributes;
	}

	public List<JsxAttribute> getAddedAttributes() {
		return addedAttributes;
	}

	public List<Pair<JsxChild, JsxChild>> getCommonChildren() {
		return commonChildren;
	}

	public List<Pair<JsxChild, JsxChild>> getChangedChildren() {
		return changedChildren;
	}

	public List<JsxElementDiff> getChildElementDiffs() {
		return childElementDiffs;
	}

	public List<JsxChild> getRemovedChildren() {
		return removedChildren;
	}

	public List<JsxChild> getAddedChildren() {
		return addedChildren;
	}

	public List<JsxElement> getAddedWrappers() {
		return addedWrappers;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("<").append(element1.getTag()).append(">");
		if(isTagChanged())
			sb.append(" -> <").append(element2.getTag()).append(">");
		for(Pair<JsxAttribute, JsxAttribute> pair : changedAttributes)
			sb.append("\n  changed attribute ").append(pair.getLeft()).append(" -> ").append(pair.getRight());
		for(JsxAttribute attribute : removedAttributes)
			sb.append("\n  removed attribute ").append(attribute);
		for(JsxAttribute attribute : addedAttributes)
			sb.append("\n  added attribute ").append(attribute);
		for(JsxElementDiff diff : childElementDiffs)
			if(!diff.isEmpty())
				sb.append("\n  child ").append(diff.toString().replace("\n", "\n  "));
		for(Pair<JsxChild, JsxChild> pair : changedChildren)
			if(!pair.getLeft().isElement())
				sb.append("\n  changed child ").append(pair.getLeft()).append(" -> ").append(pair.getRight());
		for(JsxElement wrapper : removedWrappers)
			sb.append("\n  removed wrapper <").append(wrapper.getTag()).append(">");
		for(JsxElement wrapper : addedWrappers)
			sb.append("\n  added wrapper <").append(wrapper.getTag()).append(">");
		for(JsxChild child : removedChildren)
			sb.append("\n  removed child ").append(child);
		for(JsxChild child : addedChildren)
			sb.append("\n  added child ").append(child);
		return sb.toString();
	}
}
