import {erstelleAbspann} from "./abspann.js?v=6";

const size = 10;
const rows = "ABCDEFGHIJ";
const shotSoundVariants = {
    hit: ["02", "03", "06", "09", "11", "14", "15", "41", "42", "44", "50", "51", "53", "54", "56", "57", "59", "60"],
    water: ["01", "02", "03", "04", "05", "06", "07", "08", "09", "12", "13", "14", "15"]
};
const sosVariants = [
    "sos/SOS-01-Klarer-Morseton", "sos/SOS-02-Tiefer-Bordfunk", "sos/SOS-03-Heller-Kuestenfunk",
    "sos/SOS-04-Roehrenfunk", "sos/SOS-06-Entfernter-Frachter", "sos/SOS-16-Funkkabine",
    "sos/SOS-20-Schwaches-Notsignal"
];
const gameSounds = new Map();
const play = document.querySelector("#play");
const startScreen = document.querySelector("#start-screen");
const startForm = document.querySelector("#start-form");
const start = document.querySelector("#start");
const createRequest = document.querySelector("#create-request");
const waitingForOpponent = document.querySelector("#waiting-for-opponent");
const requestsTable = document.querySelector("#requests-table");
const requestsList = document.querySelector("#requests-list");
const requestsEmpty = document.querySelector("#requests-empty");
const requestsError = document.querySelector("#requests-error");
const nachweis = startForm.dataset.nachweis;
const playerName = document.querySelector("#player-name");
const difficulty = document.querySelector("#difficulty");
const startError = document.querySelector("#start-error");
const setupScreen = document.querySelector("#setup-screen");
const gameScreen = document.querySelector("#game-screen");
const gameHeader = document.querySelector(".game-header");
const caption = document.querySelector("#game-caption");
const nation = document.querySelector("#nation");
const shipList = document.querySelector("#ship-list");
const orientation = document.querySelector("#orientation");
const orientationIcon = orientation.querySelector(".orientation-icon");
const orientationLabel = orientation.querySelector(".orientation-label");
const randomAll = document.querySelector("#random-all");
const randomRemaining = document.querySelector("#random-remaining");
const setupFeedback = document.querySelector("#setup-feedback");
const placementTimer = document.querySelector("#placement-timer");
const finish = document.querySelector("#finish");
const resume = document.querySelector("#resume");
const status = document.querySelector("#status");
const inaktivitaet = document.querySelector("#inaktivitaet");
const shotTimer = document.querySelector("#shot-timer");
const feedback = document.querySelector("#feedback");
const shots = document.querySelector("#shots");
const hits = document.querySelector("#hits");
const opponentShots = document.querySelector("#opponent-shots");
const opponentHits = document.querySelector("#opponent-hits");
const unknown = document.querySelector("#unknown");
const sunk = document.querySelector("#sunk");
const ownFleet = document.querySelector("#own-fleet");
const targetGrid = document.querySelector("#target");
const target = makeBoard(targetGrid, fire);
const ownGrid = document.querySelector("#own");
const own = makeBoard(ownGrid);
const placementGrid = document.querySelector("#placement");
const placement = makeBoard(placementGrid, clickPlacement);
let game;
let busy = false;
let showingStart = true;
let screen = "START";
let selectedShip;
let draggedShip;
let vertical = false;
let shipCards = [];
let listedNation;
let renderedPlacementFleet;
let pulseGameId;
let lastPulsedShot;
let fleetGameId;
let renderedOwnBoard;
let renderedTargetShipCount;
let audioContext;
let lobbyRequests = [];
let lobbyLoaded = false;
let lobbyLoading = false;
let lobbyTicket;
let lobbyExpiryTimer;
let matchLoading = false;

const abspann = erstelleAbspann({
    spielfeldgroesse: size,
    getAudioContext: () => audioContext,
    bereiteTonVor: prepareShotAudio,
    ladeTon: loadGameSound
});

ownGrid.addEventListener("animationend", event => {
    if (event.animationName === "own-board-shot-pulse" || event.animationName === "own-board-shot-steady") {
        event.target.classList.remove("shot-pulse", "shot-pulse-hit");
    }
});

function coordinate(cell) {
    return rows[Math.floor(cell / size)] + (cell % size + 1);
}

