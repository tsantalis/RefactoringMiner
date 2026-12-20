package gr.uom.java.xmi.decomposition;

import java.util.List;

import extension.base.lang.rust.RustSyntaxNode;
import gr.uom.java.xmi.VariableDeclarationContainer;

//the items declared in a Rust block, i.e., a fn, struct, enum, trait or impl in a function body, which RustFileProcessor models as the nested operations
//and nested classes of the function or closure declaring them, as for the functions and classes nested in a Python or TypeScript function
public interface RustItems {
	void process(List<RustSyntaxNode> items, VariableDeclarationContainer container);
}
