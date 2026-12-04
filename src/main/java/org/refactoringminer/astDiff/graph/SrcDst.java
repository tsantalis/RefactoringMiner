package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.diff.UMLModelDiff;

public enum SrcDst {
    SRC("SRC"), DST("DST");

    private final String name;

    SrcDst(String name) {
        this.name = name;
    }

    // The model of the revision
    public UMLModel model(UMLModelDiff modelDiff) {
        return this == SRC ? modelDiff.getParentModel() : modelDiff.getChildModel();
    }

    // The other revision
    public SrcDst other() {
        return this == SRC ? DST : SRC;
    }
}
