package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.List;

import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;

/**
 * A method replaced with an accessor of a property, i.e., GetLastVersion() and SetLastVersion(string version) -> LastVersion { get; set; } in C#,
 * fun getName(): String -> val name: String get() = ... in Kotlin, or String getName() of Java -> val name: String get() = ... of Kotlin,
 * and the reverse, an accessor of a property replaced with a method.
 * One refactoring is one method and one accessor. Its body mapper maps the statements of the method to those of the accessor,
 * which the AST diff maps as those of a Move Code.
 */
public class ReplaceMethodWithPropertyRefactoring extends MoveCodeRefactoring {
	private final UMLOperation method;
	private final UMLOperation accessor;
	private final UMLAttribute property;
	private final boolean methodToProperty;

	public ReplaceMethodWithPropertyRefactoring(UMLOperation method, UMLOperation accessor, UMLAttribute property, UMLOperationBodyMapper mapper, boolean methodToProperty) {
		super(methodToProperty ? method : accessor, methodToProperty ? accessor : method, mapper, Type.MOVE_FROM_REMOVED_TO_ADDED);
		this.method = method;
		this.accessor = accessor;
		this.property = property;
		this.methodToProperty = methodToProperty;
	}

	public UMLOperation getMethod() {
		return method;
	}

	public UMLOperation getAccessor() {
		return accessor;
	}

	public UMLAttribute getProperty() {
		return property;
	}

	public boolean isMethodToProperty() {
		return methodToProperty;
	}

	public boolean isGetter() {
		return property.getCustomGetter().isPresent() && property.getCustomGetter().get().equals(accessor);
	}

	@Override
	public RefactoringType getRefactoringType() {
		return methodToProperty ? RefactoringType.REPLACE_METHOD_WITH_PROPERTY : RefactoringType.REPLACE_PROPERTY_WITH_METHOD;
	}

	@Override
	public String getName() {
		return getRefactoringType().getDisplayName();
	}

	@Override
	public String toString() {
		return toString(Refactoring.Decorator.PLAIN);
	}

	@Override
	public String toHTMLString() {
		return toString(Refactoring.Decorator.HTML);
	}

	@Override
	public String toMarkupString() {
		return toString(Refactoring.Decorator.MARKUP);
	}

	//Replace Method With Property public GetLastVersion() : string with getter of property public LastVersion : string in class KRTQuestToolsSettings,
	//Replace Property With Method getter of property public LastVersion : string with public GetLastVersion() : string in class KRTQuestToolsSettings
	private String toString(Refactoring.Decorator decorator) {
		String methodDescription = code(method.toQualifiedString(), decorator);
		String accessorDescription = (isGetter() ? "getter" : "setter") + " of property " + code(property.toQualifiedString(), decorator);
		StringBuilder sb = new StringBuilder();
		sb.append(decorator.BOLD_OPEN).append(getName()).append(decorator.BOLD_CLOSE).append("\t");
		sb.append(methodToProperty ? methodDescription : accessorDescription);
		sb.append(" with ");
		sb.append(methodToProperty ? accessorDescription : methodDescription);
		sb.append(" in class ");
		sb.append(decorator.LINK_OPEN).append(property.getClassName()).append(decorator.LINK_CLOSE);
		return sb.toString();
	}

	private static String code(String codeElement, Refactoring.Decorator decorator) {
		if(decorator.equals(Refactoring.Decorator.HTML)) {
			codeElement = codeElement.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
		}
		return decorator.CODE_OPEN + codeElement + decorator.CODE_CLOSE;
	}

	@Override
	public List<CodeRange> leftSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		if(methodToProperty) {
			ranges.add(method.codeRange().setDescription("original method declaration").setCodeElement(method.toString()));
		}
		else {
			ranges.add(property.codeRange().setDescription("original property declaration").setCodeElement(property.toString()));
			ranges.add(accessor.codeRange().setDescription("original accessor declaration").setCodeElement(accessor.toString()));
		}
		for(AbstractCodeFragment fragment : getMovedCodeFragmentsFromSourceOperation()) {
			ranges.add(fragment.codeRange().setDescription("statement of the original " + (methodToProperty ? "method" : "accessor")));
		}
		return ranges;
	}

	@Override
	public List<CodeRange> rightSide() {
		List<CodeRange> ranges = new ArrayList<CodeRange>();
		if(methodToProperty) {
			ranges.add(property.codeRange().setDescription("property declaration").setCodeElement(property.toString()));
			ranges.add(accessor.codeRange().setDescription("accessor declaration").setCodeElement(accessor.toString()));
		}
		else {
			ranges.add(method.codeRange().setDescription("method declaration").setCodeElement(method.toString()));
		}
		for(AbstractCodeFragment fragment : getMovedCodeFragmentsToTargetOperation()) {
			ranges.add(fragment.codeRange().setDescription("statement of the " + (methodToProperty ? "accessor" : "method")));
		}
		return ranges;
	}
}
