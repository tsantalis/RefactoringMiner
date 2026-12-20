package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTryBlockStatement;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.Statement;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtTryExpression;

import com.caoccao.javet.swc4j.ast.stmt.Swc4jAstTryStmt;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import extension.base.lang.rust.RustSyntaxNode;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class TryStatementObject extends CompositeStatementObject {
	private List<CompositeStatementObject> catchClauses;
	private CompositeStatementObject elseClause;
	private CompositeStatementObject finallyClause;

	public TryStatementObject(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode statement, int depth, String fileContent) {
		super(cu, sourceFolder, filePath, statement, depth, CodeElementType.TRY_STATEMENT, fileContent);
		this.catchClauses = new ArrayList<CompositeStatementObject>();
	}

	public TryStatementObject(CompilationUnit cu, String sourceFolder, String filePath, Statement statement, int depth, String fileContent) {
		super(cu, sourceFolder, filePath, statement, depth, CodeElementType.TRY_STATEMENT, fileContent);
		this.catchClauses = new ArrayList<CompositeStatementObject>();
	}

	public TryStatementObject(KtFile cu, String sourceFolder, String filePath, KtTryExpression statement, int depth, String fileContent) {
		super(cu, sourceFolder, filePath, statement, depth, CodeElementType.TRY_STATEMENT, fileContent);
		this.catchClauses = new ArrayList<CompositeStatementObject>();
	}

	public TryStatementObject(String sourceFolder, String filePath, Swc4jAstTryStmt statement, int depth, String fileContent) {
		super(sourceFolder, filePath, statement, depth, CodeElementType.TRY_STATEMENT, fileContent);
		this.catchClauses = new ArrayList<CompositeStatementObject>();
	}

	public TryStatementObject(String sourceFolder, String filePath, ICPPASTTryBlockStatement statement, int depth, String fileContent) {
		super(sourceFolder, filePath, statement, depth, CodeElementType.TRY_STATEMENT, fileContent);
		this.catchClauses = new ArrayList<CompositeStatementObject>();
	}

	//a Rust try { ... } block, which has no catch clauses: the ? operators in it end the block instead of the function
	public TryStatementObject(String sourceFolder, String filePath, RustSyntaxNode tryBlock, int depth, String fileContent) {
		super(new LocationInfo(sourceFolder, filePath, tryBlock, CodeElementType.TRY_STATEMENT, fileContent), depth, fileContent);
		this.catchClauses = new ArrayList<CompositeStatementObject>();
	}

	public void addCatchClause(CompositeStatementObject catchClause) {
		catchClauses.add(catchClause);
	}

	public List<CompositeStatementObject> getCatchClauses() {
		return catchClauses;
	}

	public void setElseClause(CompositeStatementObject elseClause) {
		this.elseClause = elseClause;
	}

	public CompositeStatementObject getElseClause() {
		return elseClause;
	}

	public void setFinallyClause(CompositeStatementObject finallyClause) {
		this.finallyClause = finallyClause;
	}

	public CompositeStatementObject getFinallyClause() {
		return finallyClause;
	}

	public boolean isTryWithResources() {
		return getExpressions().size() > 0;
	}

	public boolean identicalCatchOrFinallyBlocks(TryStatementObject other) {
		int identicalCatchClauses = 0;
		boolean identicalFinallyClause = false;
		if(this.catchClauses.size() == other.catchClauses.size()) {
			for(int i=0; i<this.catchClauses.size(); i++) {
				CompositeStatementObject thisCatch = this.catchClauses.get(i);
				CompositeStatementObject otherCatch = other.catchClauses.get(i);
				if(thisCatch.stringRepresentation().equals(otherCatch.stringRepresentation())) {
					identicalCatchClauses++;
				}
			}
		}
		else {
			return false;
		}
		if(this.finallyClause != null && other.finallyClause != null) {
			if(this.finallyClause.stringRepresentation().equals(other.finallyClause.stringRepresentation())) {
				identicalFinallyClause = true;
			}
		}
		else if(this.finallyClause == null && other.finallyClause == null) {
			identicalFinallyClause = true;
		}
		return (identicalCatchClauses > 0 && identicalCatchClauses == this.catchClauses.size()) || identicalFinallyClause;
	}
}