function makeBoard(board, onClick) {
    const fragment = document.createDocumentFragment();
    const cells = [];
    function axis(label) {
        const element = document.createElement("span");
        element.className = "axis";
        element.textContent = label;
        fragment.append(element);
    }
    axis("");
    for (let i = 1; i <= size; i++) axis(i);

    for (let i = 0; i < size * size; i++) {
        const row = Math.floor(i / size);
        if (i % size === 0) axis(rows[row]);
        const element = document.createElement(onClick ? "button" : "span");
        element.className = (row + i % size) % 2 === 0 ? "cell light" : "cell";
        if (onClick) {
            element.type = "button";
            element.dataset.cell = i;
            element.addEventListener("click", () => onClick(i));
        }
        fragment.append(element);
        cells.push(element);
    }
    board.append(fragment);
    return cells;
}

function drawBoard(cells, board, interactive, canShoot) {
    const labels = {".": "Unbeschossen", s: "Schiff", t: "Schiffstreffer", w: "Wassertreffer"};
    cells.forEach((cell, i) => {
        const state = board[i];
        cell.classList.toggle("ship", state === "s");
        cell.classList.toggle("hit", state === "t");
        cell.setAttribute("aria-label", coordinate(i) + " · " + labels[state]);
        if (interactive) cell.setAttribute("aria-disabled", String(!canShoot));
        if (cell.dataset.state === state) return;
        cell.dataset.state = state;
        cell.replaceChildren();
        if (state === "t" || state === "w") {
            const mark = document.createElement("span");
            mark.className = state === "t" ? "fire" : "dot";
            mark.setAttribute("aria-hidden", "true");
            if (state === "t") mark.textContent = "🔥";
            cell.append(mark);
        }
    });
}

function pulseOpponentShot() {
    if (pulseGameId !== game.id) {
        pulseGameId = game.id;
        lastPulsedShot = undefined;
        ownGrid.classList.remove("shot-pulse", "shot-pulse-hit");
        own.forEach(cell => cell.classList.remove("shot-pulse", "shot-pulse-hit"));
    }
    const shot = game.lastShot;
    if (!shot || shot.shooter === "PLAYER") return;
    const shotId = shot.number ?? shot.cell;
    if (shotId === lastPulsedShot) return;

    lastPulsedShot = shotId;
    const highlight = shot.cell === null ? ownGrid : own[shot.cell];
    if (highlight.classList.contains("shot-pulse")) {
        highlight.classList.remove("shot-pulse");
        // Commit the removal so consecutive shots on the same field restart the animation.
        void highlight.offsetWidth;
    }
    highlight.classList.toggle("shot-pulse-hit", shot.result !== "WATER");
    highlight.classList.add("shot-pulse");
}

function renderBoardShips(board, ships) {
    board.querySelectorAll(".board-ship").forEach(graphic => graphic.remove());
    board.classList.toggle("has-ship-graphics", ships.length > 0);
    for (const {type, start, direction} of ships) {
        const vertical = direction === "VERTICAL";
        const row = Math.floor(start / size) + 2;
        const column = start % size + 2;
        const width = vertical ? 1 : type.length;
        const height = vertical ? type.length : 1;
        const namespace = "http://www.w3.org/2000/svg";
        const graphic = document.createElementNS(namespace, "svg");
        graphic.classList.add("board-ship");
        graphic.setAttribute("aria-hidden", "true");
        graphic.setAttribute("viewBox", "0 0 " + width + " " + height);
        graphic.setAttribute("preserveAspectRatio", "none");
        graphic.style.gridRow = row + " / span " + height;
        graphic.style.gridColumn = column + " / span " + width;

        const image = document.createElementNS(namespace, "image");
        image.setAttribute("href", type.image);
        image.setAttribute("width", String(type.length));
        image.setAttribute("height", "1");
        image.setAttribute("preserveAspectRatio", "none");
        if (vertical) image.setAttribute("transform", "translate(1 0) rotate(90)");
        graphic.append(image);
        board.append(graphic);
    }
}

function fleetRow(type, visibleHits) {
    const row = document.createElement("li");
    row.className = "fleet-ship";
    row.append(...fleetShipContent(type, visibleHits));
    return row;
}

