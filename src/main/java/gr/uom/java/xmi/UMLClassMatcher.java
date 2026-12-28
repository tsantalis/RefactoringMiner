package gr.uom.java.xmi;

import java.util.Objects;

public interface UMLClassMatcher {

	public class MatchResult {
		private int identicalBodyOperations;
		private int identicalAttributeInitializers;
		private int matchedOperations;
		private int matchedAttributes;
		private int matchedCompanions;
		private int totalOperations;
		private int totalAttributes;
		private int totalCompanions;
		private boolean match;

		public MatchResult(int matchedOperations, int matchedAttributes,
				int identicalBodyOperations, int identicalAttributeInitializers,
				int totalOperations, int totalAttributes,
				int matchedCompanions, int totalCompanions,
				boolean match) {
			this.matchedOperations = matchedOperations;
			this.matchedAttributes = matchedAttributes;
			this.identicalBodyOperations = identicalBodyOperations;
			this.identicalAttributeInitializers = identicalAttributeInitializers;
			this.totalOperations = totalOperations;
			this.totalAttributes = totalAttributes;
			this.matchedCompanions = matchedCompanions;
			this.totalCompanions = totalCompanions;
			this.match = match;
		}

		public boolean isPerfect() {
			return matchedAttributes > 0 && matchedOperations > 0 &&
					matchedAttributes == identicalAttributeInitializers && matchedOperations == identicalBodyOperations;
		}

		public boolean allMembersMatched() {
			return totalOperations + totalAttributes > 0 && matchedOperations == totalOperations && matchedAttributes == totalAttributes;
		}

		public int getIdenticalBodyOperations() {
			return identicalBodyOperations;
		}

		public int getIdenticalAttributeInitializers() {
			return identicalAttributeInitializers;
		}

		public int getMatchedOperations() {
			return matchedOperations;
		}

		public int getMatchedAttributes() {
			return matchedAttributes;
		}

		public int getTotalOperations() {
			return totalOperations;
		}

		public int getTotalAttributes() {
			return totalAttributes;
		}

		public int getMatchedCompanions() {
			return matchedCompanions;
		}

		public int getTotalCompanions() {
			return totalCompanions;
		}

		public boolean isMatch() {
			return match;
		}

		private void setMatch(boolean match) {
			this.match = match;
		}

