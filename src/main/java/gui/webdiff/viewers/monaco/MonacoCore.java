package gui.webdiff.viewers.monaco;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.gumtreediff.actions.Diff;
import com.github.gumtreediff.actions.TreeClassifier;
import com.github.gumtreediff.actions.model.Action;
import com.github.gumtreediff.tree.Tree;
import com.github.difflib.DiffUtils;
import com.github.difflib.patch.AbstractDelta;
import com.github.difflib.patch.Chunk;
import com.github.difflib.patch.DeltaType;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.ExtractAttributeRefactoring;
import gr.uom.java.xmi.diff.ExtractOperationRefactoring;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.InlineAttributeRefactoring;
import gr.uom.java.xmi.diff.InlineOperationRefactoring;
import gr.uom.java.xmi.diff.InlineVariableRefactoring;
import gr.uom.java.xmi.diff.MergeConditionalRefactoring;
import gr.uom.java.xmi.diff.MergeOperationRefactoring;
import gr.uom.java.xmi.diff.MoveAndRenameAttributeRefactoring;
import gr.uom.java.xmi.diff.MoveAndRenameClassRefactoring;
import gr.uom.java.xmi.diff.MoveAttributeRefactoring;
import gr.uom.java.xmi.diff.MoveClassRefactoring;
import gr.uom.java.xmi.diff.MoveCodeRefactoring;
import gr.uom.java.xmi.diff.MoveOperationRefactoring;
import gr.uom.java.xmi.diff.ParameterizeTestRefactoring;
import gr.uom.java.xmi.diff.PullUpOperationRefactoring;
import gr.uom.java.xmi.diff.RenameAttributeRefactoring;
import gr.uom.java.xmi.diff.RenameClassRefactoring;
import gr.uom.java.xmi.diff.RenameOperationRefactoring;
import gr.uom.java.xmi.diff.RenameVariableRefactoring;
import gr.uom.java.xmi.diff.ReplaceAnonymousWithClassRefactoring;
import gr.uom.java.xmi.diff.ReplaceAnonymousWithLambdaRefactoring;
import gr.uom.java.xmi.diff.ReplaceConditionalWithTernaryRefactoring;
import gr.uom.java.xmi.diff.SplitConditionalRefactoring;
import gr.uom.java.xmi.diff.SplitOperationRefactoring;
import gui.webdiff.dir.DirComparator;

import gui.webdiff.dir.PullRequestReviewComment;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.astDiff.actions.classifier.ExtendedTreeClassifier;
import org.refactoringminer.astDiff.actions.model.MultiMove;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.util.PathFileUtils;
import gui.webdiff.html.HtmlCanvas;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

import static gui.webdiff.html.HtmlAttributesFactory.*;

/* Created by pourya on 2024-07-05*/
public class MonacoCore {
    private boolean showFilenames;
    private final DirComparator comparator;
    private final Diff diff;
    private final int id;
    private final boolean isMoved;
    private String srcFileName;
    private String dstFileName;

    private final String srcFileContent;
    private final String dstFileContent;
    //Monaco removes the byte order mark at the start of a file from its text, i.e., in the C# files of Newtonsoft.Json,
    //so the content is given without it and the offsets of the AST nodes of that file, which count it, are given one less
    private final int srcBomLength;
    private final int dstBomLength;
    private final Map<String, List<PullRequestReviewComment>> comments;
    private final List<Refactoring> refactorings;
    private boolean minimal = false;

    public MonacoCore(DirComparator comparator, Diff diff, int id, boolean isMovedDiff, String srcFileContent, String dstFileContent, List<Refactoring> refactorings, Map<String, List<PullRequestReviewComment>> comments) {
        this.comparator = comparator;
        this.srcBomLength = bomLength(srcFileContent);
        this.dstBomLength = bomLength(dstFileContent);
        this.srcFileContent = replaceLoneCarriageReturns(withoutBom(srcFileContent));
        this.dstFileContent = replaceLoneCarriageReturns(withoutBom(dstFileContent));
        this.showFilenames = true;
        this.diff = diff;
        this.id = id;
        this.isMoved = isMovedDiff;
        this.refactorings = refactorings;
        if (diff instanceof ASTDiff){
            this.srcFileName = ((ASTDiff) diff).getSrcPath();
            this.dstFileName = ((ASTDiff) diff).getDstPath();
        }
        this.comments = Objects.requireNonNullElseGet(comments, Map::of);
    }

    public void setShowFilenames(boolean showFilenames) {
        this.showFilenames = showFilenames;
    }

    public void setMinimal(boolean minimal)
    {
        this.minimal = minimal;
        this.showFilenames = !minimal;
    }

    public void addDiffContainers(HtmlCanvas html) throws IOException {

        int offset = (showFilenames) ? 80 : 0;
        html.div(class_("row h-100"));

        html.div(class_("col-6 h-100"));
        if (showFilenames) {
            html.h6(style("word-break: break-all; white-space: normal; overflow-wrap: break-word;"))
                    .content(srcFileName);
        }
        String heightFormula = "height : 100%;";
        if (showFilenames)
            heightFormula = "height: calc(100% - " + offset + "px);";
        html.div(class_("edc").id(getLeftContainerId()).style(heightFormula + "border: 1px solid grey; overflow: auto;"))._div()
                ._div();

        html.div(class_("col-6"));
        if (showFilenames) {
            html.h6(style("word-break: break-all; white-space: normal; overflow-wrap: break-word;"))
                    .content(dstFileName);
        }

        html.div(class_("edc").id(getRightContainerId()).style(heightFormula + "border: 1px solid grey; overflow: auto;"))._div()
                ._div();
        String code = "mymonaco(" + makeDiffConfig() + ");";
        html.macros().script(code); // Pass the config to the main function
    }

    //the containers of a diff whose editors are created when they come into view, as a single page shows hundreds of diffs,
    //with its config in the page (inlineConfig, i.e., for the static export) or fetched from /monaco-config/{id} then
    public void addLazyDiffContainers(HtmlCanvas html, boolean inlineConfig) throws IOException {
        html.div(class_("row h-100"));
        html.div(class_("col-6 h-100"));
        html.div(class_("edc").id(getLeftContainerId()).style("height : 100%;border: 1px solid grey; overflow: auto;"))._div()
                ._div();
        html.div(class_("col-6"));
        html.div(class_("edc").id(getRightContainerId()).style("height : 100%;border: 1px solid grey; overflow: auto;"))._div()
                ._div();
        String config = inlineConfig ? makeDiffConfig() : "null";
        html.macros().script("lazyMonaco(" + id + ", \"" + getLeftContainerId() + "\", \"" + getRightContainerId() + "\", " + config + ");");
    }