function fleetShipContent(type, visibleHits) {
    const graphic = document.createElement("span");
    graphic.className = "fleet-ship-graphic";
    graphic.style.setProperty("--ship-length", type.length);
    graphic.setAttribute("aria-hidden", "true");
    const image = document.createElement("img");
    image.src = type.image;
    image.alt = "";
    image.draggable = false;
    graphic.append(image);

    const details = document.createElement("span");
    details.className = "fleet-ship-details";
    const name = document.createElement("strong");
    name.textContent = type.name;
    const shipClass = document.createElement("small");
    shipClass.textContent = type.shipClass;
    const summary = document.createElement("small");
    summary.textContent = type.length + " Felder";
    if (visibleHits) {
        const markers = document.createElement("span");
        markers.className = "fleet-ship-markers";
        let hits = 0;
        visibleHits.forEach((hit, offset) => {
            if (!hit) return;
            hits++;
            const marker = document.createElement("span");
            marker.className = "fleet-ship-hit";
            marker.style.gridColumn = String(offset + 1);
            markers.append(marker);
        });
        graphic.append(markers);
        let state = "Intakt";
        if (hits === type.length) state = "Versenkt";
        else if (hits > 0) state = hits + " getroffen";
        summary.textContent += " · " + state;
    }
    details.append(name, shipClass, summary);
    return [graphic, details];
}

function shipHits(board, {type, start, direction}) {
    const step = direction === "VERTICAL" ? size : 1;
    return Array.from({length: type.length}, (_, offset) => board[start + offset * step] === "t");
}

function renderFleets() {
    const ships = game.ownFleet ?? [];
    const newGame = fleetGameId !== game.id;
    if (newGame) {
        fleetGameId = game.id;
        renderBoardShips(ownGrid, ships);
    }
    if (newGame || renderedOwnBoard !== game.own) {
        renderedOwnBoard = game.own;
        ownFleet.replaceChildren(...ships.map(ship => fleetRow(ship.type, shipHits(game.own, ship))));
    }
    const revealed = game.revealed ?? [];
    const targetShipCount = game.sunk.length + revealed.length;
    if (newGame || renderedTargetShipCount !== targetShipCount) {
        renderedTargetShipCount = targetShipCount;
        renderBoardShips(targetGrid, [...game.sunk, ...revealed]);
        unknown.hidden = revealed.length > 0;
        unknown.textContent = game.unknown === 1 ? "1 unbekanntes Schiff" : game.unknown + " unbekannte Schiffe";
        sunk.replaceChildren(...game.sunk.map(({type}) => fleetRow(type, Array(type.length).fill(true))));
    }
}

function render() {
    const nextScreen = showingStart ? "START" : game.phase;
    startScreen.hidden = nextScreen !== "START";
    setupScreen.hidden = nextScreen !== "SETUP";
    gameScreen.hidden = nextScreen !== "PLAY";
    play.hidden = nextScreen !== "PLAY" || (game.mode === "HUMAN" && !game.finished);
    play.disabled = busy;
    start.disabled = busy || Boolean(lobbyTicket);
    caption.hidden = nextScreen === "START";
    if (nextScreen !== "START") {
        const opponent = game.mode === "HUMAN" ? "Gegen " + game.opponentName : "Gegen den Computer";
        caption.textContent = [game.playerName || playerName?.value.trim(), game.nation, game.difficulty, opponent]
            .filter(Boolean).join(" · ");
    }
    if (nextScreen === "START") renderLobby();
    if (nextScreen === "SETUP") renderSetup();
    if (nextScreen === "PLAY") renderGame();
    if (screen !== nextScreen) {
        gameHeader.classList.toggle("placement-header", nextScreen === "SETUP");
        if (nextScreen === "PLAY") gameScreen.prepend(gameHeader);
        else startScreen.before(gameHeader);
        const headings = {START: "#start-heading", SETUP: "#setup-heading", PLAY: "#target-heading"};
        document.querySelector(headings[nextScreen]).focus();
        screen = nextScreen;
    }
    abspann.zeigeAbspann(game, nextScreen);
}

function renderGame() {
    drawBoard(target, game.target, true, canFire());
    drawBoard(own, game.own, false, false);
    renderFleets();
    pulseOpponentShot();
    resume.hidden = busy || game.finished || game.turn !== "COMPUTER";

    zeigeZugstatus(game);
    updateCountdowns();
    shots.textContent = game.shots;
    hits.textContent = game.hits;
    opponentShots.textContent = game.opponentShots;
    opponentHits.textContent = game.opponentHits;
    zeigeVerpassteSchuesse(game);
}

