package gr.uom.java.xmi.diff;

import java.util.Collections;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import org.refactoringminer.api.RefactoringMinerTimedOutException;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLType;

public class UMLClassDiff extends UMLClassBaseDiff {

	private static final String MODULE_SUFFIX = ".__module__";
	private String className;
	public UMLClassDiff(UMLClass originalClass, UMLClass nextClass, UMLModelDiff modelDiff) {
		super(originalClass, nextClass, modelDiff);
		this.className = originalClass.getName();
	}

	protected void processAttributes() throws RefactoringMinerTimedOutException {
		//the pairs of the attributes matched from the original to the next class, whose diffs are not created again from the next to the original class
		Map<UMLAttribute, UMLAttribute> matchedAttributes = new IdentityHashMap<>();
		//the attributes of the next class already matched, so that equal attributes are paired one-to-one
		Set<UMLAttribute> matchedNextAttributes = Collections.newSetFromMap(new IdentityHashMap<>());
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			UMLAttribute matchingAttribute = inUnionMembers(attribute) ? attributeInPairedUnionMember(attribute, true) : nextClass.containsUnmatchedAttribute(attribute, matchedNextAttributes);
			if(matchingAttribute != null && replacedByBackedProperty(attribute, matchingAttribute)) {
				matchingAttribute = null;
			}
			if(matchingAttribute == null && originalClass.getTypeDeclarationKind().equals("class") && nextClass.getTypeDeclarationKind().equals("enum")) {
				matchingAttribute = nextClass.containsEnumConstantWithSameName(attribute);
			}
			//a variant of a preprocessor branch whose counterpart is paired with the variant of a closer branch is removed,
			//i.e., CSharpAssemblyName of #else when the #if !SILVERLIGHT group is removed and its #if variant is kept (Newtonsoft.Json 44bc7ea246)
    		if(matchingAttribute == null || closerPreprocessorVariantExists(attribute, matchingAttribute, UMLAttribute::equals)) {
    			this.reportRemovedAttribute(attribute);
    		}
    		else {
    			matchedAttributes.put(attribute, matchingAttribute);
    			matchedNextAttributes.add(matchingAttribute);
    			UMLAttributeDiff attributeDiff = new UMLAttributeDiff(attribute, matchingAttribute, this, modelDiff);
    			if(!attributeDiff.isEmpty()) {
	    			refactorings.addAll(attributeDiff.getRefactorings());
	    			if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
    			}
    			else {
    				addCommonAttributes(attribute, matchingAttribute);
    				if(attributeDiff.encapsulated()) {
    					refactorings.addAll(attributeDiff.getRefactorings());
    				}
    			}
    		}
    	}
    	for(UMLAttribute attribute : nextClass.getAttributes()) {
    		if(matchedNextAttributes.contains(attribute))
    			continue;
    		UMLAttribute matchingAttribute = inUnionMembers(attribute) ? attributeInPairedUnionMember(attribute, false) : originalClass.containsUnmatchedAttribute(attribute, matchedAttributes.keySet());
			if(matchingAttribute != null && replacedByBackedProperty(matchingAttribute, attribute)) {
				matchingAttribute = null;
			}
    		if(matchingAttribute == null && originalClass.getTypeDeclarationKind().equals("enum") && nextClass.getTypeDeclarationKind().equals("class")) {
				matchingAttribute = originalClass.containsEnumConstantWithSameName(attribute);
			}
    		if(matchingAttribute == null || closerPreprocessorVariantExists(matchingAttribute, attribute, UMLAttribute::equals)) {
    			this.reportAddedAttribute(attribute);
    		}
    		else {
    			if(matchedAttributes.get(matchingAttribute) == attribute)
    				continue;
    			UMLAttributeDiff attributeDiff = new UMLAttributeDiff(matchingAttribute, attribute, this, modelDiff);
    			if(!attributeDiff.isEmpty()) {
	    			refactorings.addAll(attributeDiff.getRefactorings());
	    			if(!attributeDiffList.contains(attributeDiff)) {
						attributeDiffList.add(attributeDiff);
					}
    			}
    			else {
    				addCommonAttributes(matchingAttribute, attribute);
    				if(attributeDiff.encapsulated()) {
    					refactorings.addAll(attributeDiff.getRefactorings());
    				}
    			}
    		}
    	}
	}

	protected void processOperations() {
		for(UMLOperation operation : originalClass.getOperations()) {
			int index = nextClass.getOperations().indexOf(operation);
			UMLOperation operation2 = null;
			if(index != -1) {
				operation2 = equalOperationWithSameParameterNames(operation, nextClass.getOperations(), index);
				if(testAnnotationMismatch(operation, operation2)) {
					this.reportRemovedOperation(operation);
				}
			}
			if(index == -1 || differentParameterNames(operation, operation2))
				this.reportRemovedOperation(operation);
		}
		for(UMLOperation operation : nextClass.getOperations()) {
			int index = originalClass.getOperations().indexOf(operation);
			UMLOperation operation1 = null;
			if(index != -1) {
				operation1 = equalOperationWithSameParameterNames(operation, originalClass.getOperations(), index);
				if(testAnnotationMismatch(operation1, operation)) {
					this.reportAddedOperation(operation);
				}
			}
			if(index == -1 || differentParameterNames(operation1, operation))
				this.reportAddedOperation(operation);
		}
	}

	//the operation equal to the given operation with the same parameter names among the equal operations starting at the index, or the first equal operation,
	//i.e., the second declaration of decode_null(attribute *patr, char *name, char *rn, char *val) in a C header declaring it also as decode_null(attribute*, char*, char*, char*)
	private UMLOperation equalOperationWithSameParameterNames(UMLOperation operation, List<UMLOperation> operations, int index) {
		UMLOperation first = operations.get(index);
		if(!differentParameterNames(operation, first)) {
			return first;
		}
		for(int i=index+1; i<operations.size(); i++) {
			UMLOperation candidate = operations.get(i);
			if(candidate.equals(operation) && !differentParameterNames(operation, candidate)) {
				return candidate;
			}
		}
		return first;
	}

	public boolean matches(String className) {
		return this.className.equals(className) || this.className.equals(className + MODULE_SUFFIX);
	}

	@Override
	protected List<String> matchedNames() {
		return className.endsWith(MODULE_SUFFIX) ? List.of(className, className.substring(0, className.length() - MODULE_SUFFIX.length())) : List.of(className);
	}

	public boolean matches(UMLType type) {
		return this.className.endsWith("." + type.getClassType());
	}
}