    /**
     * Monaco supports only LF and CRLF line endings: it rewrites each lone CR
     * (classic Mac line ending) as CRLF, which shifts every character offset after it.
     * Replacing a lone CR with LF keeps the line structure and the length of the content.
     */
    private static int bomLength(String content) {
        return content != null && content.startsWith("\uFEFF") ? 1 : 0;
    }

    private static String withoutBom(String content) {
        return bomLength(content) > 0 ? content.substring(1) : content;
    }

    //the start and end offsets of the node in the text of the editor of its file
    private int from(Tree t) {
        return Math.max(0, t.getPos() - bomLength(t));
    }

    private int to(Tree t) {
        return Math.max(0, t.getEndPos() - bomLength(t));
    }

    private int bomLength(Tree t) {
        Tree root = root(t);
        return root == diff.src.getRoot() ? srcBomLength : root == diff.dst.getRoot() ? dstBomLength : 0;
    }

    public static String replaceLoneCarriageReturns(String content) {
        if (content == null || content.indexOf('\r') < 0)
            return content;
        return content.replaceAll("\r(?!\n)", "\n");
    }

    String getLeftJsConfig() {
        ObjectMapper mapper = new ObjectMapper();
        if (diff instanceof ASTDiff) {
            ExtendedTreeClassifier c = (ExtendedTreeClassifier) diff.createRootNodesClassifier();
            StringBuilder b = new StringBuilder();
            b.append("{");
            b.append("url:").append("\"/left/" + id + "\"").append(",");
            String escapedContent = "";
            try {
                escapedContent = mapper.writeValueAsString(srcFileContent).replace("</", "<\\/");
            } catch (JsonProcessingException e) {
//                throw new RuntimeException(e);
            }
            b.append("content:").append(escapedContent).append(",");
            b.append("ranges: [");
            for (Tree t : diff.src.getRoot().preOrder()) {
                if (c.getMovedSrcs().contains(t))
                    appendRange(b, t, "moved", null);
                if (c.getUpdatedSrcs().contains(t) && !appendChangedLines(b, t, true))
                    appendRange(b, t, "updated", null);
                if (c.getDeletedSrcs().contains(t))
                    appendRange(b, t, "deleted", null);
                if (c.getSrcMoveOutTreeMap().containsKey(t)) {
                    List<Action> actions = c.getSrcMoveOutTreeMap().get(t);
                    appendRange(b, t, "moveOut", actions.toString());
                }
                if (c.getMultiMapSrc().containsKey(t)) {
                    String tag = "mm";
                    List<Action> actions = c.getMultiMapSrc().get(t);
                    for (Action action : actions) {
                        boolean _isUpdated = ((MultiMove) action).isUpdated();
                        if (_isUpdated) {
                            tag += " updOnTop";
                        }
                    }
                    appendRange(b, t, tag, null);
                }
            }
            b.append("]").append(",");
            b.append("}");
            return b.toString();
        }
        else {
            TreeClassifier c = diff.createRootNodesClassifier();
            StringBuilder b = new StringBuilder();
            b.append("{");
            b.append("url:").append("\"/left/" + id + "\"").append(",");
            b.append("ranges: [");
            for (Tree t: diff.src.getRoot().preOrder()) {
                if (c.getMovedSrcs().contains(t))
                    appendRange(b, t, "moved","");
                if (c.getUpdatedSrcs().contains(t))
                    appendRange(b, t, "updated","");
                if (c.getDeletedSrcs().contains(t))
                    appendRange(b, t, "deleted","");
            }
            b.append("]").append(",");
            b.append("}");
            return b.toString();
        }
    }

    String getRightJsConfig() {
        ObjectMapper mapper = new ObjectMapper();
        if (diff instanceof ASTDiff) {
            ExtendedTreeClassifier c = (ExtendedTreeClassifier) diff.createRootNodesClassifier();
            StringBuilder b = new StringBuilder();
            b.append("{");
            b.append("url:").append("\"/right/" + id + "\"").append(",");
            String escapedContent = "";
            try {
                escapedContent = mapper.writeValueAsString(dstFileContent).replace("</", "<\\/");
            } catch (JsonProcessingException e) {
//                throw new RuntimeException(e);
            }
            b.append("content:").append(escapedContent).append(",");
            b.append("ranges: [");
            for (Tree t : diff.dst.getRoot().preOrder()) {
                if (c.getMovedDsts().contains(t))
                    appendRange(b, t, "moved", null);
                if (c.getUpdatedDsts().contains(t) && !appendChangedLines(b, t, false))
                    appendRange(b, t, "updated", null);
                if (c.getInsertedDsts().contains(t))
                    appendRange(b, t, "inserted", null);
                if (c.getDstMoveInTreeMap().containsKey(t)) {
                    List<Action> actions = c.getDstMoveInTreeMap().get(t);
                    appendRange(b, t, "moveIn", actions.toString());
                }
                if (c.getMultiMapDst().containsKey(t)) {
                    String tag = "mm";
                    List<Action> actions = c.getMultiMapDst().get(t);
                    for (Action action : actions) {
                        boolean _isUpdated = ((MultiMove) action).isUpdated();
                        if (_isUpdated) {
                            tag += " updOnTop";
                        }
                    }
                    appendRange(b, t, tag, null);
                }
            }
            b.append("]").append(",");
            b.append("}");
            return b.toString();
        }
        else{
            TreeClassifier c = diff.createRootNodesClassifier();
            StringBuilder b = new StringBuilder();
            b.append("{");
            b.append("url:").append("\"/right/" + id + "\"").append(",");
            b.append("ranges: [");
            for (Tree t: diff.dst.getRoot().preOrder()) {
                if (c.getMovedDsts().contains(t))
                    appendRange(b, t, "moved","");
                if (c.getUpdatedDsts().contains(t))
                    appendRange(b, t, "updated","");
                if (c.getInsertedDsts().contains(t))
                    appendRange(b, t, "inserted","");
            }
            b.append("]").append(",");
            b.append("}");
            return b.toString();
        }
    }