/** Zeigt im Duell alle Zeitüberschreitungen je Spieler, unabhängig von der aktuellen Serie. */
export function zeigeVerpassteSchuesse(stand)
{
    const eigene = document.querySelector("#missed-shots");
    const gegner = document.querySelector("#opponent-missed-shots");
    eigene.parentElement.hidden = stand.mode !== "HUMAN";
    gegner.parentElement.hidden = stand.mode !== "HUMAN";
    eigene.textContent = stand.missedShots ?? 0;
    gegner.textContent = stand.opponentMissedShots ?? 0;
}

/** Zeigt verpasste Züge nur an, während der Spieler auf den menschlichen Gegner wartet. */
export function zeigeZugstatus(stand)
{
    shotTimer.hidden = stand.mode !== "HUMAN" || stand.finished;
    const zugtext = {
        PLAYER: stand.winner ? "Du hast gewonnen" : "Du bist dran",
        COMPUTER: stand.winner ? "Der Computer hat gewonnen" : "Der Computer ist dran",
        OPPONENT: stand.opponentName + (stand.finished ? " hat gewonnen" : " ist dran")
    }[stand.winner ?? stand.turn];
    const ohneSieger = stand.inactivity ? "Spiel wurde abgebrochen - wg. Inaktivität" : "Unentschieden";
    const text = stand.finished && !stand.winner ? ohneSieger : zugtext;
    if (status.textContent !== text) status.textContent = text;

    const verpasst = stand.opponentMissedTurns ?? 0;
    const warnen = !shotTimer.hidden && stand.turn === "OPPONENT" && verpasst >= 2;
    const hinweis = warnen ? "Dein Gegner hat " + verpasst + " Züge in Folge verpasst." : "";
    if (inaktivitaet.textContent !== hinweis) inaktivitaet.textContent = hinweis;
    inaktivitaet.hidden = !warnen;
}

function renderSetup() {
    if (!nation.options.length) {
        nation.replaceChildren(...game.nations.map(option => new Option(option.label, option.id)));
    }
    nation.value = game.nation;
    const locked = !canEditPlacement();
    placementTimer.hidden = game.mode !== "HUMAN";
    updateCountdowns();
    nation.disabled = locked;
    orientation.disabled = locked;
    randomAll.disabled = locked;
    const allPlaced = game.placed === game.ships.length;
    randomRemaining.hidden = game.placed === 0 || allPlaced;
    randomRemaining.disabled = locked;
    const direction = vertical ? "Senkrecht" : "Waagerecht";
    if (orientationLabel.textContent !== direction) {
        orientationIcon.textContent = vertical ? "↕" : "↔";
        orientationLabel.textContent = direction;
        orientation.setAttribute("aria-label", "Ausrichtung: " + direction);
    }
    finish.disabled = locked || !allPlaced;

    if (listedNation !== game.nation) {
        shipCards = game.ships.map(({type}, index) => makeShipCard(type, index));
        shipList.replaceChildren(...shipCards.map(button => {
            const row = document.createElement("li");
            row.append(button);
            return row;
        }));
        listedNation = game.nation;
    }
    shipCards.forEach((button, index) => {
        const {placed} = game.ships[index];
        button.classList.toggle("is-placed", placed);
        button.draggable = !locked && !placed;
        button.disabled = locked;
        if (placed) {
            button.removeAttribute("aria-pressed");
            button.setAttribute("aria-description", "Platziert");
        } else {
            button.setAttribute("aria-pressed", String(index === selectedShip));
            button.removeAttribute("aria-description");
        }
    });
    drawBoard(placement, game.own, true, !locked && selectedShip !== undefined);
    const fleet = JSON.stringify(game.ownFleet);
    if (renderedPlacementFleet !== fleet) {
        renderBoardShips(placementGrid, game.ownFleet);
        renderedPlacementFleet = fleet;
    }
    const message = game.ready ? "Warten auf die Aufstellung von " + game.opponentName + "."
        : game.placed + " von " + game.ships.length + " Schiffen platziert.";
    if (setupFeedback.textContent !== message) setupFeedback.textContent = message;
}

