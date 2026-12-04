// Must match the copy bundled in web/monaco/min (and its loader.js, which every page loads).
const MONACO_VERSION = '0.58.0';
// Pages served by WebDiff load the bundled copy next to this script's dist folder.
// Saved pages opened from disk (file://) load it from the CDN, as browsers do not
// start web workers from file:// URLs.
const MONACO_VS_URL = location.protocol === 'file:'
    ? `https://cdnjs.cloudflare.com/ajax/libs/monaco-editor/${MONACO_VERSION}/min/vs`
    : new URL('../monaco/min/vs', document.currentScript.src).href;

// Loads the editor once per page and runs the callback when it is ready; a page with several
// diffs (single page view) calls it once per diff, and configuring the AMD loader again while
// the editor is loading makes it define vs/editor/editor.main twice.
let monacoLoaded = null;
function loadMonaco(callback) {
    if (!monacoLoaded) {
        monacoLoaded = new Promise(resolve => {
            require.config({paths: {'vs': MONACO_VS_URL}});
            require(['vs/editor/editor.main'], function () {
                disableLanguageValidation();
                resolve();
            });
        });
    }
    monacoLoaded.then(callback);
}

// The diffs show code as it is; Monaco's TypeScript/JavaScript checker would underline
// every unresolved import and type of a file viewed without its project.
function disableLanguageValidation() {
    const ts = monaco.typescript || (monaco.languages && monaco.languages.typescript);
    if (!ts) return;
    const options = {noSemanticValidation: true, noSyntaxValidation: true, noSuggestionDiagnostics: true};
    [ts.typescriptDefaults, ts.javascriptDefaults].forEach(defaults => defaults && defaults.setDiagnosticsOptions(options));
}
