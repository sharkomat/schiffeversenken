const assert = require('node:assert/strict');
const { spawn, execFileSync } = require('node:child_process');
const { once } = require('node:events');
const { mkdir, mkdtemp, readFile, writeFile } = require('node:fs/promises');
const { createServer } = require('node:net');
const { resolve } = require('node:path');
const { setTimeout: warte } = require('node:timers/promises');
const test = require('node:test');

const php = process.env.PHP_SPIEL_TEST || 'php';
const basis = '/Apps/schiffeversenken';
const startzeit = 1_800_000_000_000;

async function freierPort() {
    const reservierung = createServer().listen(0, '127.0.0.1');
    await once(reservierung, 'listening');
    const { port } = reservierung.address();
    reservierung.close();
    await once(reservierung, 'close');
    return port;
}

async function starteServer(t, env) {
    const port = await freierPort();
    const wurzel = 'http://127.0.0.1:' + port;
    const prozess = spawn(php, ['-S', '127.0.0.1:' + port, '-t', 'target/php-site', 'php/router.php'], {
        env, stdio: ['ignore', 'ignore', 'pipe']
    });
    const geschlossen = once(prozess, 'close');
    let protokoll = '';
    prozess.stderr.setEncoding('utf8').on('data', daten => { protokoll += daten; });
    const stop = async () => {
        prozess.kill();
        await geschlossen;
    };
    t.after(stop);
    for (let versuch = 0; versuch < 60 && prozess.exitCode === null; versuch++) {
        try {
            const bereit = await fetch(wurzel + basis + '/api/leaderboard', { signal: AbortSignal.timeout(1000) });
            assert.equal(bereit.status, 200, protokoll);
            return { wurzel, stop };
        } catch (fehler) {
            if (fehler.code === 'ERR_ASSERTION') throw fehler;
            await warte(50);
        }
    }
    throw new Error('PHP-Server nicht erreichbar.\n' + protokoll);
}

async function anfrage(server, pfad, { methode = 'GET', token, inhalt, status = 200 } = {}) {
    const antwort = await fetch(server.wurzel + basis + '/api/' + pfad, {
        method: methode,
        headers: token ? { 'X-Game-Id': token } : {},
        body: inhalt,
        signal: AbortSignal.timeout(6000),
    });
    const daten = await antwort.json();
    assert.equal(antwort.headers.get('cache-control'), 'no-store');
    assert.match(antwort.headers.get('content-type'), /^application\/json; charset=utf-8$/i);
    if (status !== null) assert.equal(antwort.status, status, JSON.stringify(daten));
    return { status: antwort.status, daten };
}

function post(inhalt, token, status = 200) {
    return { methode: 'POST', token, inhalt, status };
}

async function einladung(server, name, stufe = 'MITTEL') {
    const { daten } = await anfrage(server, 'requests', post(stufe + '\n' + name, undefined, 201));
    return daten;
}

/** Auch bei einer langen Pause darf ein abgebrochenes Duell keine Bestenlistenplätze erzeugen. */
async function pruefeAbbruch(server, uhr, vorher)
{
    const angebot = await einladung(server, 'Inaktiv A');
    const beitritt = await anfrage(server, 'requests/' + angebot.id + '/join', post('Inaktiv B', undefined, 201));
    for (const token of [angebot.token, beitritt.daten.id])
    {
        await anfrage(server, 'placement', post('0 11 HORIZONTAL', token));
    }
    await uhr(500000);
    for (const token of [angebot.token, beitritt.daten.id])
    {
        const {daten} = await anfrage(server, 'game', {token});
        assert.equal(daten.finished, true);
        assert.equal(daten.inactivity, true);
        assert.equal(daten.winner, null);
        assert.equal(daten.points, 0);
        assert.equal(daten.opponentPoints, 0);
    }
    assert.deepEqual((await anfrage(server, 'leaderboard')).daten.entries, vorher);
}

async function pruefeSiegermusik(server) {
    const url = server.wurzel + basis + '/sounds/result-win';
    const alt = await fetch(url + '.wav', { signal: AbortSignal.timeout(6000) });
    assert.equal(alt.status, 404);
    const erwartet = await readFile('php/sounds/abspann/win-music.mp3').catch(fehler => {
        if (fehler.code !== 'ENOENT') throw fehler;
        return null;
    });
    const antwort = await fetch(url + '.mp3', { signal: AbortSignal.timeout(6000) });
    if (erwartet === null) {
        assert.equal(antwort.status, 404);
        return;
    }
    assert.equal(antwort.status, 200);
    assert.equal(antwort.headers.get('content-type'), 'audio/mpeg');
    assert.equal(antwort.headers.get('cache-control'), 'no-store');
    assert.deepEqual(Buffer.from(await antwort.arrayBuffer()), erwartet);
}