function makeShipCard(type, index) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "fleet-ship ship-card";
    button.append(...fleetShipContent(type));

    button.addEventListener("click", () => {
        if (!canEditPlacement()) return;
        if (game.ships[index].placed) {
            run(async () => {
                game = await request("placement", "DELETE", String(index));
                selectedShip = index;
            });
        } else {
            selectShip(index);
        }
    });
    button.addEventListener("dragstart", event => {
        if (!canEditPlacement() || game.ships[index].placed) {
            event.preventDefault();
            return;
        }
        event.dataTransfer.setData("text/plain", type.shipClass);
        event.dataTransfer.effectAllowed = "move";
        draggedShip = index;
        selectShip(index);
    });
    button.addEventListener("dragend", endDrag);
    return button;
}

function selectShip(index) {
    selectedShip = index;
    renderSetup();
}

function isValidStart(cell) {
    const ship = game.ships[selectedShip];
    return ship?.[vertical ? "vertical" : "horizontal"][cell] === "1";
}

function clickPlacement(cell) {
    if (!canEditPlacement()) return;
    if (selectedShip !== undefined) {
        placeSelected(cell);
        return;
    }
    const ship = game.ownFleet.find(({type, start, direction}) => {
        const step = direction === "VERTICAL" ? size : 1;
        return Array.from({length: type.length}, (_, offset) => start + offset * step).includes(cell);
    });
    if (!ship) return;
    // ownFleet enthält platzierte Schiffe in derselben Reihenfolge wie ships.
    const position = game.ownFleet.indexOf(ship);
    const index = game.ships.map((option, index) => option.placed ? index : -1)
        .filter(index => index !== -1)[position];
    if (index === undefined) return;
    run(async () => {
        game = await request("placement", "DELETE", String(index));
        vertical = ship.direction === "VERTICAL";
        selectedShip = index;
    });
}

function placeSelected(cell) {
    if (!canEditPlacement() || selectedShip === undefined) return;
    if (!isValidStart(cell)) {
        setupFeedback.textContent = "Dieses Schiff kann auf " + coordinate(cell) + " nicht platziert werden.";
        return;
    }
    run(async () => {
        const direction = vertical ? "VERTICAL" : "HORIZONTAL";
        game = await request("placement", "POST", selectedShip + " " + cell + " " + direction);
        selectedShip = undefined;
        clearPreview();
    });
}

function clearPreview() {
    placementGrid.querySelectorAll(".preview-valid, .preview-invalid").forEach(cell => {
        cell.classList.remove("preview-valid", "preview-invalid");
    });
}

function endDrag() {
    draggedShip = undefined;
    clearPreview();
}

placementGrid.addEventListener("dragover", event => {
    if (busy || draggedShip === undefined) return;
    clearPreview();
    const cell = event.target.closest("[data-cell]");
    if (!cell) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = "move";
    showPlacementPreview(Number(cell.dataset.cell));
});

function showPlacementPreview(startCell) {
    clearPreview();
    const highlight = isValidStart(startCell) ? "preview-valid" : "preview-invalid";
    const axis = vertical ? Math.floor(startCell / size) : startCell % size;
    const length = Math.min(game.ships[selectedShip].type.length, size - axis);
    for (let i = 0; i < length; i++) {
        placement[startCell + i * (vertical ? size : 1)].classList.add(highlight);
    }
}

placementGrid.addEventListener("pointermove", event => {
    if (!canEditPlacement() || selectedShip === undefined || draggedShip !== undefined) return;
    const cell = event.target.closest("[data-cell]");
    if (cell) showPlacementPreview(Number(cell.dataset.cell));
});
placementGrid.addEventListener("pointerleave", clearPreview);
placementGrid.addEventListener("dragleave", event => {
    if (!placementGrid.contains(event.relatedTarget)) clearPreview();
});
placementGrid.addEventListener("drop", event => {
    if (draggedShip === undefined) return;
    event.preventDefault();
    endDrag();
    const cell = event.target.closest("[data-cell]");
    if (cell) placeSelected(Number(cell.dataset.cell));
});

let zugangBeendet = false;

async function request(path, method = "POST", body, id = game?.id) {
    if (zugangBeendet) throw new Error("Bitte Spiel erneut öffnen.");
    const headers = id ? {"X-Game-Id": id} : {};
    if (nachweis) headers["X-Spielseite"] = nachweis;
    const response = await fetch("./api/" + path, {method, headers, body});
    if ([401, 403, 503].includes(response.status)) {
        const meldung = await response.text();
        if (response.status !== 503) {
            document.querySelector(".game").textContent = meldung;
            zugangBeendet = true;
        }
        throw new Error(meldung);
    }
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    result.receivedAt = performance.now();
    return result;
}