    String getMappingsJsConfig() {
        if (diff instanceof ASTDiff) {
            ASTDiff astDiff = (ASTDiff) diff;
            ExtendedTreeClassifier c = (ExtendedTreeClassifier) diff.createRootNodesClassifier();
            StringBuilder b = new StringBuilder();
            b.append("[");
            for (Tree t : diff.src.getRoot().preOrder()) {
                if (c.getMovedSrcs().contains(t) || c.getUpdatedSrcs().contains(t)) {
                    Tree d = ((ASTDiff)diff).getAllMappings().getDsts(t).iterator().next();
                    b.append(String.format("[%s, %s, %s, %s], ", from(t), to(t), from(d), to(d)));
                }
                else {
                    Set<Tree> dsts = astDiff.getAllMappings().getDsts(t);
                    if (dsts == null) continue;
                    for (Tree dst : dsts) {
                        if (dst == null) continue;
                        if (isInterfile(astDiff, t, dst)) continue;
                        b.append(String.format("[%s, %s, %s, %s], ",
                                from(t),
                                to(t),
                                from(dst),
                                to(dst)));
                    }
                }
            }
            b.append("]").append(",");
            return b.toString();
        }
        else {
            TreeClassifier c = diff.createRootNodesClassifier();
            StringBuilder b = new StringBuilder();
            b.append("[");
            for (Tree t: diff.src.getRoot().preOrder()) {
                if (c.getMovedSrcs().contains(t) || c.getUpdatedSrcs().contains(t)) {

                    Tree d = diff.mappings.getDstForSrc(t);
                    b.append(String.format("[%s, %s, %s, %s], ", from(t), to(t), from(d), to(d)));
                }
            }
            b.append("]").append(",");
            return b.toString();
        }
    }

    private boolean isInterfile(ASTDiff astDiff, Tree t, Tree dst) {
        //the root of t and dst should be the root of the astdiff src and dst, respectively
        //the roots are compared directly, as in a cross-language diff the root types differ, i.e., Java CompilationUnit and Kotlin source_file
        return root(t) != astDiff.src.getRoot() || root(dst) != astDiff.dst.getRoot();
    }

    private static Tree root(Tree t) {
        Tree root = t;
        while (root.getParent() != null) {
            root = root.getParent();
        }
        return root;
    }

    private static boolean isDeclaration(Tree t) {
    	String type = t.getType().toString();
    	return type.endsWith("Declaration") || type.endsWith("_declaration") || type.endsWith("_definition");
    }

    private static boolean isStatement(Tree t) {
    	String type = t.getType().toString();
		return type.endsWith("Statement") || type.equals("Block") || type.endsWith("ConstructorInvocation") || type.equals("SwitchCase") ||
				type.endsWith("_statement") || type.endsWith("block") || isKotlinStatement(t);
    }

    //the Kotlin statements are the children of a statements node, i.e., call_expression, assignment, property_declaration, jump_expression, and the statements node itself is a block
    private static boolean isKotlinStatement(Tree t) {
    	return t.getType().name.equals("statements") || (t.getParent() != null && t.getParent().getType().name.equals("statements"));
    }

    private static boolean isExpression(Tree t) {
    	String type = t.getType().toString();
    	return type.endsWith("Expression") || type.endsWith("Literal") || type.endsWith("Reference") || type.endsWith("Invocation") ||
    			type.endsWith("Creation") || type.endsWith("Access") || type.endsWith("Name") || type.endsWith("Annotation") || type.endsWith("Pattern") ||
    			type.equals("Assignment") || type.equals("ArrayInitializer") || type.endsWith("_expression") || type.endsWith("identifier");
    }

    //the expressions of the Python tree, i.e., subscript and call, whose types do not have the suffixes of the expressions of the other trees
    private static final Set<String> PYTHON_EXPRESSIONS = Set.of("assignment", "attribute", "await", "binary_operator", "boolean_operator", "call",
    		"comparison_operator", "concatenated_string", "conditional_expression", "dictionary", "dictionary_comprehension", "dictionary_splat",
    		"ellipsis", "expression_list", "false", "float", "generator_expression", "integer", "keyword_argument", "lambda", "list",
    		"list_comprehension", "list_splat", "named_expression", "none", "not_operator", "pair", "set", "set_comprehension", "string",
    		"subscript", "true", "tuple", "unary_operator", "yield");

    private boolean isPythonExpression(Tree t) {
    	return srcFileName != null && PathFileUtils.isPythonFile(srcFileName) && PYTHON_EXPRESSIONS.contains(t.getType().toString());
    }

    private static boolean isComment(Tree t) {
    	String type = t.getType().toString();
    	return type.startsWith("LineComment") || type.startsWith("BlockComment") || type.endsWith("_comment") || type.equals("comment");
    }

    //the nodes with the text of a string literal, which can have multiple lines, i.e., a Java text block, a Rust raw string or a part of a TypeScript template string
    private static final Set<String> MULTI_LINE_STRINGS = Set.of("TextBlock", "string", "string_content", "string_fragment", "string_literal",
    		"raw_string_content", "verbatim_string_literal");

    //the body of a C/C++ macro is a single node with the text of all its lines
    private static final String MACRO_BODY = "preproc_arg";

    private static boolean isMultiLineText(Tree t) {
    	return MULTI_LINE_STRINGS.contains(t.getType().name) || t.getType().name.equals(MACRO_BODY) || isComment(t);
    }

    //an updated string, comment or macro body with multiple lines is a single node, so only its changed lines are colored,
    //i.e., the expected output of a test, in which one line is deleted
    //returns false when the entire node should be colored
    private boolean appendChangedLines(StringBuilder b, Tree t, boolean left) {
    	ASTDiff astDiff = (ASTDiff) diff;
    	Tree src = left ? t : astDiff.getAllMappings().getSrcs(t).iterator().next();
    	Tree dst = left ? astDiff.getAllMappings().getDsts(t).iterator().next() : t;
    	if(!isMultiLineText(src) || !isMultiLineText(dst) || isInterfile(astDiff, src, dst))
    		return false;
    	List<String> srcLines = lines(srcFileContent, src);
    	List<String> dstLines = lines(dstFileContent, dst);
    	if(srcLines.size() == 1 && dstLines.size() == 1)
    		return false;
    	List<AbstractDelta<String>> deltas = DiffUtils.diff(srcLines, dstLines, (line1, line2) -> StringUtils.chomp(line1).equals(StringUtils.chomp(line2))).getDeltas();
    	//only blank lines or line breaks are changed, which have nothing to color
    	if(deltas.stream().allMatch(delta -> text(delta.getSource()).isBlank() && text(delta.getTarget()).isBlank()))
    		return false;
    	List<String> lines = left ? srcLines : dstLines;
    	for(AbstractDelta<String> delta : deltas) {
    		Chunk<String> chunk = left ? delta.getSource() : delta.getTarget();
    		if(!text(chunk).isBlank()) {
    			String kind = delta.getType() == DeltaType.CHANGE ? "updated" : left ? "deleted" : "inserted";
    			int start = from(t) + String.join("", lines.subList(0, chunk.getPosition())).length();
    			appendRange(b, start, start + text(chunk).length(), t.getMetrics().depth, kind);
    		}
    	}
    	return true;
    }

