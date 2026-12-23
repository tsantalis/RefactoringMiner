package gr.uom.java.xmi;

import java.util.List;

/**
 * Wrapper for constructor types in TypeScript, i.e., the function types called with new.
 * Examples of constructor types:
 * new (...args: any[]) => DocumentData
 * abstract new () => object
 * It is not equal to the function type with the same parameter and return types.
 */
public class ConstructorType extends FunctionType {

	public ConstructorType(UMLType returnType, List<UMLType> parameterList) {
		super(returnType, parameterList);
	}

	@Override
	String keyword() {
		return "new ";
	}
}
