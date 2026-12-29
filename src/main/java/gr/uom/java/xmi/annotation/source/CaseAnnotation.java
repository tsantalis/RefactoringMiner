package gr.uom.java.xmi.annotation.source;

import gr.uom.java.xmi.SourceAnnotation;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.annotation.SingleMemberAnnotation;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.LeafExpression;

import java.util.ArrayList;
import java.util.List;

//a row of values of a Rust test parameterized with the rstest framework, which may have a name, i.e., #[case("3ns", 3)] and #[case::full_reparse("run --full-reparse run-edit.nu", true)]
public class CaseAnnotation extends SourceAnnotation implements SingleMemberAnnotation {
    public static final String ANNOTATION_TYPENAME = "case";
    private static final String NAMED_CASE_PREFIX = ANNOTATION_TYPENAME + "::";

    public CaseAnnotation(UMLAnnotation annotation, UMLOperation operation, List<UMLAbstractClass> declaringClasses) {
        super(annotation, annotation.getTypeName());
        List<LeafExpression> leafExpressions = new ArrayList<>();
        for (AbstractExpression argument : arguments()) {
            leafExpressions.addAll(argument.findExpression(argument.getString()));
        }
        testParameters.add(getValue());
        testParameterLeafExpressions.add(leafExpressions);
    }

    public static boolean isCaseAnnotation(UMLAnnotation annotation) {
        String typeName = annotation.getTypeName();
        return typeName.equals(ANNOTATION_TYPENAME) || typeName.startsWith(NAMED_CASE_PREFIX);
    }

    private List<AbstractExpression> arguments() {
        return annotation.isSingleMemberAnnotation() ? List.of(annotation.getValue()) : annotation.getArguments();
    }

    @Override
    public List<String> getValue() {
        List<String> values = new ArrayList<>();
        for (AbstractExpression argument : arguments()) {
            values.add(sanitizeLiteral(argument.getString()));
        }
        return values;
    }
}