function remainingTime() {
    return Math.max(0, game.remainingMillis - (performance.now() - game.receivedAt));
}

function updateCountdowns() {
    if (showingStart || game.mode !== "HUMAN" || game.finished) return;
    const timer = game.phase === "SETUP" ? placementTimer : shotTimer;
    const label = game.phase === "SETUP" ? "Zeit zum Platzieren" : "Verbleibende Zugzeit";
    const time = label + " · " + formatWaitingTime(Math.ceil(remainingTime() / 1000) * 1000);
    if (timer.textContent !== time) timer.textContent = time;
}

function canEditPlacement() {
    return !busy && !game.ready && (game.mode !== "HUMAN" || remainingTime() > 0);
}

function canFire() {
    return !busy && game && !game.finished && game.turn === "PLAYER"
        && (game.mode !== "HUMAN" || remainingTime() > 0);
}

function formatWaitingTime(milliseconds) {
    const seconds = Math.floor(milliseconds / 1000);
    const minutes = String(Math.floor(seconds / 60)).padStart(2, "0");
    return minutes + ":" + String(seconds % 60).padStart(2, "0");
}

function renderLobby() {
    clearTimeout(lobbyExpiryTimer);
    if (!showingStart) return;
    const now = performance.now();
    const waiting = Boolean(lobbyTicket);
    waitingForOpponent.hidden = !waiting;
    createRequest.disabled = busy || waiting;
    lobbyRequests = lobbyRequests.filter(entry => entry.expiresAt > now);
    requestsTable.hidden = lobbyRequests.length === 0;
    requestsEmpty.hidden = !lobbyLoaded || lobbyRequests.length > 0;
    const focusedRequest = document.activeElement?.dataset.requestId;
    let restoreFocus;
    requestsList.replaceChildren(...lobbyRequests.map(entry => {
        const row = document.createElement("tr");
        for (const value of [entry.name, entry.difficulty, formatWaitingTime(Math.max(0, now - entry.createdAt))]) {
            const cell = document.createElement("td");
            cell.textContent = value;
            row.append(cell);
        }
        const action = document.createElement("td");
        if (entry.id !== lobbyTicket?.id) {
            const join = document.createElement("button");
            join.type = "button";
            join.className = "setup-button";
            join.dataset.requestId = entry.id;
            join.textContent = "Beitreten";
            join.setAttribute("aria-label", "Spielanfrage von " + entry.name + " annehmen");
            join.disabled = busy || waiting;
            if (entry.id === focusedRequest && !join.disabled) restoreFocus = join;
            action.append(join);
        }
        row.append(action);
        return row;
    }));
    restoreFocus?.focus({preventScroll: true});
    const nextExpiry = Math.min(...lobbyRequests.map(entry => entry.expiresAt));
    if (Number.isFinite(nextExpiry)) lobbyExpiryTimer = setTimeout(renderLobby, Math.ceil(nextExpiry - now));
}

async function refreshLobby() {
    if (!showingStart || lobbyLoading) return;
    lobbyLoading = true;
    const requestedAt = performance.now();
    const ticket = lobbyTicket;
    try {
        if (ticket) {
            const state = await request("requests/status", "GET", undefined, ticket.token);
            if (ticket !== lobbyTicket || !showingStart) return;
            if (state.phase === "EXPIRED") {
                lobbyTicket = undefined;
                start.disabled = busy;
                startError.textContent = "Die Spielanfrage ist abgelaufen.";
            } else if (state.phase !== "WAITING") {
                enterGame(state);
                return;
            }
        }
        const {requests, lifetimeMillis} = await request("requests", "GET");
        if (!showingStart) return;
        lobbyRequests = requests.map(entry => ({
            id: entry.id,
            name: entry.name,
            difficulty: entry.difficulty,
            createdAt: requestedAt - entry.ageMillis,
            expiresAt: requestedAt - entry.ageMillis + lifetimeMillis
        }));
        lobbyLoaded = true;
        requestsError.textContent = "";
    } catch {
        requestsError.textContent = "Spielanfragen konnten gerade nicht geladen werden.";
    } finally {
        lobbyLoading = false;
        renderLobby();
    }
}