    //the lines of the text of the node with their line breaks
    private List<String> lines(String content, Tree t) {
    	return List.of(content.substring(from(t), to(t)).split("(?<=\n)", -1));
    }

    //the text of the lines without the last line break
    private static String text(Chunk<String> chunk) {
    	return StringUtils.chomp(String.join("", chunk.getLines()));
    }

    private static void appendRange(StringBuilder b, int from, int to, int index, String kind) {
    	b.append("{")
    	.append("from: ").append(from)
    	.append(",").append("to: ").append(to).append(",")
    	.append("index: ").append(index).append(",")
    	.append("kind: ").append("\"" + kind + "\"").append(",")
    	.append("tooltip: ").append("\"" + "\"").append(",")
    	.append("}").append(",");
    }

    private void appendRange(StringBuilder b, Tree t, String kind, String tip) {
        Set<String> tooltips = kind.equals("updated") ? updateTooltip(t) : tooltip(t);
        if(!tooltips.isEmpty() && (isStatement(t) || isDeclaration(t) || isExpression(t) || isPythonExpression(t) || isComment(t)) &&
        		(kind.equals("moved") || kind.startsWith("mm") || kind.equals("moveOut") || kind.equals("moveIn"))) {
        	for(String tooltip : tooltips) {
        		//the ranges of nested AST nodes overlap, and Monaco shows the hover messages of all decorations containing the mouse position,
        		//so decorations.js (getTooltipDecorations) shows the tooltips of each AST node only outside its nested AST nodes with tooltips
        		String requestPath = "";
        		if((kind.equals("moveOut") || kind.equals("mm")) && tooltip.contains("moved to file: ")) {
        			String prefix = "moved to file: ";
        			int start = tooltip.indexOf(prefix) + prefix.length();
        			String filePath = tooltip.substring(start, tooltip.length());
        			int id = comparator.getId(srcFileName, filePath);
        			if(id != -1) {
        				requestPath = "../../monaco-page/" + id;
        			}
        		}
        		else if ((kind.equals("moveIn") || kind.equals("mm")) && tooltip.contains("moved from file: ")) {
        			String prefix = "moved from file: ";
        			int start = tooltip.indexOf(prefix) + prefix.length();
        			String filePath = tooltip.substring(start, tooltip.length());
        			int id = comparator.getId(filePath, dstFileName);
        			if(id != -1) {
        				requestPath = "../../monaco-page/" + id;
        			}
        		}
            	b.append("{")
            	.append("from: ").append(from(t))
            	.append(",").append("to: ").append(to(t)).append(",")
            	.append("index: ").append(t.getMetrics().depth).append(",")
            	.append("kind: ").append("\"" + kind + "\"").append(",")
            	.append("tooltip: ").append("\"" + tooltip + "\"").append(",")
            	.append("requestPath: ").append("\"" + requestPath + "\"").append(",")
            	.append("}").append(",");
        	}
        }
        else if(kind.equals("updated") && !tooltips.isEmpty()) {
        	for(String tooltip : tooltips) {
            	b.append("{")
            	.append("from: ").append(from(t))
            	.append(",").append("to: ").append(to(t)).append(",")
            	.append("index: ").append(t.getMetrics().depth).append(",")
            	.append("kind: ").append("\"" + kind + "\"").append(",")
            	.append("tooltip: ").append("\"" + tooltip + "\"").append(",")
            	.append("}").append(",");
        	}
        }
        else {
        	appendRange(b, from(t), to(t), t.getMetrics().depth, kind);
        }
    }

