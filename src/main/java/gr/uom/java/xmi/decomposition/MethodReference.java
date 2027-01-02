package gr.uom.java.xmi.decomposition;

import org.eclipse.cdt.core.dom.ast.IASTName;
import static gr.uom.java.xmi.decomposition.Visitor.stringify;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.ExpressionMethodReference;
import org.eclipse.jdt.core.dom.SuperMethodReference;
import org.eclipse.jdt.core.dom.Type;
import org.eclipse.jdt.core.dom.TypeMethodReference;
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression;
import org.jetbrains.kotlin.psi.KtFile;

import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;

public class MethodReference extends AbstractCall {
	private String methodName;
	private volatile int hashCode = 0;
	
	public MethodReference(CompilationUnit cu, String sourceFolder, String filePath, ExpressionMethodReference reference, VariableDeclarationContainer container, String javaFileContent) {
		super(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE, container);
		this.methodName = reference.getName().getIdentifier();
		this.expression = stringify(reference.getExpression());
		this.arguments = new ArrayList<String>();
		List<Type> typeArgs = reference.typeArguments();
		for(Type typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, typeArg, 0, javaFileContent));
		}
	}
	
	public MethodReference(CompilationUnit cu, String sourceFolder, String filePath, SuperMethodReference reference, VariableDeclarationContainer container, String javaFileContent) {
		super(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE, container);
		this.methodName = reference.getName().getIdentifier();
		this.arguments = new ArrayList<String>();
		List<Type> typeArgs = reference.typeArguments();
		for(Type typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, typeArg, 0, javaFileContent));
		}
		if(reference.getQualifier() != null) {
			this.expression = reference.getQualifier().getFullyQualifiedName() + ".super";
		}
		else {
			this.expression = "super";
		}
	}
	
	public MethodReference(CompilationUnit cu, String sourceFolder, String filePath, TypeMethodReference reference, VariableDeclarationContainer container, String javaFileContent) {
		super(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE, container);
		this.methodName = reference.getName().getIdentifier();
		this.expression = UMLType.extractTypeObject(cu, sourceFolder, filePath, reference.getType(), 0, javaFileContent).toQualifiedString();
		this.arguments = new ArrayList<String>();
		List<Type> typeArgs = reference.typeArguments();
		for(Type typeArg : typeArgs) {
			addTypeArgument(UMLType.extractTypeObject(cu, sourceFolder, filePath, typeArg, 0, javaFileContent));
		}
	}

	public MethodReference(KtFile cu, String sourceFolder, String filePath, KtCallableReferenceExpression reference, VariableDeclarationContainer container, String fileContent) {
		super(cu, sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE, container);
		this.methodName = reference.getCallableReference().getReferencedName();
		this.arguments = new ArrayList<String>();
	}

	//a function passed by its name, i.e., handleStop or this.handleStop in <Draggable onStop={handleStop} />
	public MethodReference(String sourceFolder, String filePath, ISwc4jAst reference, String methodName, String expression, VariableDeclarationContainer container, String fileContent) {
		super(sourceFolder, filePath, reference, CodeElementType.METHOD_REFERENCE, container, fileContent);
		this.methodName = methodName;
		this.expression = expression;
		this.arguments = new ArrayList<String>();
	}

	//a C/C++ function passed by its name, i.e., thread_stack_free_rcu in call_rcu(rh, thread_stack_free_rcu)
	public MethodReference(String sourceFolder, String filePath, IASTName functionName, String fileContent) {
		super(functionName.toString(), new LocationInfo(sourceFolder, filePath, functionName, CodeElementType.METHOD_REFERENCE, fileContent));
		this.methodName = functionName.toString();
		this.arguments = new ArrayList<String>();
	}

	//a Rust function passed by its name or path, i.e., is_unmatched_paren in error.is_some_and(is_unmatched_paren)
	public MethodReference(String text, LocationInfo locationInfo, VariableDeclarationContainer container, String methodName, String expression) {
		super(text, locationInfo);
		this.container = container;
		this.methodName = methodName;
		this.expression = expression;
		this.arguments = new ArrayList<String>();
	}

	//a pytest fixture requested by a parameter with its name, i.e., _migrated_template in def database_url(_migrated_template: str)
	public MethodReference(VariableDeclaration fixtureParameter) {
		super(fixtureParameter.getLocationInfo());
		this.methodName = fixtureParameter.getVariableName();
		this.arguments = new ArrayList<String>();
	}

	public String getMethodName() {
		return methodName;
	}

	@Override
	public boolean identicalName(AbstractCall call) {
		return getMethodName().equals(call.getName());
	}

	@Override
	public String getName() {
		return getMethodName();
	}

	@Override
	public double normalizedNameDistance(AbstractCall call) {
		String s1 = getMethodName().toLowerCase();
		String s2 = call.getName().toLowerCase();
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	private MethodReference(LocationInfo locationInfo) {
		super(locationInfo);
	}

	@Override
	public AbstractCall update(String oldExpression, String newExpression) {
		MethodReference newReference = new MethodReference(this.locationInfo);
		newReference.methodName = this.methodName;
		update(newReference, oldExpression, newExpression);
		return newReference;
	}

	public boolean equals(Object o) {
        if(this == o) {
            return true;
        }
        if (o instanceof MethodReference) {
        	MethodReference invocation = (MethodReference)o;
            return methodName.equals(invocation.methodName) &&
                numberOfArguments == invocation.numberOfArguments &&
                (this.expression != null) == (invocation.expression != null);
        }
        else if (o instanceof OperationInvocation) {
        	OperationInvocation invocation = (OperationInvocation)o;
            return methodName.equals(invocation.getMethodName()) &&
                numberOfArguments == invocation.numberOfArguments &&
                (this.expression != null) == (invocation.expression != null);
        }
        return false;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(methodName);
        return sb.toString();
    }

    public int hashCode() {
    	if(hashCode == 0) {
    		int result = 17;
    		result = 37*result + expression != null ? 1 : 0;
    		result = 37*result + methodName.hashCode();
    		result = 37*result + numberOfArguments;
    		hashCode = result;
    	}
    	return hashCode;
    }
   
    public String actualString() {
		StringBuilder sb = new StringBuilder();
		if(expression != null) {
			sb.append(expression).append(LANG.METHOD_REFERENCE);
		}
		sb.append(getName());
		return sb.toString();
    }
}
