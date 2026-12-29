//the bands connecting the moved code of the left side with the same code of the right side, in a strip between the two editors
//the moved code staying in order with the rest of the code (i.e., wrapped in a new if statement) is connected with filled bands,
//while the code moved elsewhere in the file (i.e., extracted, inlined or reordered) is connected with thin lines,
//which become bands when the mouse is over them or the code is clicked
//the updated, deleted and inserted code is not connected, as its marks are enough to follow it
const CONNECTOR_STRIP_WIDTH = 56;
const SVG_NAMESPACE = 'http://www.w3.org/2000/svg';
const MOVED_KINDS = ['moved', 'mm'];
//how far from a line the mouse can be to point at it
const CONNECTOR_REACH = 4;
//points of the curve connecting the two sides: x within the strip, and y as a fraction of the way from its left to its right end
const CONNECTOR_CURVE = Array.from({length: 65}, (_, i) => i / 64).map(t =>
    ({x: CONNECTOR_STRIP_WIDTH * (1.5 * t * (1 - t) + t * t * t), y: t * t * (3 - 2 * t)}));

//one side of the diff: the lines of its text, and the kinds of the marks shown in each line
function connectorSide(content, ranges) {
    const starts = [0];
    for (let i = content.indexOf('\n'); i !== -1; i = content.indexOf('\n', i + 1)) {
        starts.push(i + 1);
    }
    const lines = content.split('\n');
    //0-based, unlike the line numbers of the editor
    const lineAt = offset => {
        let low = 0;
        let high = starts.length - 1;
        while (low < high) {
            const middle = (low + high + 1) >> 1;
            if (starts[middle] <= offset) low = middle; else high = middle - 1;
        }
        return low;
    };
    //the last line of the range [from, to), without the line break at its end
    const lastLineOf = (from, to) => lineAt(Math.max(from, to - 1));
    const kindNames = [];
    const kindsByNode = new Map();
    const paint = new Uint8Array(content.length);
    const movedLines = new Set();
    //as in the editor, the marks of the nested AST nodes are shown on top
    ranges.slice().sort((a, b) => a.index - b.index).forEach(range => {
        let id = kindNames.indexOf(range.kind) + 1;
        if (id === 0) id = kindNames.push(range.kind);
        paint.fill(id, range.from, range.to);
        const key = range.from + ':' + range.to;
        if (!kindsByNode.has(key)) kindsByNode.set(key, new Set());
        kindsByNode.get(key).add(range.kind);
        if (isMovedKind(range.kind)) {
            for (let line = lineAt(range.from); line <= lastLineOf(range.from, range.to); line++) {
                if (coversLine(line, range)) movedLines.add(line);
            }
        }
    });
    function coversLine(line, range) {
        const text = lines[line].replace(/[\s,;]+$/, '');
        const first = text.search(/\S/);
        return first !== -1 && range.from <= starts[line] + first && range.to >= starts[line] + text.length;
    }
    const kindsByLine = lines.map((text, line) => {
        const kinds = new Set();
        for (let i = 0; i < text.length; i++) {
            const id = paint[starts[line] + i];
            if (id > 0 && text.charCodeAt(i) > 32) kinds.add(kindNames[id - 1]);
        }
        return kinds;
    });
    //there are only blank lines between the lines
    const adjacent = (line, next) => allLines(line + 1, next - 1, i => lines[i].trim() === '');
    return {lines, lineAt, lastLineOf, kindsByNode, movedLines, kindsByLine, adjacent};
}

function isMovedKind(kind) {
    return MOVED_KINDS.includes(kind.split(' ')[0]);
}

