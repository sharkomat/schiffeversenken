<?php
declare(strict_types=1);

if (PHP_SAPI !== 'cli')
{
    http_response_code(404);
    exit;
}

require dirname(__DIR__, 2) . '/php/app/portal.php';

function csrf_token(): string
{
    return $_SESSION['csrf'];
}

/** Zählt vollständige Prüfungen ohne Verbindung zu Piwigo oder einer Datenbank.
 * struktureller Test
 */
function app_zugriff_erfordern(string $ordner): array
{
    $GLOBALS['pruefungen']++;
    return ['kennung' => 'app:17', 'anzeigename' => 'Kai'];
}

function erwarteAnzahl(int $anzahl): void
{
    if ($GLOBALS['pruefungen'] !== $anzahl)
    {
        throw new RuntimeException('Falsche Anzahl vollständiger Prüfungen: ' . $GLOBALS['pruefungen']);
    }
}

/** Erst eine bestätigte Spielansicht erlaubt Folgeaktionen ohne Portalabfrage. */
function pruefeLaufendePartie(): array
{
    $seite = oeffneSpielseite();
    $_SERVER['HTTP_X_SPIELSEITE'] = $seite['nachweis'];
    $spieler = pruefeSpielanfrage('POST /api/requests', '');
    aktualisierePartiezugang($spieler, [201, ['id' => 'angebot', 'token' => 'gastgeber']]);
    $spieler = pruefeSpielanfrage('GET /api/requests/status', 'gastgeber');
    erwarteAnzahl(3);
    $zustand = ['id' => 'gastgeber', 'mode' => 'HUMAN', 'phase' => 'SETUP'];
    aktualisierePartiezugang($spieler, [200, $zustand]);
    foreach (['GET /api/game', 'POST /api/placement', 'POST /api/game', 'POST /api/shot'] as $aktion)
    {
        pruefeSpielanfrage($aktion, 'gastgeber');
    }
    erwarteAnzahl(3);
    return [$spieler, $zustand];
}

/** Eine andere Teilnahme, eine neue Partie oder ein erneuter Einstieg erfordern eine vollständige Prüfung. */
function pruefeGrenzen(array $spieler, array $zustand): void
{
    pruefeSpielanfrage('GET /api/game', 'anderes-token');
    pruefeSpielanfrage('POST /api/setup', 'gastgeber');
    pruefeSpielanfrage('POST /api/requests', 'gastgeber');
    pruefeSpielanfrage('POST /api/requests/angebot/join', 'gastgeber');
    pruefeSpielanfrage('GET /api/fortsetzen', 'gastgeber');
    erwarteAnzahl(8);
    $vorher = $_SERVER['HTTP_X_SPIELSEITE'];
    $_SERVER['HTTP_X_SPIELSEITE'] = oeffneSpielseite()['nachweis'];
    pruefeSpielanfrage('GET /api/game', 'gastgeber');
    erwarteAnzahl(10);
    $_SERVER['HTTP_X_SPIELSEITE'] = $vorher;
    pruefeSpielanfrage('GET /api/game', 'gastgeber');
    erwarteAnzahl(10);
    aktualisierePartiezugang($spieler, [200, ['finished' => true] + $zustand]);
    pruefeSpielanfrage('GET /api/game', 'gastgeber');
    erwarteAnzahl(11);
}

$_SESSION = ['csrf' => 'test'];
$pruefungen = 0;
pruefeGrenzen(...pruefeLaufendePartie());
echo "Partiezugang erfolgreich geprüft.\n";
