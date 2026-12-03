package gr.uom.java.xmi;

//a declaration of a type, i.e., a class, an interface, an enum, or a type alias (typealias Handler = (Event) -> Unit, type Kind = 'a' | 'b'),
//which is moved, renamed and changes its visibility like a class
public interface UMLTypeDeclaration extends AnnotationProvider, LocationInfoProvider {
	//the qualified name, i.e., api.RequirementKind for type RequirementKind = ... in api.ts
	String getName();
	String getNonQualifiedName();
	String getPackageName();
	String getSourceFile();
	//the kind of the declaration, i.e., class, interface, enum or type alias
	String getTypeDeclarationKind();
}