//the pairs of lines with matched code; the weight of a pair is the length of the matched code
function connectorLinePairs(mappings, left, right) {
    const pairs = new Map();
    const add = (l, r, weight) => {
        const key = l + ':' + r;
        const pair = pairs.get(key);
        if (pair) pair.weight += weight;
        else pairs.set(key, {l, r, weight, moved: left.movedLines.has(l) || right.movedLines.has(r)});
    };
    //the first, last and inner statements of a matched block can be deleted or inserted
    const isDeletedOrInserted = (l, r) => left.kindsByLine[l].has('deleted') || right.kindsByLine[r].has('inserted');
    const sorted = mappings.slice().sort((a, b) => a[0] - b[0] || b[1] - a[1]);
    sorted.forEach((mapping, i) => {
        const l1 = left.lineAt(mapping[0]), l2 = left.lastLineOf(mapping[0], mapping[1]);
        const r1 = right.lineAt(mapping[2]), r2 = right.lastLineOf(mapping[2], mapping[3]);
        const next = sorted.slice(i + 1, i + 50).find(other => other[0] !== mapping[0] || other[1] !== mapping[1]);
        const leaf = !next || next[0] >= mapping[1];
        if (!leaf) {
            if (!isDeletedOrInserted(l1, r1)) add(l1, r1, 1);
            if (!isDeletedOrInserted(l2, r2)) add(l2, r2, 1);
            return;
        }
        //the lines of a multi-line leaf, i.e., a comment, which may have a different number of lines in each side
        const steps = Math.max(l2 - l1, r2 - r1);
        for (let step = 0; step <= steps; step++) {
            const at = (first, last) => first + (steps === 0 ? 0 : Math.round(step * (last - first) / steps));
            const l = at(l1, l2), r = at(r1, r2);
            if (step > 0 && step < steps && isDeletedOrInserted(l, r)) continue;
            add(l, r, (mapping[1] - mapping[0]) / (steps + 1));
        }
    });
    return [...pairs.values()];
}

//the heaviest chain of line pairs in the same order in both sides
//the pairs of moved lines are in the chain only when they are in order with the rest of the code, i.e., code wrapped in a new if statement
function connectorChain(pairs, rightLineCount) {
    const total = pairs.reduce((sum, pair) => sum + pair.weight, 1);
    pairs.sort((a, b) => a.l - b.l || a.r - b.r);
    const best = new Array(rightLineCount + 1).fill(null);
    pairs.forEach(pair => {
        let previous = null;
        for (let i = pair.r + 1; i > 0; i -= i & -i) {
            if (best[i] && (!previous || best[i].total > previous.total)) previous = best[i];
        }
        pair.previous = previous;
        pair.total = (previous ? previous.total : 0) + (pair.moved ? pair.weight : pair.weight * total);
        for (let i = pair.r + 1; i < best.length; i += i & -i) {
            if (!best[i] || best[i].total < pair.total) best[i] = pair;
        }
    });
    let last = null;
    pairs.forEach(pair => {
        if (!last || pair.total > last.total) last = pair;
    });
    const chain = [];
    for (let pair = last; pair; pair = pair.previous) chain.push(pair);
    return chain.reverse();
}

//the lines matched with each other, i.e., one line split into several lines
function connectorBlocks(chain, left, right) {
    const blocks = [];
    chain.forEach(pair => {
        const block = blocks[blocks.length - 1];
        if (!block || (pair.l > block.l2 && pair.r > block.r2)) {
            blocks.push({l1: pair.l, l2: pair.l, r1: pair.r, r2: pair.r, weight: pair.weight});
        }
        else if (left.adjacent(block.l2, pair.l) && right.adjacent(block.r2, pair.r)) {
            block.l2 = pair.l;
            block.r2 = pair.r;
            block.weight += pair.weight;
        }
        else if (pair.weight > block.weight) {
            blocks[blocks.length - 1] = {l1: pair.l, l2: pair.l, r1: pair.r, r2: pair.r, weight: pair.weight};
        }
    });
    return blocks;
}

//the bands to be drawn, with 0-based inclusive lines
function computeConnectors(config, mappings) {
    const left = connectorSide(config.left.content, config.left.ranges);
    const right = connectorSide(config.right.content, config.right.ranges);
    const blocks = connectorBlocks(connectorChain(connectorLinePairs(mappings, left, right), right.lines.length), left, right);
    return {inOrder: inOrderConnectors(blocks, left, right), moved: movedConnectors(mappings, left, right, blocks)};
}

