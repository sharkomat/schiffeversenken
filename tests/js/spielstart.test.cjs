const assert = require('node:assert/strict');
const test = require('node:test');

function element() {
    return {
        dataset: {},
        events: new Map(),
        options: [],
        style: {setProperty() {}},
        classList: {toggle() {}},
        addEventListener(type, handler) { this.events.set(type, handler); },
        append() {},
        before() {},
        focus() {},
        querySelector: element,
        querySelectorAll: () => [],
        removeAttribute() {},
        replaceChildren(...children) { this.children = children; },
        setAttribute() {}
    };
}

/** Simuliert die Startseite mit lokalem Namensfeld oder mit Portalnachweis. */
function startseite(t, portal)
{
    const selectors = new Map();
    const finde = selector => {
        if (!selectors.has(selector)) selectors.set(selector, element());
        return selectors.get(selector);
    };
    if (portal)
    {
        selectors.set('#player-name', null);
        finde('#start-form').dataset.nachweis = 'testnachweis';
    }
    globalThis.document = {
        querySelector: finde,
        createElement: element,
        createDocumentFragment: element
    };
    globalThis.window = {};
    globalThis.Option = class {};
    t.after(() => {
        delete globalThis.document;
        delete globalThis.window;
        delete globalThis.Option;
    });
    t.mock.method(globalThis, 'setInterval', () => {});
    return finde;
}

/** Prüft den Nachweis der Anfragen und simuliert die Antwort zur Aufstellung. */
function spielanfragen(t, portal)
{
    const anfragen = [];
    t.mock.method(globalThis, 'fetch', async (url, options) => {
        assert.equal(options.headers['X-Spielseite'], portal ? 'testnachweis' : undefined);
        if (url === './api/fortsetzen') return Response.json({id: null});
        if (url === './api/requests') return Response.json({requests: [], lifetimeMillis: 180000});
        anfragen.push([url, options.method, options.body]);
        if (url === './api/leaderboard') return Response.json({entries: []});
        return Response.json({
            id: 'test-partie', phase: 'SETUP', mode: 'COMPUTER', difficulty: 'Mittel',
            nation: 'DEUTSCHLAND', nations: [{label: 'Deutschland', id: 'DEUTSCHLAND'}],
            own: '.'.repeat(100), ownFleet: [], placed: 0,
            ships: [{placed: false, type: {name: 'Fregatte', shipClass: 'Testklasse', length: 3}}]
        });
    });

    return anfragen;
}

/** Prüft, dass nur der lokale Start einen frei gewählten Namen übermittelt. */
async function pruefeSpielstart(t, portal)
{
    const finde = startseite(t, portal);
    const anfragen = spielanfragen(t, portal);
    await import('../../php/public/game.js?portal=' + portal);
    assert.equal(finde('#start-screen').hidden, false);
    assert.equal(finde('#setup-screen').hidden, true);

    if (!portal) finde('#player-name').value = 'Testspieler';
    finde('#difficulty').value = 'MITTEL';
    finde('#start-form').events.get('submit')({submitter: finde('#start'), preventDefault() {}});
    await new Promise(setImmediate);

    assert.deepEqual(anfragen, [
        ['./api/leaderboard', 'GET', undefined],
        ['./api/setup', 'POST', portal ? 'MITTEL' : 'MITTEL\nTestspieler']
    ]);
    assert.equal(finde('#start-screen').hidden, true);
    assert.equal(finde('#setup-screen').hidden, false);
    assert.equal(finde('#ship-list').children.length, 1);
    assert.equal(finde('#setup-feedback').textContent, '0 von 1 Schiffen platziert.');
}

test('Schiffsaufstellung mit lokalem Namen', t => pruefeSpielstart(t, false));
test('Schiffsaufstellung mit Portalkonto ohne Namensfeld', t => pruefeSpielstart(t, true));

/** Die Statistik zeigt beide Gesamtsummen nur im Mehrspielermodus. */
test('Verpasste Schüsse nach Spieler und Spielmodus', async t =>
{
    const finde = startseite(t, false);
    spielanfragen(t, false);
    const {zeigeVerpassteSchuesse} = await import('../../php/public/game.js?statistik');
    const eigene = finde('#missed-shots');
    const gegner = finde('#opponent-missed-shots');
    eigene.parentElement = {};
    gegner.parentElement = {};
    zeigeVerpassteSchuesse({mode: 'HUMAN', missedShots: 3, opponentMissedShots: 5, finished: true});
    assert.equal(eigene.parentElement.hidden, false);
    assert.equal(gegner.parentElement.hidden, false);
    assert.equal(eigene.textContent, 3);
    assert.equal(gegner.textContent, 5);
    zeigeVerpassteSchuesse({mode: 'COMPUTER'});
    assert.equal(eigene.parentElement.hidden, true);
    assert.equal(gegner.parentElement.hidden, true);
});

/** Der Hinweis erscheint ab zwei Aussetzern und verschwindet bei Zugwechsel, Aktivität oder Spielende. */
test('Inaktivität nur während des gegnerischen Zugs anzeigen', async t =>
{
    const finde = startseite(t, false);
    spielanfragen(t, false);
    const {zeigeZugstatus} = await import('../../php/public/game.js?zugstatus');
    const hinweis = finde('#inaktivitaet');
    const stand = {mode: 'HUMAN', turn: 'OPPONENT', opponentName: 'Lea', finished: false};
    for (const anzahl of [1, 2, 3, 4, 0])
    {
        zeigeZugstatus({...stand, opponentMissedTurns: anzahl});
        assert.equal(hinweis.hidden, anzahl < 2);
        const text = anzahl < 2 ? '' : 'Dein Gegner hat ' + anzahl + ' Züge in Folge verpasst.';
        assert.equal(hinweis.textContent, text);
    }
    zeigeZugstatus({...stand, turn: 'PLAYER', opponentMissedTurns: 2});
    assert.equal(finde('#status').textContent, 'Du bist dran');
    assert.equal(hinweis.hidden, true);
    zeigeZugstatus({...stand, opponentMissedTurns: 5, finished: true, winner: 'PLAYER'});
    assert.equal(hinweis.hidden, true);
});