async function aktualisiereBestenliste() {
    if (!showingStart) return;
    try {
        const {entries} = await request("leaderboard", "GET");
        const table = document.querySelector("#leaderboard-table");
        table.hidden = entries.length === 0;
        document.querySelector("#leaderboard-empty").hidden = entries.length > 0;
        document.querySelector("#leaderboard-error").textContent = "";
        document.querySelector("#leaderboard-list").replaceChildren(...entries.map((entry, index) => {
            const row = document.createElement("tr");
            for (const value of [index + 1, entry.name, entry.difficulty, entry.points,
                entry.date.split("-").reverse().join(".")]) {
                const cell = document.createElement("td");
                cell.textContent = value;
                row.append(cell);
            }
            return row;
        }));
    } catch {
        document.querySelector("#leaderboard-error").textContent = "Bestenliste konnte nicht geladen werden.";
    }
}

function enterGame(state) {
    document.querySelector("#fortsetzen").hidden = true;
    lobbyTicket = undefined;
    selectedShip = undefined;
    vertical = false;
    showingStart = false;
    feedback.textContent = "";
    game = state;
    abspann.bereiteSiegermusikVor();
    render();
}

async function pollMatch() {
    if (showingStart || game.mode !== "HUMAN" || game.finished) return;
    updateCountdowns();
    if (busy || matchLoading) return;
    const previous = game;
    matchLoading = true;
    try {
        const state = await request("game", "GET");
        if (busy || showingStart || game !== previous) return;
        if (state.lastShot?.shooter === "OPPONENT" && state.lastShot.number !== previous.lastShot?.number) {
            // Multiple opponent shots can arrive between polls, including a sinking before the latest shot.
            const newSinkings = state.ownFleet.filter(ship => shipHits(state.own, ship).every(Boolean)
                && !shipHits(previous.own, ship).every(Boolean)).length;
            for (let i = 0; i < newSinkings; i++) playShotSound({result: "SUNK"});
            if (newSinkings === 0 || state.lastShot.result !== "SUNK") playShotSound(state.lastShot);
        }
        game = state;
        if (state.finished || state.phase !== previous.phase || state.turnNumber !== previous.turnNumber) render();
        else updateCountdowns();
    } catch {
        // Retain the current view and try the next poll.
    } finally {
        matchLoading = false;
    }
}

function prepareShotAudio() {
    if (!window.AudioContext) return;
    try {
        audioContext ??= new AudioContext();
    } catch {
        return;
    }
    if (audioContext.state !== "running") void audioContext.resume().catch(() => {});
}

function loadGameSound(name) {
    if (!gameSounds.has(name)) {
        const wav = "./sounds/" + name + ".wav";
        const antwort = name === "result-win"
            ? fetch("./sounds/result-win.mp3", {signal: AbortSignal.timeout(2500)})
                .then(response => response.status === 404 ? fetch(wav, {signal: AbortSignal.timeout(2500)}) : response)
            : fetch(wav, {signal: AbortSignal.timeout(2500)});
        const sound = antwort
            .then(response => {
                if (!response.ok) throw new Error("Sound unavailable");
                return response.arrayBuffer();
            })
            .then(bytes => audioContext.decodeAudioData(bytes))
            .catch(error => {
                gameSounds.delete(name);
                throw error;
            });
        gameSounds.set(name, sound);
    }
    return gameSounds.get(name);
}

async function takeShot(path, body) {
    const state = await request(path, "POST", body);
    playShotSound(state.lastShot);
    return state;
}

async function playShotSound(shot) {
    if (!shot || !audioContext) return;
    const sunk = shot.result === "SUNK";
    const category = shot.result === "WATER" ? "water" : "hit";
    const variants = sunk ? sosVariants : shotSoundVariants[category];
    const variant = variants[Math.floor(Math.random() * variants.length)];
    const name = sunk ? variant : category + "-" + variant;
    const fallback = sunk ? sosVariants[0] : category === "hit" ? "hit-01" : "water";
    try {
        const buffer = await loadGameSound(name).catch(error => {
            if (name === fallback) throw error;
            return loadGameSound(fallback);
        });
        if (audioContext.state !== "running") await audioContext.resume();
        const source = audioContext.createBufferSource();
        source.buffer = buffer;
        source.connect(audioContext.destination);
        source.start();
    } catch {
        // Audio failures must not interrupt the game.
    }
}