//the moved lines in order with the rest of the code, where adjacent lines share a band
//the entire line should be moved, possibly with changes in it, and not only an expression in it
function inOrderConnectors(blocks, left, right) {
    const bands = [];
    blocks.forEach(block => {
        if (!hasMovedLine(left, block.l1, block.l2) && !hasMovedLine(right, block.r1, block.r2)) return;
        const previous = bands[bands.length - 1];
        if (previous && left.adjacent(previous.l2, block.l1) && right.adjacent(previous.r2, block.r1)) {
            previous.l2 = block.l2;
            previous.r2 = block.r2;
        }
        else {
            bands.push({l1: block.l1, l2: block.l2, r1: block.r1, r2: block.r2});
        }
    });
    return bands;
}

function hasMovedLine(side, first, last) {
    return !allLines(first, last, line => !side.movedLines.has(line));
}

function allLines(first, last, condition) {
    for (let line = first; line <= last; line++) {
        if (!condition(line)) return false;
    }
    return true;
}

//the outermost moved AST nodes that are not in order with the rest of the code, where consecutive nodes moved together share a band
function movedConnectors(mappings, left, right, blocks) {
    const leftBlock = new Map();
    const rightBlock = new Map();
    blocks.forEach(block => {
        for (let line = block.l1; line <= block.l2; line++) leftBlock.set(line, block);
        for (let line = block.r1; line <= block.r2; line++) rightBlock.set(line, block);
    });
    const isInOrder = (l, r) => leftBlock.has(l) && leftBlock.get(l) === rightBlock.get(r);
    const nodes = [];
    const bands = [];
    mappings.slice().sort((a, b) => a[0] - b[0] || b[1] - a[1]).forEach(mapping => {
        const kinds1 = left.kindsByNode.get(mapping[0] + ':' + mapping[1]);
        const kinds2 = right.kindsByNode.get(mapping[2] + ':' + mapping[3]);
        if (!kinds1 || !kinds2 || ![...kinds1].some(isMovedKind) || ![...kinds2].some(isMovedKind)) return;
        const l1 = left.lineAt(mapping[0]), l2 = left.lastLineOf(mapping[0], mapping[1]);
        const r1 = right.lineAt(mapping[2]), r2 = right.lastLineOf(mapping[2], mapping[3]);
        //the first or the last statement of a moved block in order can be deleted or inserted
        if (isInOrder(l1, r1) || isInOrder(l2, r2)) return;
        if (nodes.some(node => node[0] <= mapping[0] && mapping[1] <= node[1] && node[2] <= mapping[2] && mapping[3] <= node[3])) return;
        nodes.push(mapping);
        const band = bands.find(other => l1 >= other.l1 && r1 >= other.r1 &&
            (l1 <= other.l2 || left.adjacent(other.l2, l1)) && (r1 <= other.r2 || right.adjacent(other.r2, r1)));
        if (band) {
            band.l2 = Math.max(band.l2, l2);
            band.r2 = Math.max(band.r2, r2);
        }
        else {
            bands.push({l1, l2, r1, r2});
        }
    });
    return bands;
}

//the distance of the mouse from the line connecting the middle of the two ends
function distanceToLine({l1, l2, r1, r2}, {x, y}) {
    const start = (l1 + l2) / 2;
    const height = (r1 + r2) / 2 - start;
    let distance = Infinity;
    for (let i = 1; i < CONNECTOR_CURVE.length; i++) {
        const from = CONNECTOR_CURVE[i - 1];
        const dx = CONNECTOR_CURVE[i].x - from.x;
        const dy = (CONNECTOR_CURVE[i].y - from.y) * height;
        const mx = x - from.x;
        const my = y - start - from.y * height;
        const t = Math.min(1, Math.max(0, (mx * dx + my * dy) / (dx * dx + dy * dy)));
        distance = Math.min(distance, Math.hypot(mx - t * dx, my - t * dy));
    }
    return distance;
}

//the mouse is between the curves connecting the top and the bottom of the two ends
function isInArea({l1, l2, r1, r2}, {x, y}) {
    const i = CONNECTOR_CURVE.findIndex(point => point.x >= x);
    if (i === -1) return false;
    const fraction = CONNECTOR_CURVE[i].y;
    return l1 + (r1 - l1) * fraction <= y && y <= l2 + (r2 - l2) * fraction;
}

