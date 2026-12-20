function getLinesToFold(config, model, margin = 5) {

    decorations = model.decorations;
    const lineCount = model.getLineCount();
    const linesToKeepVisible = new Set();

    let deleted = false;
    let inserted = false;
    decorations.forEach(decoration => {
        if (model.moved){
            if (decoration.options.className === "inserted")
                inserted = true;
            if (decoration.options.className === "deleted")
                deleted = true;
            if (decoration.options.className === "inserted" || decoration.options.className === "deleted")
            {
                return;
            }
        }
        for (let line = Math.max(1, decoration.range.startLineNumber - margin);
             line <= Math.min(lineCount, decoration.range.endLineNumber + margin);
             line++) {
            linesToKeepVisible.add(line);
        }
    });

    if(config.moved) {
        mappings = config.mappings;
        const index = deleted ? 0 : 1;
        mappings.forEach(mapping => {
            for(let line = mapping[index].startLineNumber; line <= mapping[index].endLineNumber; line++) {
                linesToKeepVisible.add(line);
            }
        });
    }
    const linesToFold = [];
    for (let line = 1; line <= lineCount; line++) {
        if (!linesToKeepVisible.has(line)) {
            linesToFold.push(line);
        }
    }
    return linesToFold;
}
function createFoldingRanges(linesToFold) {
    // Ensure linesToFold is sorted
    linesToFold.sort((a, b) => a - b);

    const ranges = [];
    let start = linesToFold[0];
    let end = linesToFold[0];

    for (let i = 1; i < linesToFold.length; i++) {
        if (linesToFold[i] === end + 1) {
            // Continue the current range
            end = linesToFold[i];
        } else {
            // Push the completed range
            ranges.push(new monaco.Range(start, 1, end, 1));
            // Start a new range
            start = linesToFold[i];
            end = linesToFold[i];
        }
    }
    // Push the last range
    ranges.push(new monaco.Range(start, 1, end, 1));
    return ranges;
}
// A move diff shows only the moved code, so the rest is hidden (folding is off for move diffs, see getEditorOptions).
// Folding it instead would keep the first line of each folded range visible, and expanding it makes no sense here.
function hideCodeOutsideTheMove(config, editor) {
    const linesToHide = getLinesToFold(config, editor.getModel(), 0);
    if (linesToHide.length > 0)
        editor.setHiddenAreas(createFoldingRanges(linesToHide), 'moveDiff');
}
function setAllFoldings(config, leftEditor, rightEditor) {
    if (config.moved) {
        hideCodeOutsideTheMove(config, leftEditor);
        hideCodeOutsideTheMove(config, rightEditor);
    }
    const foldingRangeProvider = {
        provideFoldingRanges: (model, context, token) => {
            if (model.id !== config.id) return;
            const margin = config.moved ? 0 : 2;
            let rangesToFold = createFoldingRanges(getLinesToFold(config, model, margin));
            return rangesToFold.map(range => ({
                start: range.startLineNumber,
                end: range.endLineNumber,
                kind: monaco.languages.FoldingRangeKind.Region,
            }));
        },
    };
    //the two sides of a migration (e.g., Java to Kotlin) have different languages, and a side without the provider would
    //fold every block of the language's default folding
    new Set([leftEditor.getModel().getLanguageId(), rightEditor.getModel().getLanguageId()]).forEach(languageId => {
        if (!monaco.languages.getLanguages().some(lang => lang.id === languageId && lang.foldingRangeProvider)) {
            monaco.languages.registerFoldingRangeProvider(languageId, foldingRangeProvider);
        }
    });
}

//expanding collapsed code in one side expands the code mapped to it in the other side, so that the two sides do not drift apart
function syncFoldings(config, leftEditor, rightEditor) {
    const editors = [leftEditor, rightEditor];
    const foldingModels = [];
    let syncing = false;
    editors.forEach((editor, index) => {
        const folding = editor.getContribution('editor.contrib.folding');
        if (!folding || !folding.getFoldingModel) return;
        Promise.resolve(folding.getFoldingModel()).then(foldingModel => {
            if (!foldingModel) return;
            foldingModels[index] = foldingModel;
            foldingModel.onDidChange(event => {
                const other = foldingModels[1 - index];
                if (syncing || !other || !event.collapseStateChanged) return;
                const expanded = event.collapseStateChanged.filter(region => !region.isCollapsed);
                if (expanded.length === 0) return;
                const lines = mappedLines(config.mappings, index, expanded);
                const regions = other.regions;
                const toExpand = [];
                for (let i = 0; i < regions.length; i++) {
                    const start = regions.getStartLineNumber(i);
                    const end = regions.getEndLineNumber(i);
                    if (regions.isCollapsed(i) && lines.some(([from, to]) => from <= end && start <= to)) {
                        toExpand.push(regions.toRegion(i));
                    }
                }
                if (toExpand.length === 0) return;
                syncing = true;
                try {
                    other.toggleCollapseState(toExpand);
                }
                finally {
                    syncing = false;
                }
            });
        });
    });
}
//the lines, in the other side, of the code mapped to the code within the given regions of the side at the given index
function mappedLines(mappings, index, regions) {
    const lines = [];
    mappings.forEach(mapping => {
        const src = mapping[index];
        const dst = mapping[1 - index];
        if (regions.some(region => region.startLineNumber <= src.startLineNumber && src.endLineNumber <= region.endLineNumber)) {
            lines.push([dst.startLineNumber, dst.endLineNumber]);
        }
    });
    return lines;
}