test('Parallele Beitritte und Züge, Persistenz, Fristen, Replay und Bestenliste', async t => {
    await mkdir('target', { recursive: true });
    execFileSync(php, ['php/paket.php'], { stdio: 'inherit' });
    const ordner = await mkdtemp(resolve('target/php-mehrprozess-'));
    const env = {
        ...process.env,
        SCHIFFE_KONFIG: resolve(__dirname, 'konfiguration.php'),
        SCHIFFE_TEST_ORDNER: ordner,
    };
    const uhr = ms => writeFile(resolve(ordner, 'uhr'), String(startzeit + ms));
    await uhr(0);
    execFileSync(php, ['php/datenbank.php', 'migrieren'], { env, stdio: 'inherit' });
    let erster = await starteServer(t, env);
    const zweiter = await starteServer(t, env);

    const ablauf = await einladung(erster, 'Ablauf');
    await uhr(180000);
    assert.equal((await anfrage(zweiter, 'requests/status', { token: ablauf.token })).daten.phase, 'EXPIRED');
    assert.deepEqual((await anfrage(zweiter, 'requests')).daten.requests, []);
    await anfrage(erster, 'requests/' + ablauf.id + '/join', post('Gast', undefined, 409));

    const ticket = await einladung(erster, 'Kai');
    const beitritt = 'requests/' + ticket.id + '/join';
    await anfrage(zweiter, beitritt, post('Kai', ticket.token, 409));
    const beitritte = await Promise.all([
        anfrage(erster, beitritt, post('kai', undefined, null)),
        anfrage(zweiter, beitritt, post('kai', undefined, null)),
    ]);
    assert.deepEqual(beitritte.map(antwort => antwort.status).sort(), [201, 409]);
    const gast = beitritte.find(antwort => antwort.status === 201).daten.id;
    assert.notEqual(gast, ticket.token);
    assert.equal((await anfrage(zweiter, 'requests/status', { token: ticket.token })).daten.remainingMillis, 60000);

    await anfrage(erster, 'placement', post('0 11 HORIZONTAL', ticket.token));
    await anfrage(zweiter, 'placement', post('0 11 HORIZONTAL', gast));
    await erster.stop();
    await zweiter.stop();
    erster = await starteServer(t, env);
    const dritter = await starteServer(t, env);
    assert.equal((await anfrage(erster, 'game', { token: gast })).daten.placed, 1);
    await uhr(240000);

    const szene = (await anfrage(dritter, 'game', { token: gast })).daten;
    assert.equal(szene.phase, 'PLAY');
    assert.equal(szene.target, '.'.repeat(100));
    assert.equal(szene.turn, 'OPPONENT');
    assert.equal(szene.remainingMillis, 12000);
    const schuesse = await Promise.all([
        anfrage(erster, 'shot', post('99 1', ticket.token, null)),
        anfrage(dritter, 'shot', post('99 1', ticket.token, null)),
    ]);
    assert.deepEqual(schuesse.map(antwort => antwort.status).sort(), [200, 409]);
    const wasser = (await anfrage(dritter, 'game', { token: gast })).daten;
    assert.equal(wasser.lastShot.cell, null);
    assert.equal(wasser.own[99], '.');
    assert.equal(wasser.opponentShots, 1);

    await uhr(252000);
    await anfrage(erster, 'shot', post('11 2', gast, 409));
    let zustand;
    for (let feld = 11; feld <= 15; feld++) {
        await uhr(252000 + feld);
        zustand = (await anfrage(erster, 'shot', post(feld + ' ' + (feld - 8), ticket.token))).daten;
    }
    assert.equal(zustand.finished, true);
    assert.equal(zustand.winner, 'PLAYER');
    assert.equal(zustand.lastShot.result, 'SUNK');
    assert.equal(zustand.points, 867);
    assert.equal(zustand.opponentPoints, 0);
    assert.deepEqual(zustand.replayHits.map(treffer => [treffer.cell, treffer.own, treffer.sunk]), [
        [11, false, false], [12, false, false], [13, false, false], [14, false, false], [15, false, true],
    ]);
    assert.equal(zustand.sunk[0].type.image, 'ships/Schlachtschiff.svg');
    const verloren = (await anfrage(dritter, 'game', { token: gast })).daten;
    assert.equal(verloren.revealed.length, 1);
    assert.equal(verloren.replayHits[0].own, true);
    const liste = (await anfrage(dritter, 'leaderboard')).daten.entries;
    assert.deepEqual(liste.map(eintrag => [eintrag.name, eintrag.points]), [['Kai', 867], ['kai', 0]]);
    const zweite = await einladung(erster, 'kai', 'SCHWER');
    await anfrage(dritter, 'requests/' + zweite.id + '/join', post('Kai', undefined, 201));
    await uhr(312016);
    await anfrage(erster, 'game', { token: zweite.token });
    assert.deepEqual((await anfrage(dritter, 'leaderboard')).daten.entries, liste);

    await pruefeAbbruch(erster, uhr, liste);

    for (const [datei, typ] of [['', 'text/html'], ['game.js', 'text/javascript'], ['abspann.js', 'text/javascript'],
        ['ships/Schlachtschiff.svg', 'image/svg+xml'], ['sounds/hit-01.wav', 'audio/wav'],
        ['sounds/sos/SOS-01-Klarer-Morseton.wav', 'audio/wav']]) {
        const antwort = await fetch(erster.wurzel + basis + '/' + datei);
        assert.equal(antwort.status, 200, datei);
        assert.ok(antwort.headers.get('content-type').startsWith(typ), datei);
        await antwort.arrayBuffer();
    }
    for (const datei of ['/api/leaderboard', basis + '/server/start.php', basis + '/index.php.bak',
        basis + '/sounds/hit.wav']) {
        assert.equal((await fetch(erster.wurzel + datei)).status, 404, datei);
    }
    await pruefeSiegermusik(erster);

    await uhr(7 * 86400000 + 313000);
    await anfrage(dritter, 'game', { token: gast, status: 404 });
    execFileSync(php, ['php/datenbank.php', 'bereinigen'], { env, stdio: 'inherit' });
    assert.deepEqual((await anfrage(erster, 'leaderboard')).daten.entries, liste);
});
