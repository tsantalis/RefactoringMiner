package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

import org.apache.commons.lang3.tuple.Pair;

import gr.uom.java.xmi.UMLAnnotation;

public class UMLAnnotationListDiff {
	private Set<UMLAnnotation> removedAnnotations;
	private Set<UMLAnnotation> addedAnnotations;
	private Set<UMLAnnotationDiff> annotationDiffs;
	private Set<Pair<UMLAnnotation, UMLAnnotation>> commonAnnotations;

	public UMLAnnotationListDiff(List<UMLAnnotation> annotations1, List<UMLAnnotation> annotations2) {
		this.removedAnnotations = new LinkedHashSet<UMLAnnotation>();
		this.addedAnnotations = new LinkedHashSet<UMLAnnotation>();
		this.annotationDiffs = new LinkedHashSet<UMLAnnotationDiff>();
		this.commonAnnotations = new LinkedHashSet<Pair<UMLAnnotation,UMLAnnotation>>();
		Set<Pair<UMLAnnotation, UMLAnnotation>> matchedAnnotations = new LinkedHashSet<Pair<UMLAnnotation,UMLAnnotation>>();
		//the equal annotations are paired first, so that a removed annotation is not paired with the next one of the same type,
		//i.e., #[case(1)] removed from #[case(1)] #[case(2)] with #[case(2)]
		List<UMLAnnotation> unmatchedAnnotations1 = new ArrayList<UMLAnnotation>(annotations1);
		List<UMLAnnotation> unmatchedAnnotations2 = new ArrayList<UMLAnnotation>(annotations2);
		pairAnnotations(unmatchedAnnotations1, unmatchedAnnotations2, UMLAnnotation::equals, matchedAnnotations);
		pairAnnotations(unmatchedAnnotations1, unmatchedAnnotations2, (annotation1, annotation2) -> annotation1.getTypeName().equals(annotation2.getTypeName()), matchedAnnotations);
		removedAnnotations.addAll(unmatchedAnnotations1);
		addedAnnotations.addAll(unmatchedAnnotations2);
		//the annotations whose type names differ only in the qualifier, i.e., the Python decorators @app.get("/") -> @application.get("/") after the renamed app,
		//when each one is the only candidate of the other
		for(UMLAnnotation annotation1 : new ArrayList<>(removedAnnotations)) {
			List<UMLAnnotation> candidates2 = sameSimpleTypeName(annotation1, addedAnnotations);
			if(candidates2.size() == 1 && sameSimpleTypeName(candidates2.get(0), removedAnnotations).size() == 1) {
				matchedAnnotations.add(Pair.of(annotation1, candidates2.get(0)));
				removedAnnotations.remove(annotation1);
				addedAnnotations.remove(candidates2.get(0));
			}
		}
		for(Pair<UMLAnnotation, UMLAnnotation> pair : matchedAnnotations) {
			UMLAnnotationDiff annotationDiff = new UMLAnnotationDiff(pair.getLeft(), pair.getRight());
			if(!annotationDiff.isEmpty() && !annotationDiffs.contains(annotationDiff)) {
				annotationDiffs.add(annotationDiff);
			}
			else if(!commonAnnotations.contains(pair)){
				commonAnnotations.add(pair);
			}
		}
	}

	private static List<UMLAnnotation> sameSimpleTypeName(UMLAnnotation annotation, Set<UMLAnnotation> annotations) {
		String simpleName = simpleTypeName(annotation.getTypeName());
		List<UMLAnnotation> list = new ArrayList<UMLAnnotation>();
		for(UMLAnnotation other : annotations) {
			if(!other.getTypeName().equals(annotation.getTypeName()) && simpleTypeName(other.getTypeName()).equals(simpleName)) {
				list.add(other);
			}
		}
		return list;
	}

	private static String simpleTypeName(String typeName) {
		return typeName.contains(".") ? typeName.substring(typeName.lastIndexOf('.') + 1) : typeName;
	}

	//pairs each annotation with the first one of the other version satisfying the relation, and removes both from the unmatched ones
	private static void pairAnnotations(List<UMLAnnotation> unmatchedAnnotations1, List<UMLAnnotation> unmatchedAnnotations2, BiPredicate<UMLAnnotation, UMLAnnotation> relation,
			Set<Pair<UMLAnnotation, UMLAnnotation>> matchedAnnotations) {
		Iterator<UMLAnnotation> iterator1 = unmatchedAnnotations1.iterator();
		while(iterator1.hasNext()) {
			UMLAnnotation annotation1 = iterator1.next();
			Iterator<UMLAnnotation> iterator2 = unmatchedAnnotations2.iterator();
			while(iterator2.hasNext()) {
				UMLAnnotation annotation2 = iterator2.next();
				if(relation.test(annotation1, annotation2)) {
					matchedAnnotations.add(Pair.of(annotation1, annotation2));
					iterator1.remove();
					iterator2.remove();
					break;
				}
			}
		}
	}

	public Set<UMLAnnotation> getRemovedAnnotations() {
		return removedAnnotations;
	}

	public Set<UMLAnnotation> getAddedAnnotations() {
		return addedAnnotations;
	}

	public Set<UMLAnnotationDiff> getAnnotationDiffs() {
		return annotationDiffs;
	}

	public Set<Pair<UMLAnnotation, UMLAnnotation>> getCommonAnnotations() {
		return commonAnnotations;
	}

	public boolean isEmpty() {
		return removedAnnotations.isEmpty() && addedAnnotations.isEmpty() && annotationDiffs.isEmpty();
	}
}
