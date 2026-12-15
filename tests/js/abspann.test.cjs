const assert = require('node:assert/strict');
const test = require('node:test');

class Element {
    constructor() {
        this.children = [];
        this.events = {};
        this.attributes = {};
        this.dataset = {};
        this.style = {setProperty: (name, value) => { this.style[name] = value; }};
        this.open = false;
    }
    addEventListener(name, handler) { this.events[name] = handler; }
    setAttribute(name, value) { this.attributes[name] = value; }
    toggleAttribute(name, value) {
        if (value) this.setAttribute(name, '');
        else delete this.attributes[name];
    }
    append(...nodes) { this.children.push(...nodes); }
    replaceChildren(...nodes) { this.children = nodes; }
    showModal() { this.open = true; }
    close() { this.open = false; this.events.close(); }
}

test("Abspann zeigt das Ergebnis und wiederholt Treffer und Siegermusik", async t => {
    const dialog = new Element();
    const replay = new Element();
    const heading = new Element();
    const fleet = new Element();
    const points = new Element();
    const elements = {
        '#result-dialog': dialog, '#result-replay': replay, '#result-heading': heading, '#result-fleet': fleet,
        '#result-points': points, '#result-note': new Element()
    };
    let starts = 0;
    const stopZeiten = [];
    const lautstaerken = [];
    let tonVorbereitet = 0;
    const audio = {
        state: 'running', currentTime: 0, destination: {},
        createBufferSource: () => ({
            addEventListener() {}, connect(node) { return node; }, disconnect() {},
            start() { starts++; }, stop(zeit) { stopZeiten.push(zeit); }
        }),
        createGain: () => ({
            gain: {
                setValueAtTime(wert, zeit) { lautstaerken.push(['set', wert, zeit]); },
                linearRampToValueAtTime(wert, zeit) { lautstaerken.push(['ramp', wert, zeit]); },
                cancelScheduledValues(zeit) { lautstaerken.push(['cancel', zeit]); }
            },
            connect() {}, disconnect() {}
        })
    };
    const sounds = [];
    const document = {querySelector: selector => elements[selector], createElement: () => new Element()};
    const vorherigesDokument = globalThis.document;
    globalThis.document = document;
    t.after(() => {
        if (vorherigesDokument === undefined) delete globalThis.document;
        else globalThis.document = vorherigesDokument;
    });
    const {erstelleAbspann} = await import("../../php/public/abspann.js");
    const abspann = erstelleAbspann({
        spielfeldgroesse: 10, getAudioContext: () => audio,
        bereiteTonVor: () => tonVorbereitet++,
        ladeTon: async name => { sounds.push(name); return {duration: 22}; }
    });
    const ship = (start, name) => ({start, direction: 'HORIZONTAL', type: {name, length: 2, image: 'test.svg'}});
    const spielstand = {
        id: '1', finished: true, winner: 'PLAYER', ownFleet: [ship(20, 'Eigenes Schiff')],
        playerName: 'Kai', opponentName: 'Computer', points: 884, opponentPoints: 123,
        sunk: [ship(8, 'Versenktes Schiff')], revealed: [ship(30, 'Überlebendes Schiff')],
        replayHits: [{own: false, cell: 8, timeMillis: 500, sunk: false},
            {own: false, cell: 9, timeMillis: 500, sunk: true}]
    };
    abspann.zeigeAbspann(spielstand, 'PLAY');
    await new Promise(setImmediate);
    assert.equal(dialog.open, true);
    assert.equal(heading.textContent, 'Gewonnen');
    assert.equal(points.textContent, 'Computer: 123 Punkte · Kai: 884 Punkte');
    assert.equal(fleet.children.length, 3);
    assert.ok('data-sunk' in fleet.children[0].attributes);
    assert.equal(fleet.children[0].children[0].style['--sink-time'], '15700ms');
    const markers = fleet.children[0].children[0].children[1].children;
    assert.deepEqual(markers.map(marker => marker.style['--hit-time']), ['900ms', '15000ms']);
    assert.equal(starts, 1);
    assert.deepEqual(lautstaerken, [
        ['set', 0, 0], ['ramp', 0.45, 1.2], ['set', 0.45, 20.8], ['ramp', 0, 22],
    ]);
    assert.equal(replay.hidden, false);
    const original = fleet.children[0];
    abspann.zeigeAbspann(spielstand, 'PLAY');
    assert.equal(fleet.children[0], original);
    audio.currentTime = 0.6;
    replay.events.click();
    assert.notEqual(fleet.children[0], original);
    await new Promise(setImmediate);
    assert.equal(tonVorbereitet, 1);
    assert.equal(starts, 2);
    assert.deepEqual(lautstaerken.slice(4, 7), [
        ['cancel', 0.6], ['set', 0.225, 0.6], ['ramp', 0, 0.6 + 1.2],
    ]);
    assert.deepEqual(stopZeiten, [0.6 + 1.2]);
    audio.currentTime = 5;
    abspann.zeigeAbspann(spielstand, 'START');
    assert.equal(dialog.open, false);
    assert.deepEqual(lautstaerken.slice(-3), [['cancel', 5], ['set', 0.45, 5], ['ramp', 0, 6.2]]);
    assert.deepEqual(stopZeiten, [0.6 + 1.2, 6.2]);
    abspann.zeigeAbspann({...spielstand, id: '2', winner: 'COMPUTER'}, 'PLAY');
    assert.equal(heading.textContent, 'Verloren');
    abspann.zeigeAbspann({...spielstand, id: '2'}, 'START');
    abspann.zeigeAbspann({...spielstand, id: '3', winner: null, ownFleet: [], sunk: [], revealed: [], replayHits: []}, 'PLAY');
    assert.equal(heading.textContent, 'Unentschieden');
    assert.equal(replay.hidden, true);
    assert.deepEqual(sounds, ['result-win', 'result-win']);
});

