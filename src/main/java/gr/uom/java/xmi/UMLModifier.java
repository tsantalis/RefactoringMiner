package gr.uom.java.xmi;

import java.io.Serializable;

import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.Modifier;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.psi.KtFile;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.diff.CodeRange;

public class UMLModifier implements Serializable, LocationInfoProvider {
	private String keyword;
	private LocationInfo locationInfo;
	
	public UMLModifier(CompilationUnit cu, String sourceFolder, String filePath, Modifier modifier) {
		this.keyword = modifier.getKeyword().toString();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, modifier, CodeElementType.MODIFIER);
	}

	public UMLModifier(LangCompilationUnit cu, String sourceFolder, String filePath, String keyword, LangASTNode astNode) {
		this.keyword = keyword;
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, astNode, CodeElementType.MODIFIER);
	}
	
	public UMLModifier(KtFile cu, String sourceFolder, String filePath, PsiElement modifier) {
		this.keyword = modifier.getText();
		this.locationInfo = new LocationInfo(cu, sourceFolder, filePath, modifier, CodeElementType.MODIFIER);
	}

	//a modifier located by its parser, i.e., async or &self of a Rust function
	public UMLModifier(String keyword, LocationInfo locationInfo) {
		this.keyword = keyword;
		this.locationInfo = locationInfo;
	}

	public String getKeyword() {
		return keyword;
	}

	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	public String toString() {
		return keyword;
	}
}