	private Set<String> updateTooltip(Tree t) {
		Set<String> tooltips = new LinkedHashSet<>();
		for(Refactoring r : refactorings) {
			if(r instanceof RenameClassRefactoring) {
				RenameClassRefactoring rename = (RenameClassRefactoring)r;
				if(t.getLabel().equals(rename.getOriginalClassName()) || rename.getOriginalClassName().endsWith("." + t.getLabel()) ||
						t.getLabel().startsWith(rename.getOriginalClass().getNonQualifiedName() + ".")) {
					tooltips.add(rename.getOriginalClassName() + " renamed to " + rename.getRenamedClassName());
				}
				else if(t.getLabel().equals(rename.getRenamedClassName()) || rename.getRenamedClassName().endsWith("." + t.getLabel()) ||
						t.getLabel().startsWith(rename.getRenamedClass().getNonQualifiedName() + ".")) {
					tooltips.add(rename.getOriginalClassName() + " renamed to " + rename.getRenamedClassName());
				}
			}
			else if(r instanceof MoveAndRenameClassRefactoring) {
				MoveAndRenameClassRefactoring rename = (MoveAndRenameClassRefactoring)r;
				if(t.getLabel().equals(rename.getOriginalClassName()) || rename.getOriginalClassName().endsWith("." + t.getLabel()) ||
						t.getLabel().startsWith(rename.getOriginalClass().getNonQualifiedName() + ".")) {
					tooltips.add(rename.getOriginalClassName() + " renamed to " + rename.getRenamedClassName());
				}
				else if(t.getLabel().equals(rename.getRenamedClassName()) || rename.getRenamedClassName().endsWith("." + t.getLabel()) ||
						t.getLabel().startsWith(rename.getRenamedClass().getNonQualifiedName() + ".")) {
					tooltips.add(rename.getOriginalClassName() + " renamed to " + rename.getRenamedClassName());
				}
			}
			else if(r instanceof MoveClassRefactoring) {
				MoveClassRefactoring rename = (MoveClassRefactoring)r;
				if(t.getLabel().equals(rename.getOriginalClassName()) || rename.getOriginalClassName().endsWith("." + t.getLabel())) {
					tooltips.add(rename.getOriginalClassName() + " moved to " + rename.getMovedClassName());
				}
				else if(t.getLabel().equals(rename.getMovedClassName()) || rename.getMovedClassName().endsWith("." + t.getLabel())) {
					tooltips.add(rename.getOriginalClassName() + " moved to " + rename.getMovedClassName());
				}
			}
			else if(r instanceof RenameVariableRefactoring) {
				RenameVariableRefactoring rename = (RenameVariableRefactoring)r;
				if(!rename.getOriginalVariable().getVariableName().equals(rename.getRenamedVariable().getVariableName())) {
					if(t.getLabel().equals(rename.getOriginalVariable().getVariableName()) && subsumesOriginalVariable(t, rename.getOriginalVariable().codeRange(), rename.getReferences())) {
						tooltips.add(rename.getOriginalVariable().getVariableName() + " renamed to " + rename.getRenamedVariable().getVariableName());
					}
					else if(t.getLabel().equals(rename.getRenamedVariable().getVariableName()) && subsumesRenamedVariable(t, rename.getRenamedVariable().codeRange(), rename.getReferences())) {
						tooltips.add(rename.getOriginalVariable().getVariableName() + " renamed to " + rename.getRenamedVariable().getVariableName());
					}
				}
			}
			else if(r instanceof RenameAttributeRefactoring) {
				RenameAttributeRefactoring rename = (RenameAttributeRefactoring)r;
				if(!rename.getOriginalAttribute().getName().equals(rename.getRenamedAttribute().getName())) {
					if(t.getLabel().equals(rename.getOriginalAttribute().getName()) && subsumesOriginalVariable(t, rename.getOriginalAttribute().codeRange(), rename.getReferences())) {
						tooltips.add(rename.getOriginalAttribute().getName() + " renamed to " + rename.getRenamedAttribute().getName());
					}
					else if(t.getLabel().equals(rename.getRenamedAttribute().getName()) && subsumesRenamedVariable(t, rename.getRenamedAttribute().codeRange(), rename.getReferences())) {
						tooltips.add(rename.getOriginalAttribute().getName() + " renamed to " + rename.getRenamedAttribute().getName());
					}
				}
			}
			else if(r instanceof MoveAndRenameAttributeRefactoring) {
				MoveAndRenameAttributeRefactoring rename = (MoveAndRenameAttributeRefactoring)r;
				if(!rename.getOriginalAttribute().getName().equals(rename.getMovedAttribute().getName())) {
					if(t.getLabel().equals(rename.getOriginalAttribute().getName()) && subsumesOriginalVariable(t, rename.getOriginalAttribute().codeRange(), rename.getReferences())) {
						tooltips.add(rename.getOriginalAttribute().getName() + " renamed to " + rename.getMovedAttribute().getName());
					}
					else if(t.getLabel().equals(rename.getMovedAttribute().getName()) && subsumesRenamedVariable(t, rename.getMovedAttribute().codeRange(), rename.getReferences())) {
						tooltips.add(rename.getOriginalAttribute().getName() + " renamed to " + rename.getMovedAttribute().getName());
					}
				}
			}
			else if(r instanceof RenameOperationRefactoring) {
				RenameOperationRefactoring rename = (RenameOperationRefactoring)r;
				if(t.getLabel().equals(rename.getOriginalOperation().getName())) {
					tooltips.add(rename.getOriginalOperation().getName() + " renamed to " + rename.getRenamedOperation().getName());
				}
				else if(t.getLabel().equals(rename.getRenamedOperation().getName())) {
					tooltips.add(rename.getOriginalOperation().getName() + " renamed to " + rename.getRenamedOperation().getName());
				}
			}
			else if(r instanceof PullUpOperationRefactoring) {
				PullUpOperationRefactoring rename = (PullUpOperationRefactoring)r;
				String originalClassName = rename.getOriginalOperation().getClassName();
				String nextClassName = rename.getMovedOperation().getClassName();
				String originalNonQualifiedClassName = rename.getOriginalOperation().getNonQualifiedClassName();
				String nextNonQualifiedClassName = rename.getMovedOperation().getNonQualifiedClassName();
				if(t.getLabel().equals(originalClassName) || originalClassName.endsWith("." + t.getLabel()) ||
						t.getLabel().startsWith(originalNonQualifiedClassName + ".")) {
					tooltips.add(originalClassName + " replaced with superType " + nextClassName);
				}
				else if(t.getLabel().equals(nextClassName) || nextClassName.endsWith("." + t.getLabel()) ||
						t.getLabel().startsWith(nextNonQualifiedClassName + ".")) {
					tooltips.add(originalClassName + " replaced with superType " + nextClassName);
				}
			}
		}
		return tooltips;
	}

	private boolean subsumesOriginalVariable(Tree t, CodeRange declarationRange, Set<AbstractCodeMapping> references) {
		if(subsumes(declarationRange,t)) {
			return true;
		}
		for(AbstractCodeMapping mapping : references) {
			if(subsumes(mapping.getFragment1().codeRange(),t)) {
				return true;
			}
		}
		return false;
	}

	private boolean subsumesRenamedVariable(Tree t, CodeRange declarationRange, Set<AbstractCodeMapping> references) {
		if(subsumes(declarationRange,t)) {
			return true;
		}
		for(AbstractCodeMapping mapping : references) {
			if(subsumes(mapping.getFragment2().codeRange(),t)) {
				return true;
			}
		}
		return false;
	}

    private List<Refactoring> fileRefactorings;

    //the refactorings involving the source or destination file, computed once instead of for every AST node
    private List<Refactoring> getFileRefactorings() {
    	if(fileRefactorings == null) {
    		fileRefactorings = new ArrayList<>();
    		for(Refactoring r : refactorings) {
    			if(r.getInvolvedClassesBeforeRefactoring().stream().anyMatch(o -> Objects.equals(o.left, srcFileName)) ||
    					r.getInvolvedClassesAfterRefactoring().stream().anyMatch(o -> Objects.equals(o.left, dstFileName))) {
    				fileRefactorings.add(r);
    			}
    		}
    	}
    	return fileRefactorings;
    }

