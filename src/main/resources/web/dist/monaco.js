const maxAllowedHeight = 10000;

//the single page view creates the editors of a diff when it comes near the view, since creating the editors of hundreds of diffs
//at once makes the page unresponsive; the config is in the page (static export) or fetched from the server
const lazyPlaceholderHeight = 400;
let lazyObserver = null;
const lazyDiffs = new Map();

function lazyMonaco(id, leftContainerId, rightContainerId, config) {
    const leftContainer = document.getElementById(leftContainerId);
    const rightContainer = document.getElementById(rightContainerId);
    //the placeholder height keeps the diffs below out of view until they are created, and the layout sets the actual height
    leftContainer.style.height = lazyPlaceholderHeight + 'px';
    rightContainer.style.height = lazyPlaceholderHeight + 'px';
    lazyDiffs.set(leftContainer, {id: id, config: config});
    if (lazyObserver === null) {
        const accordion = document.getElementById('accordion');
        lazyObserver = new IntersectionObserver(entries => {
            entries.forEach(entry => {
                if (entry.isIntersecting) {
                    createLazyDiff(entry.target);
                }
            });
        }, {root: accordion, rootMargin: '1000px 0px'});
    }
    lazyObserver.observe(leftContainer);
}

function createLazyDiff(container) {
    const diff = lazyDiffs.get(container);
    if (!diff) {
        return;
    }
    lazyDiffs.delete(container);
    lazyObserver.unobserve(container);
    if (diff.config !== null) {
        mymonaco(diff.config);
        return;
    }
    fetch('monaco-config/' + diff.id)
        .then(response => response.text())
        //the config is a JavaScript object literal, as written in the page otherwise
        .then(text => mymonaco(new Function('return ' + text)()))
        .catch(error => console.error('Cannot load the diff ' + diff.id, error));
}


function mymonaco(config) {
    loadMonaco(function () {
        openMoveLinksInPlace();
        initializeEditors();
    });
    function initializeEditors() {
        const left_container_id = config.lcid; /*'left-container';*/
        const right_container_id = config.rcid;/*'right-container';*/
        const leftContainer = document.getElementById(left_container_id);
        const rightContainer = document.getElementById(right_container_id);

        Promise.all([
            Promise.resolve(monaco.editor.create(leftContainer, getEditorOptions(config, config.left.content, config.file))),
            Promise.resolve(monaco.editor.create(rightContainer, getEditorOptions(config, config.right.content, config.dstFile)))
        ]).then(([leftEditor, rightEditor]) => {
            const mappedOffsets = config.mappings;
            config.mappings = config.mappings.map(mapping =>
                [
                    monaco.Range.fromPositions(leftEditor.getModel().getPositionAt(mapping[0]), leftEditor.getModel().getPositionAt(mapping[1])),
                    monaco.Range.fromPositions(rightEditor.getModel().getPositionAt(mapping[2]), rightEditor.getModel().getPositionAt(mapping[3])),
                ]);
            const leftDecorations = config.left.ranges.map(range => getDecorationNoLeadingWhiteSpace(
                range,
                leftEditor.getModel().getPositionAt(range.from),
                leftEditor.getModel().getPositionAt(range.to),
                leftEditor
            )).flat().concat(getTooltipDecorations(config.left.ranges, leftEditor));
            const rightDecorations = config.right.ranges.map(range => getDecorationNoLeadingWhiteSpace(
                range,
                rightEditor.getModel().getPositionAt(range.from),
                rightEditor.getModel().getPositionAt(range.to),
                rightEditor
            )).flat().concat(getTooltipDecorations(config.right.ranges, rightEditor));
            deltaDecorations(leftEditor, leftDecorations);
            deltaDecorations(rightEditor, rightDecorations);
            varInits(config, rightEditor, leftEditor);
            leftEditor.onMouseDown(editorMouseDown(config, leftEditor, rightEditor, 0, 1));
            rightEditor.onMouseDown(editorMouseDown(config, rightEditor, leftEditor, 1, 0));

            setAllFoldings(config, leftEditor, rightEditor);
            syncFoldings(config, leftEditor, rightEditor);
            if (config.spv !== true) {
                addConnectors(config, mappedOffsets, leftEditor, rightEditor);
            }


            if (config.spv === true) {
                const updateEditorsLayout = () => {
                    const leftHeight = leftEditor.getContentHeight();
                    const rightHeight = rightEditor.getContentHeight();
                    let maxHeight = Math.max(leftHeight, rightHeight);
                    const editorHeight = maxHeight > maxAllowedHeight ? maxAllowedHeight : maxHeight;
                    leftContainer.style.height = editorHeight + 'px';
                    rightContainer.style.height = editorHeight + 'px';
                    leftEditor.layout();
                    rightEditor.layout();
                };

                Promise.all([
                    leftEditor.getAction('editor.foldAll').run(),
                    rightEditor.getAction('editor.foldAll').run()]
                ).then(updateEditorsLayout);

                leftEditor.onDidContentSizeChange(updateEditorsLayout);
                rightEditor.onDidContentSizeChange(updateEditorsLayout);

                const accordion = document.getElementById('accordion');
                const parent_container = accordion ? accordion : document.body;

                rightContainer.addEventListener('wheel', (e) => {
                    e.preventDefault();
                    parent_container.scrollTop += e.deltaY;
                    parent_container.scrollLeft += e.deltaX;
                });
                leftContainer.addEventListener('wheel', (e) => {
                    e.preventDefault();
                    parent_container.scrollTop += e.deltaY;
                    parent_container.scrollLeft += e.deltaX;
                });
                window.addEventListener("resize", updateEditorsLayout.bind(this));
            }
            else {
                leftEditor.getAction('editor.foldAll').run();
                rightEditor.getAction('editor.foldAll').run();
            }
            addInlineComments(leftEditor, config.left_comments || []);
            addInlineComments(rightEditor, config.right_comments || []);
            window.leftEditor = leftEditor;
            window.rightEditor = rightEditor;
        });
    }
}

function varInits(config, rightEditor, leftEditor) {
    rightEditor.getModel().moved = config.moved;
    leftEditor.getModel().moved = config.moved;
    rightEditor.getModel().id = config.id
    leftEditor.getModel().id = config.id
}