/** Bei Inaktivität zeigt der Untertitel den Grund für Sieg, Niederlage oder Abbruch. */
test("Abspann bei Inaktivität", async t =>
{
    const elemente = new Map();
    function finde(id)
    {
        if (!elemente.has(id)) elemente.set(id, new Element());
        return elemente.get(id);
    }
    const vorher = globalThis.document;
    globalThis.document = {querySelector: finde};
    t.after(() => { if (vorher) globalThis.document = vorher; else delete globalThis.document; });
    const {erstelleAbspann} = await import("../../php/public/abspann.js");
    const abspann = erstelleAbspann({getAudioContext: () => null});
    const daten = {finished: true, inactivity: true, ownFleet: [], sunk: [], revealed: [], replayHits: []};
    abspann.zeigeAbspann({...daten, id: 'a', winner: null}, 'PLAY');
    assert.equal(finde('#result-heading').textContent, 'Spiel wurde abgebrochen');
    assert.equal(finde('#result-points').hidden, true);
    assert.equal(finde('#result-points').textContent, '');
    assert.equal(finde('#result-note').hidden, false);
    assert.equal(finde('#result-note').textContent, 'wg. Inaktivität');
    abspann.zeigeAbspann({...daten, id: 'b', winner: 'PLAYER', points: 60, opponentPoints: -50}, 'PLAY');
    assert.equal(finde('#result-heading').textContent, 'Du hast gewonnen');
    assert.equal(finde('#result-note').hidden, false);
    assert.equal(finde('#result-note').textContent, 'Dein Gegner macht nicht mehr mit!');
    assert.equal(finde('#result-points').hidden, false);
    assert.ok(finde('#result-points').textContent.includes('60 Punkte'));
    assert.ok(finde('#result-points').textContent.includes('-50 Punkte'));
    abspann.zeigeAbspann({...daten, id: 'c', winner: 'OPPONENT', points: -50, opponentPoints: 60}, 'PLAY');
    assert.equal(finde('#result-heading').textContent, 'Du hast verloren');
    assert.equal(finde('#result-note').hidden, false);
    assert.equal(finde('#result-note').textContent, 'Du hast fünf Züge in Folge verpasst.');
    assert.equal(finde('#result-points').hidden, false);
});