		@Override
		public int hashCode() {
			return Objects.hash(identicalBodyOperations, match, matchedAttributes, matchedOperations, totalAttributes,
					totalOperations);
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj)
				return true;
			if (obj == null)
				return false;
			if (getClass() != obj.getClass())
				return false;
			MatchResult other = (MatchResult) obj;
			return identicalBodyOperations == other.identicalBodyOperations && match == other.match
					&& matchedAttributes == other.matchedAttributes && matchedOperations == other.matchedOperations
					&& totalAttributes == other.totalAttributes && totalOperations == other.totalOperations;
		}
	}

	public MatchResult match(UMLClass removedClass, UMLClass addedClass);

	public static class Move implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasSameAttributesAndOperations(addedClass);
			if(removedClass.hasSameNameAndKind(addedClass) && matchResult.isMatch()) {
				matchResult.setMatch(true);
				return matchResult;
			}
			else {
				matchResult.setMatch(false);
				return matchResult;
			}
		}
	}

	public static class RelaxedMove implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasCommonAttributesAndOperations(addedClass);
			boolean pythonModules = (removedClass.isModule() && removedClass.getLANG().equals(Constants.PYTHON)) || (addedClass.isModule() && addedClass.getLANG().equals(Constants.PYTHON)); 
			if(((removedClass.hasSameNameAndKind(addedClass) && matchResult.isMatch()) ||
					(typeScriptClassBecomingInterface(removedClass, addedClass) && (matchResult.isMatch() || interfaceMembersInClass(removedClass, addedClass)))) && !pythonModules) {
				matchResult.setMatch(true);
				return matchResult;
			}
			else {
				matchResult.setMatch(false);
				return matchResult;
			}
		}
	}

	//a TypeScript class declared as an interface with the same name, or the opposite, whose type parameters can change with the kind,
	//i.e., declare class ClientDocument<TDocument extends foundry.abstract.Document = foundry.abstract.Document> extends foundry.abstract.Document {...}
	//-> interface ClientDocument extends foundry.abstract.Document { get isOwner(): boolean; ... } (pf2e 4a785a63 client-document-mixin.d.ts -> client-document.ts)
	private static boolean typeScriptClassBecomingInterface(UMLClass removedClass, UMLClass addedClass) {
		return removedClass.getLANG().equals(Constants.TYPESCRIPT) && addedClass.getLANG().equals(Constants.TYPESCRIPT) &&
				removedClass.getNonQualifiedName().equals(addedClass.getNonQualifiedName()) && removedClass.isInterface() != addedClass.isInterface() &&
				!removedClass.isModule() && !addedClass.isModule() && !removedClass.isTypeAlias() && !addedClass.isTypeAlias();
	}

	//all the members of the interface are members of the class, i.e., the four getters of interface ClientDocument declared in class ClientDocument,
	//as the interface declares only the part of the class used by others, and the class keeps many more members (pf2e 4a785a63)
	private static boolean interfaceMembersInClass(UMLClass removedClass, UMLClass addedClass) {
		UMLClass umlInterface = removedClass.isInterface() ? removedClass : addedClass;
		UMLClass umlClass = removedClass.isInterface() ? addedClass : removedClass;
		if(umlInterface.getOperations().isEmpty()) {
			return false;
		}
		for(UMLOperation operation : umlInterface.getOperations()) {
			if(!umlClass.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation)) {
				return false;
			}
		}
		for(UMLAttribute attribute : umlInterface.getAttributes()) {
			if(!umlClass.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
				return false;
			}
		}
		return true;
	}

	public static class ExtremelyRelaxedMove implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasAttributesAndOperationsWithCommonNames(addedClass);
			if(removedClass.hasSameNameAndKind(addedClass) && matchResult.isMatch()) {
				matchResult.setMatch(true);
				return matchResult;
			}
			else {
				matchResult.setMatch(false);
				return matchResult;
			}
		}
	}

	public static class Rename implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasSameAttributesAndOperations(addedClass);
			if(removedClass.hasSameKind(addedClass) && matchResult.isMatch()) {
				matchResult.setMatch(true);
				return matchResult;
			}
			else {
				matchResult.setMatch(false);
				return matchResult;
			}
		}
	}

	//all the operations of the two classes have identical bodies, parameter types and return types, and can differ only in their names, i.e., Prefix -> Postfix
	public static class IdenticalBodyRename implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasSameAttributesAndOperations(addedClass);
			matchResult.setMatch(removedClass.hasSameKind(addedClass) && matchResult.matchedAttributes == matchResult.totalAttributes &&
					removedClass.hasIdenticalOperationsIgnoringNames(addedClass));
			return matchResult;
		}
	}

	public static class RelaxedRename implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasCommonAttributesAndOperations(addedClass);
			if(removedClass.hasSameKind(addedClass) && matchResult.isMatch()) {
				matchResult.setMatch(true);
				return matchResult;
			}
			else {
				matchResult.setMatch(false);
				return matchResult;
			}
		}
	}

	public static class ExtremelyRelaxedRename implements UMLClassMatcher {
		public MatchResult match(UMLClass removedClass, UMLClass addedClass) {
			MatchResult matchResult = removedClass.hasAttributesAndOperationsWithCommonNames(addedClass);
			if(removedClass.hasSameKind(addedClass) && matchResult.isMatch()) {
				matchResult.setMatch(true);
				return matchResult;
			}
			else {
				matchResult.setMatch(false);
				return matchResult;
			}
		}
	}
}
