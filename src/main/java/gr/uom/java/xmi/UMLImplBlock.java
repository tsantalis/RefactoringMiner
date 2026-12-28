package gr.uom.java.xmi;

import java.io.Serializable;
import java.util.List;

import gr.uom.java.xmi.diff.CodeRange;

//a Rust impl block, whose members are folded into its type, i.e., impl<'a> Display for Path<'a> {...};
//a type has any number of them, and an impl block without a trait is an inherent one, i.e., impl Path {...}
public class UMLImplBlock implements Serializable, LocationInfoProvider {
	private final LocationInfo locationInfo;
	private final UMLType selfType;
	private final UMLType traitType;
	private final List<UMLAnnotation> annotations;

	public UMLImplBlock(LocationInfo locationInfo, UMLType selfType, UMLType traitType, List<UMLAnnotation> annotations) {
		this.locationInfo = locationInfo;
		this.selfType = selfType;
		this.traitType = traitType;
		this.annotations = annotations;
	}

	public UMLType getSelfType() {
		return selfType;
	}

	//the implemented trait, or null for an inherent impl block
	public UMLType getTraitType() {
		return traitType;
	}

	public List<UMLAnnotation> getAnnotations() {
		return annotations;
	}

	@Override
	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	@Override
	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	@Override
	public String toString() {
		return "impl " + (traitType != null ? traitType + " for " : "") + selfType;
	}
}