function addConnectors(config, mappings, leftEditor, rightEditor) {
    const leftContainer = document.getElementById(config.lcid);
    const rightContainer = document.getElementById(config.rcid);
    const strip = document.createElement('div');
    strip.className = 'connectors';
    strip.style.flex = '0 0 ' + CONNECTOR_STRIP_WIDTH + 'px';
    const svg = document.createElementNS(SVG_NAMESPACE, 'svg');
    svg.setAttribute('width', CONNECTOR_STRIP_WIDTH);
    strip.appendChild(svg);
    const row = leftContainer.parentElement.parentElement;
    row.classList.add('with-connectors');
    row.insertBefore(strip, rightContainer.parentElement);

    const {inOrder, moved} = computeConnectors(config, mappings);
    const connectors = inOrder.map(band => createConnector(band, false)).concat(moved.map(band => createConnector(band, true)));

    function createConnector(band, isMoved) {
        const group = document.createElementNS(SVG_NAMESPACE, 'g');
        group.setAttribute('class', isMoved ? 'connector connector-moved' : 'connector');
        group.style.color = getEditColor('moved');
        const path = name => {
            const element = document.createElementNS(SVG_NAMESPACE, 'path');
            element.setAttribute('class', name);
            group.appendChild(element);
            return element;
        };
        const connector = {band, group, isMoved, area: path('connector-area')};
        if (isMoved) {
            connector.line = path('connector-line');
        }
        svg.appendChild(group);
        return connector;
    }
    //scrolls the connected code side-by-side, with its first lines at the same height
    //the side with entirely visible code does not move, unless the other side cannot scroll that far or its code does not fit below
    function align(band) {
        const [l1, l2] = verticalRange(leftEditor, band.l1, band.l2);
        const [r1, r2] = verticalRange(rightEditor, band.r1, band.r2);
        const height = Math.min(leftEditor.getLayoutInfo().height, rightEditor.getLayoutInfo().height);
        const PADDING = monaco.editor.EditorOption.padding;
        //the furthest that the editor can scroll without blank space after its last line, which is negative when all lines are visible
        const maxScrollTop = editor => editor.getContentHeight() - editor.getOption(PADDING).bottom - editor.getLayoutInfo().height;
        //adds as much blank space after the last line as needed to scroll that far, and removes the space added for another band
        const scrollTo = (editor, scrollTop) => {
            const bottom = scrollTop > 0 ? Math.max(0, Math.ceil(scrollTop - maxScrollTop(editor))) : 0;
            editor.updateOptions({padding: {top: editor.getOption(PADDING).top, bottom}});
            editor.setScrollTop(scrollTop);
        };
        //the right editor starts lower or higher than the left one when only one of the file names is wrapped
        const offset = rightContainer.getBoundingClientRect().top - leftContainer.getBoundingClientRect().top;
        const leftTop = l1 - leftEditor.getScrollTop();
        const rightTop = r1 - rightEditor.getScrollTop();
        const isVisible = (top, bottom) => top >= 0 && bottom <= height;
        const margin = 2 * leftEditor.getOption(monaco.editor.EditorOption.lineHeight);
        //the height of the first lines from the top of the left editor
        let top = margin;
        if (isVisible(leftTop, leftTop + l2 - l1)) top = leftTop;
        else if (isVisible(rightTop, rightTop + r2 - r1)) top = rightTop + offset;
        top = Math.min(top, Math.max(margin, height - Math.max(l2 - l1, r2 - r1)));
        //the heights that both editors can scroll to, preferably without blank space
        const lowest = Math.max(l1 - Math.max(0, maxScrollTop(leftEditor)), r1 - Math.max(0, maxScrollTop(rightEditor)) + offset);
        const highest = Math.min(l1, r1 + offset);
        top = Math.min(Math.max(top, lowest), highest);
        scrollTo(leftEditor, l1 - top);
        scrollTo(rightEditor, r1 - top + offset);
    }
    function select(selected) {
        connectors.forEach(connector => connector.group.classList.toggle('active', selected.includes(connector)));
    }
    function selectAt(editor, first, last) {
        editor.onMouseDown(event => {
            if (!event.target.position) return;
            const line = event.target.position.lineNumber - 1;
            select(connectors.filter(connector => connector.isMoved && connector.band[first] <= line && line <= connector.band[last]));
        });
    }
    //the connector that the mouse points at, instead of the one drawn last when the connectors are close to each other
    let mouse = null;
    function pointed() {
        if (!mouse || mouse.y < 0 || mouse.y > svg.clientHeight) return undefined;
        const visible = connectors.filter(connector => connector.ends);
        const lines = visible.filter(connector => connector.isMoved)
            .map(connector => ({connector, distance: distanceToLine(connector.ends, mouse)}))
            .filter(line => line.distance <= CONNECTOR_REACH)
            .sort((a, b) => a.distance - b.distance);
        if (lines.length > 0) return lines[0].connector;
        return visible.find(connector => !connector.isMoved && isInArea(connector.ends, mouse));
    }
    function hover() {
        const hovered = pointed();
        connectors.forEach(connector => connector.group.classList.toggle('hovered', connector === hovered));
        strip.style.cursor = hovered ? 'pointer' : '';
        return hovered;
    }
    function moveMouse(event) {
        const {left, top} = svg.getBoundingClientRect();
        mouse = {x: event.clientX - left, y: event.clientY - top};
        return hover();
    }
    strip.addEventListener('mousemove', moveMouse);
    strip.addEventListener('mouseleave', () => {
        mouse = null;
        hover();
    });
    strip.addEventListener('click', event => {
        const connector = moveMouse(event);
        if (!connector) return;
        select([connector]);
        align(connector.band);
    });
    selectAt(leftEditor, 'l1', 'l2');
    selectAt(rightEditor, 'r1', 'r2');

    //the top and bottom of the lines in the editor, which can be out of its visible area
    function verticalRange(editor, first, last) {
        const top = editor.getTopForLineNumber(first + 1);
        return [top, Math.max(top, editor.getBottomForLineNumber(last + 1))];
    }
    function draw() {
        //the strip starts above the editors, next to the file names
        const container = leftContainer.getBoundingClientRect();
        const top = container.top;
        const height = container.height;
        svg.style.top = (top - strip.getBoundingClientRect().top) + 'px';
        svg.setAttribute('height', height);
        const leftOffset = leftContainer.clientTop - leftEditor.getScrollTop();
        const rightOffset = rightContainer.getBoundingClientRect().top + rightContainer.clientTop - top - rightEditor.getScrollTop();
        const width = CONNECTOR_STRIP_WIDTH;
        const curve = (y1, y2) => `C ${width / 2} ${y1} ${width / 2} ${y2} ${width} ${y2}`;
        const curveBack = (y2, y1) => `C ${width / 2} ${y2} ${width / 2} ${y1} 0 ${y1}`;
        connectors.forEach(connector => {
            const band = connector.band;
            const [l1, l2] = verticalRange(leftEditor, band.l1, band.l2).map(y => y + leftOffset);
            const [r1, r2] = verticalRange(rightEditor, band.r1, band.r2).map(y => y + rightOffset);
            const visible = Math.max(l2, r2) >= 0 && Math.min(l1, r1) <= height;
            connector.group.style.display = visible ? '' : 'none';
            connector.ends = visible ? {l1, l2, r1, r2} : null;
            if (!visible) return;
            connector.area.setAttribute('d', `M 0 ${l1} ${curve(l1, r1)} L ${width} ${r2} ${curveBack(r2, l2)} Z`);
            if (connector.isMoved) {
                const y1 = (l1 + l2) / 2, y2 = (r1 + r2) / 2;
                connector.line.setAttribute('d', `M 0 ${y1} ${curve(y1, y2)}`);
            }
        });
        //the connectors can move under the mouse
        hover();
    }
    let scheduled = false;
    const schedule = () => {
        if (scheduled) return;
        scheduled = true;
        requestAnimationFrame(() => {
            scheduled = false;
            draw();
        });
    };
    [leftEditor, rightEditor].forEach(editor => {
        editor.onDidScrollChange(schedule);
        editor.onDidLayoutChange(schedule);
        //folding, expanding and wrapping change the height of the content
        editor.onDidContentSizeChange(schedule);
    });
    schedule();
}