function wait(milliseconds) {
    return new Promise(resolve => setTimeout(resolve, milliseconds));
}

async function continueAfterShot() {
    while (!game.winner && game.turn === "COMPUTER") {
        render();
        await wait(game.computerWaitMillis ?? 1100);
        game = await takeShot("computer");
    }
}

async function run(action) {
    if (busy) return;
    busy = true;
    render();
    let error;
    try {
        await action();
    } catch (failure) {
        error = failure.message;
        if (game) {
            try {
                game = await request("game", "GET");
            } catch {
                // Keep the last state visible if the local server is unavailable.
            }
        }
    } finally {
        busy = false;
        if (game?.phase === "SETUP" && game.ships[selectedShip]?.placed) selectedShip = undefined;
        render();
        if (error) {
            const messages = {START: startError, SETUP: setupFeedback, PLAY: feedback};
            messages[screen].textContent = error;
        }
    }
}

function fire(cell) {
    if (!canFire()) return;
    prepareShotAudio();
    feedback.textContent = "";
    run(async () => {
        const body = game.mode === "HUMAN" ? cell + " " + game.turnNumber : String(cell);
        game = await takeShot("shot", body);
        if (game.mode === "COMPUTER") await continueAfterShot();
    });
}

function readPlayerName() {
    if (!playerName.value.trim()) {
        startError.textContent = "Gib einen Spielernamen ein.";
        playerName.focus();
        return;
    }
    startError.textContent = "";
    return playerName.value.trim();
}

requestsList.addEventListener("click", event => {
    const id = event.target.closest("button[data-request-id]")?.dataset.requestId;
    if (!id || busy || lobbyTicket || !startForm.reportValidity()) return;
    const name = nachweis ? undefined : readPlayerName();
    if (!nachweis && !name) return;
    prepareShotAudio();
    run(async () => {
        try {
            enterGame(await request("requests/" + id + "/join", "POST", name));
        } finally {
            if (showingStart) void refreshLobby();
        }
    });
});

/** Das Portal ermittelt die letzte Partie über die bestätigte Kennung. */
async function zeigeFortsetzung() {
    if (!nachweis) return;
    const knopf = document.querySelector("#fortsetzen");
    const {id} = await request("fortsetzen", "GET");
    if (!id || !showingStart || game) return;
    knopf.hidden = false;
    knopf.addEventListener("click", () => {
        if (busy || lobbyTicket) return;
        prepareShotAudio();
        run(async () => {
            enterGame(await request("game", "GET", undefined, id));
            await continueAfterShot();
        });
    });
}

startForm.addEventListener("submit", event => {
    event.preventDefault();
    if (busy || lobbyTicket) return;
    const name = nachweis ? undefined : readPlayerName();
    if (!nachweis && !name) return;
    prepareShotAudio();
    const auswahl = difficulty.value + (nachweis ? "" : "\n" + name);
    if (event.submitter === createRequest) {
        run(async () => {
            lobbyTicket = await request("requests", "POST", auswahl);
            void refreshLobby();
        });
        return;
    }
    run(async () => {
        enterGame(await request("setup", "POST", auswahl));
    });
});
nation.addEventListener("change", () => {
    const selection = nation.value;
    run(async () => {
        game = await request("nation", "POST", selection);
        selectedShip = undefined;
    });
});
orientation.addEventListener("click", () => {
    vertical = !vertical;
    renderSetup();
});
for (const [button, mode] of [[randomAll, "ALL"], [randomRemaining, "REMAINING"]]) {
    button.addEventListener("click", () => run(async () => {
        game = await request("placement/random", "POST", mode);
        selectedShip = undefined;
    }));
}
finish.addEventListener("click", () => run(async () => {
    game = await request("game");
}));
play.addEventListener("click", () => {
    showingStart = true;
    void aktualisiereBestenliste();
    render();
    void refreshLobby();
});
resume.addEventListener("click", () => {
    prepareShotAudio();
    run(async () => {
        game = await request("game", "GET");
        await continueAfterShot();
    });
});
render();
void refreshLobby();
void aktualisiereBestenliste();
void zeigeFortsetzung().catch(() => {
    startError.textContent = "Die letzte Partie konnte nicht geladen werden.";
});
setInterval(refreshLobby, 2000);
setInterval(aktualisiereBestenliste, 15000);
setInterval(pollMatch, 600);
