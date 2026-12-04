function loadSingleMonacoEditor({ id, value, language, comments = [] }) {
    loadMonaco(function () {
        const editor = _createEditor(id, value, language);
        addInlineComments(editor, comments || []);
    });
}

function _createEditor(id, value, language) {
    const el = document.getElementById(id);
    if (el) {
        return monaco.editor.create(el, {
            value: value,
            language: language,
            readOnly: true,
            automaticLayout: true,
            theme: 'vs',
            scrollBeyondLastLine: false,
            minimap: { enabled: false },
        });
    }
    return null;
}

