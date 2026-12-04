// Must match the copy bundled in web/monaco/min (and its loader.js, which every page loads).
const MONACO_VERSION = '0.58.0';
// Pages served by WebDiff load the bundled copy next to this script's dist folder.
// Saved pages opened from disk (file://) load it from the CDN, as browsers do not
// start web workers from file:// URLs.
const MONACO_VS_URL = location.protocol === 'file:'
    ? `https://cdnjs.cloudflare.com/ajax/libs/monaco-editor/${MONACO_VERSION}/min/vs`
    : new URL('../monaco/min/vs', document.currentScript.src).href;