    private Set<String> tooltip(Tree t) {
    	ExtendedTreeClassifier c = (ExtendedTreeClassifier) diff.createRootNodesClassifier();
    	Set<String> tooltips = new LinkedHashSet<>();
    	for(Refactoring r : getFileRefactorings()) {
    		if(r instanceof InlineOperationRefactoring) {
    			InlineOperationRefactoring inline = (InlineOperationRefactoring)r;
	    		UMLOperationBodyMapper bodyMapper = inline.getBodyMapper();
				String tooltipLeft = "inlined to " + inline.getTargetOperationAfterInline();
				String tooltipRight = "inlined from " + inline.getInlinedOperation();
				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof ExtractOperationRefactoring) {
    			ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
    			UMLOperationBodyMapper bodyMapper = extract.getBodyMapper();
				String tooltipLeft = "extracted to " + extract.getExtractedOperation();
				String tooltipRight = "extracted from " + extract.getSourceOperationBeforeExtraction();
				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof ParameterizeTestRefactoring) {
    			ParameterizeTestRefactoring extract = (ParameterizeTestRefactoring)r;
    			UMLOperationBodyMapper bodyMapper = extract.getBodyMapper();
				String tooltipLeft = "parameterized to " + extract.getParameterizedTestOperation();
				String tooltipRight = "parameterized from " + extract.getRemovedOperation();
				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof MergeOperationRefactoring) {
    			MergeOperationRefactoring merge = (MergeOperationRefactoring)r;
    			if(isStatement(t) || isComment(t)) {
    				for(UMLOperationBodyMapper bodyMapper : merge.getMappers()) {
    					String tooltipLeft = "merged to " + bodyMapper.getContainer2();
        				String tooltipRight = "merged from " + bodyMapper.getContainer1();
        				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
        				if(tooltip != null)
        					tooltips.add(tooltip);
    				}
    			}
    		}
    		else if(r instanceof SplitOperationRefactoring) {
    			SplitOperationRefactoring split = (SplitOperationRefactoring)r;
    			if(isStatement(t) || isComment(t)) {
    				for(UMLOperationBodyMapper bodyMapper : split.getMappers()) {
    					String tooltipLeft = "split to " + bodyMapper.getContainer2();
        				String tooltipRight = "split from " + bodyMapper.getContainer1();
        				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
        				if(tooltip != null)
        					tooltips.add(tooltip);
    				}
    			}
    		}
    		else if(r instanceof MoveCodeRefactoring) {
    			MoveCodeRefactoring moveCode = (MoveCodeRefactoring)r;
    			UMLOperationBodyMapper bodyMapper = moveCode.getBodyMapper();
				VariableDeclarationContainer targetContainer = moveCode.getTargetContainer();
				if(targetContainer instanceof LambdaExpressionObject) {
					targetContainer = ((LambdaExpressionObject)targetContainer).getOwner();
				}
				String tooltipLeft = "moved to " + targetContainer;
				VariableDeclarationContainer sourceContainer = moveCode.getSourceContainer();
				if(sourceContainer instanceof LambdaExpressionObject) {
					sourceContainer = ((LambdaExpressionObject)sourceContainer).getOwner();
				}
				String tooltipRight = "moved from " + sourceContainer;
				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof MoveOperationRefactoring || r instanceof MoveAttributeRefactoring || r instanceof MoveClassRefactoring ||
    				r instanceof MoveAndRenameClassRefactoring) {
    			if(isDeclaration(t) || isMovedAttributeStatementOrComment(t, r)) {
    				String tooltipLeft = "moved to file: " + r.getInvolvedClassesAfterRefactoring().iterator().next().left;
    				String tooltipRight = "moved from file: " + r.getInvolvedClassesBeforeRefactoring().iterator().next().left;
    				String tooltip = moveTooltip(t, c, tooltipLeft, tooltipRight, r.leftSide(), r.rightSide());
					if(tooltip != null)
						tooltips.add(tooltip);
    			}
    		}
    		else if(r instanceof ReplaceAnonymousWithClassRefactoring) {
				String filePathAfter = r.getInvolvedClassesAfterRefactoring().iterator().next().left;
				String filePathBefore = r.getInvolvedClassesBeforeRefactoring().iterator().next().left;
				ReplaceAnonymousWithClassRefactoring replace = (ReplaceAnonymousWithClassRefactoring)r;
				if(filePathBefore.equals(filePathAfter)) {
					String tooltipLeft = "anonymous extracted to inner class";
					if(subsumes(replace.getAnonymousClass().codeRange(),t) && (c.getMovedSrcs().contains(t) || c.getMultiMapSrc().containsKey(t))) {
						tooltips.add(tooltipLeft);
					}
					String tooltipRight = "inner class extracted from anonymous";
					if(subsumes(replace.getAddedClass().codeRange(),t) && (c.getMovedDsts().contains(t) || c.getMultiMapDst().containsKey(t))) {
						tooltips.add(tooltipRight);
					}
				}
				else {
					String tooltipLeft = "anonymous extracted to class";
					if(subsumes(replace.getAnonymousClass().codeRange(),t) && (c.getMovedSrcs().contains(t) || c.getMultiMapSrc().containsKey(t))) {
						tooltips.add(tooltipLeft);
					}
					String tooltipRight = "class extracted from anonymous";
					if(subsumes(replace.getAddedClass().codeRange(),t) && (c.getMovedDsts().contains(t) || c.getMultiMapDst().containsKey(t))) {
						tooltips.add(tooltipRight);
					}
				}
    		}
    		else if(r instanceof ReplaceAnonymousWithLambdaRefactoring) {
				ReplaceAnonymousWithLambdaRefactoring replace = (ReplaceAnonymousWithLambdaRefactoring)r;
				UMLOperationBodyMapper bodyMapper = replace.getBodyMapper();
				String tooltipLeft = "anonymous extracted to lambda";
				String tooltipRight = "lambda extracted from anonymous";
				String tooltip = generateTooltip(t, c, bodyMapper, tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof ExtractVariableRefactoring) {
    			ExtractVariableRefactoring extract = (ExtractVariableRefactoring)r;
    			String tooltipLeft = "extracted to variable " + extract.getVariableDeclaration().getVariableName();
    			String tooltipRight = "extracted to variable " + extract.getVariableDeclaration().getVariableName();
    			String tooltip = generateTooltip(t, c, extract.getSubExpressionMappings(), tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof InlineVariableRefactoring) {
    			InlineVariableRefactoring inline = (InlineVariableRefactoring)r;
    			String tooltipLeft = "inlined from variable " + inline.getVariableDeclaration().getVariableName();
    			String tooltipRight = "inlined from variable " + inline.getVariableDeclaration().getVariableName();
    			String tooltip = generateTooltip(t, c, inline.getSubExpressionMappings(), tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof ExtractAttributeRefactoring) {
    			ExtractAttributeRefactoring extract = (ExtractAttributeRefactoring)r;
    			String tooltipLeft = "extracted to attribute " + extract.getVariableDeclaration().getName();
    			String tooltipRight = "extracted to attribute " + extract.getVariableDeclaration().getName();
    			String tooltip = generateTooltip(t, c, extract.getSubExpressionMappings(), tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof InlineAttributeRefactoring) {
    			InlineAttributeRefactoring inline = (InlineAttributeRefactoring)r;
    			String tooltipLeft = "inlined from attribute " + inline.getVariableDeclaration().getName();
    			String tooltipRight = "inlined from attribute " + inline.getVariableDeclaration().getName();
    			String tooltip = generateTooltip(t, c, inline.getSubExpressionMappings(), tooltipLeft, tooltipRight);
				if(tooltip != null)
					tooltips.add(tooltip);
    		}
    		else if(r instanceof SplitConditionalRefactoring) {
    			SplitConditionalRefactoring split = (SplitConditionalRefactoring)r;
    			String tooltipLeft = "split conditional";
    			String tooltipRight = "split conditional";
    			if(subsumes(split.getOriginalConditional().codeRange(),t) && (c.getMovedSrcs().contains(t) || c.getMultiMapSrc().containsKey(t))) {
    				tooltips.add(tooltipLeft);
    			}
    			for(AbstractCodeFragment fragment : split.getSplitConditionals()) {
	    			if(subsumes(fragment.codeRange(),t) && (c.getMovedDsts().contains(t) || c.getMultiMapDst().containsKey(t))) {
	    				tooltips.add(tooltipRight);
	    			}
    			}
    		}
    		else if(r instanceof MergeConditionalRefactoring) {
    			MergeConditionalRefactoring merge = (MergeConditionalRefactoring)r;
    			String tooltipLeft = "merge conditional";
    			String tooltipRight = "merge conditional";
    			for(AbstractCodeFragment fragment : merge.getMergedConditionals()) {
	    			if(subsumes(fragment.codeRange(),t) && (c.getMovedSrcs().contains(t) || c.getMultiMapSrc().containsKey(t))) {
	    				tooltips.add(tooltipLeft);
	    			}
    			}
    			if(subsumes(merge.getNewConditional().codeRange(),t) && (c.getMovedDsts().contains(t) || c.getMultiMapDst().containsKey(t))) {
    				tooltips.add(tooltipRight);
    			}
    		}
    		else if(r instanceof ReplaceConditionalWithTernaryRefactoring) {
    			ReplaceConditionalWithTernaryRefactoring replace = (ReplaceConditionalWithTernaryRefactoring)r;
    			String tooltipLeft = "conditional to ternary";
    			String tooltipRight = "conditional to ternary";
    			if(subsumes(replace.getOriginalConditional().codeRange(),t) && (c.getMovedSrcs().contains(t) || c.getMultiMapSrc().containsKey(t))) {
    				tooltips.add(tooltipLeft);
    			}
    			if(subsumes(replace.getTernaryConditional().codeRange(),t) && (c.getMovedDsts().contains(t) || c.getMultiMapDst().containsKey(t))) {
    				tooltips.add(tooltipRight);
    			}
    		}
    	}
    	if(tooltips.isEmpty() && isDeclaration(t) && srcFileName.equals(dstFileName)) {
    		tooltips.add("reordered in file");
    	}
    	return tooltips;
        //return (t.getParent() != null)
        //        ? t.getParent().getType() + "/" + t.getType() + "/" + t.getPos() + "/" +  t.getEndPos() : t.getType().toString() + t.getPos() + t.getEndPos();
    }

    private String generateTooltip(Tree tree, ExtendedTreeClassifier classifier, List<LeafMapping> references,
			String tooltipLeft, String tooltipRight) {
    	for(LeafMapping mapping : references) {
			if(subsumes(mapping.getFragment1().codeRange(),tree) && (classifier.getMovedSrcs().contains(tree) || classifier.getMultiMapSrc().containsKey(tree))) {
				return tooltipLeft;
			}
			else if(subsumes(mapping.getFragment1().codeRange(),tree) && classifier.getSrcMoveOutTreeMap().get(tree) != null) {
				List<Action> actions = classifier.getSrcMoveOutTreeMap().get(tree);
				return tooltipLeft + " & " + actions.stream().map(Action::toString).distinct().collect(Collectors.joining(", "));
			}
			if(subsumes(mapping.getFragment2().codeRange(),tree) && (classifier.getMovedDsts().contains(tree) || classifier.getMultiMapDst().containsKey(tree))) {
				return tooltipRight;
			}
			else if(subsumes(mapping.getFragment2().codeRange(),tree) && classifier.getDstMoveInTreeMap().get(tree) != null) {
				List<Action> actions = classifier.getDstMoveInTreeMap().get(tree);
				return tooltipRight + " & " + actions.stream().map(Action::toString).distinct().collect(Collectors.joining(", "));
			}
		}
    	return null;
    }

	//the move of a declaration or of the statement or comments of a moved attribute, as the actions of the tree classifier report it
	//the tooltip of a multi-mapped declaration belongs only to the refactorings involving that declaration, i.e., the Parameterize Test of another removed test
	//is not shown on testGetActualData_withValidBytes_ReturnsActualBytes(), which is multi-mapped as one of the three methods moved and renamed to getAvroBytes()
	private static String moveTooltip(Tree tree, ExtendedTreeClassifier classifier, String tooltipLeft, String tooltipRight,
			List<CodeRange> leftDeclarations, List<CodeRange> rightDeclarations) {
		if(classifier.getSrcMoveOutTreeMap().get(tree) != null) {
			List<Action> actions = classifier.getSrcMoveOutTreeMap().get(tree);
			for(Action action : actions) {
				if(action.toString().startsWith("moved to file: ")) {
					String file = action.toString().substring("moved to file: ".length());
					if(tooltipLeft.contains(file)) {
						return action.toString();
					}
				}
			}
		}
		else if(classifier.getMultiMapSrc().containsKey(tree) && leftDeclarations.stream().anyMatch(range -> sameRange(range, tree))) {
			return tooltipLeft;
		}
		if(classifier.getDstMoveInTreeMap().get(tree) != null) {
			List<Action> actions = classifier.getDstMoveInTreeMap().get(tree);
			for(Action action : actions) {
				if(action.toString().startsWith("moved from file: ")) {
					String file = action.toString().substring("moved from file: ".length());
					if(tooltipRight.contains(file)) {
						return action.toString();
					}
				}
			}
		}
		else if(classifier.getMultiMapDst().containsKey(tree) && rightDeclarations.stream().anyMatch(range -> sameRange(range, tree))) {
			return tooltipRight;
		}
		return null;
	}

	//a Python attribute is an assignment statement, i.e., MAX_COMMENT_CHARS: Final = 60_000, not a declaration, and its comments move with it
	private static boolean isMovedAttributeStatementOrComment(Tree t, Refactoring r) {
		if(r instanceof MoveAttributeRefactoring move) {
			for(UMLAttribute attribute : List.of(move.getOriginalAttribute(), move.getMovedAttribute())) {
				if(isStatement(t) && attribute.getVariableDeclaration() != null && sameRange(attribute.getVariableDeclaration().codeRange(), t)) {
					return true;
				}
				for(UMLComment comment : attribute.getComments()) {
					if(isComment(t) && sameRange(comment.getLocationInfo().codeRange(), t)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean sameRange(CodeRange range, Tree t) {
		return range.getStartOffset() == t.getPos() && range.getEndOffset() == t.getEndPos();
	}

	private String generateTooltip(Tree tree, ExtendedTreeClassifier classifier, UMLOperationBodyMapper bodyMapper,
			String tooltipLeft, String tooltipRight) {
		if(isDeclaration(tree)) {
			List<CodeRange> leftDeclarations = bodyMapper != null ? List.of(bodyMapper.getContainer1().getLocationInfo().codeRange()) : List.of();
			List<CodeRange> rightDeclarations = bodyMapper != null ? List.of(bodyMapper.getContainer2().getLocationInfo().codeRange()) : List.of();
			String tooltip = moveTooltip(tree, classifier, tooltipLeft, tooltipRight, leftDeclarations, rightDeclarations);
			if(tooltip != null)
				return tooltip;
		}
		if(bodyMapper != null) {
			//a Kotlin statements block moved as a whole, i.e., the body of an extracted method, as its statements are mapped individually
			if(tree.getType().name.equals("statements")) {
				if((classifier.getMovedSrcs().contains(tree) || classifier.getMultiMapSrc().containsKey(tree)) && allStatementsMapped(bodyMapper, tree, true))
					return tooltipLeft;
				if((classifier.getMovedDsts().contains(tree) || classifier.getMultiMapDst().containsKey(tree)) && allStatementsMapped(bodyMapper, tree, false))
					return tooltipRight;
			}
			for(AbstractCodeMapping mapping : bodyMapper.getMappings()) {
				if(subsumes(mapping.getFragment1().codeRange(),tree) && (classifier.getMovedSrcs().contains(tree) || classifier.getMultiMapSrc().containsKey(tree))) {
					return tooltipLeft;
				}
				else if(subsumes(mapping.getFragment1().codeRange(),tree) && classifier.getSrcMoveOutTreeMap().get(tree) != null) {
                    List<Action> actions = classifier.getSrcMoveOutTreeMap().get(tree);
                    return tooltipLeft + " & " + actions.stream().map(Action::toString).distinct().collect(Collectors.joining(", "));
				}
				if(subsumes(mapping.getFragment2().codeRange(),tree) && (classifier.getMovedDsts().contains(tree) || classifier.getMultiMapDst().containsKey(tree))) {
					return tooltipRight;
				}
				else if(subsumes(mapping.getFragment2().codeRange(),tree) && classifier.getDstMoveInTreeMap().get(tree) != null) {
                    List<Action> actions = classifier.getDstMoveInTreeMap().get(tree);
					return tooltipRight + " & " + actions.stream().map(Action::toString).distinct().collect(Collectors.joining(", "));
				}
			}
			if(bodyMapper.getCommentListDiff() != null && isComment(tree)) {
				for(Pair<UMLComment, UMLComment> pair : bodyMapper.getCommentListDiff().getCommonComments()) {
					if(subsumes(pair.getLeft().codeRange(),tree) && (classifier.getMovedSrcs().contains(tree) || classifier.getMultiMapSrc().containsKey(tree))) {
						return tooltipLeft;
					}
					if(subsumes(pair.getRight().codeRange(),tree) && (classifier.getMovedDsts().contains(tree) || classifier.getMultiMapDst().containsKey(tree))) {
						return tooltipRight;
					}
				}
			}
		}
		return null;
	}

    private static boolean allStatementsMapped(UMLOperationBodyMapper bodyMapper, Tree statements, boolean left) {
    	for(Tree statement : statements.getChildren()) {
    		if(!isComment(statement) && bodyMapper.getMappings().stream().noneMatch(m -> subsumes(left ? m.getFragment1().codeRange() : m.getFragment2().codeRange(), statement)))
    			return false;
    	}
    	return !statements.getChildren().isEmpty();
    }

    private static boolean subsumes(CodeRange range, Tree t) {
    	if(range.getStartOffset() <= t.getPos() &&
				range.getEndOffset() >= t.getEndPos()) {
    		return true;
    	}
    	return false;
    }

    public String getDiffName() {
        return srcFileName + " -> " + dstFileName;
    }

    private static String toJsonString(String value) {
        try {
            return new ObjectMapper().writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return "\"\"";
        }
    }

    public String makeDiffConfig() {
        boolean spv = !showFilenames;
        if (minimal) spv = false;
        return "{ "
               + "moved: " + this.isMoved
               + ", id: " + id
               + ", spv: " + spv
               + ", file: " + toJsonString(srcFileName)
               + ", dstFile: " + toJsonString(dstFileName)
               + ", left: " + this.getLeftJsConfig()
               + ", lcid: \"" + this.getLeftContainerId() + "\""
               + ", right: " + this.getRightJsConfig()
               + ", right_comments : " + filterComments(comments, dstFileName, PullRequestReviewComment.Side.RIGHT)
               + ", left_comments : " + filterComments(comments, srcFileName, PullRequestReviewComment.Side.LEFT)
               + ", rcid: \"" + this.getRightContainerId() + "\""
               + ", mappings: " + this.getMappingsJsConfig() + "}";
    }

    public static String filterComments(Map<String, List<PullRequestReviewComment>> comments, String filename, PullRequestReviewComment.Side side) {
        List<PullRequestReviewComment> fileComments = comments.getOrDefault(filename, Collections.emptyList());
        List<PullRequestReviewComment> filtered = fileComments.stream().filter(comment -> comment.getSide().equals(side))
                .collect(Collectors.toList());
        ObjectMapper mapper = new ObjectMapper();
        String commentsAsJson = "";
        try {
            commentsAsJson = mapper.writeValueAsString(filtered);
        } catch (JsonProcessingException e) {
            e.printStackTrace();
        }
        return commentsAsJson;
    }
    private String getLeftContainerId() {
        return "left-container-" + id;
    }
    private String getRightContainerId() {
        return "right-container-" + id;
    }
}
