<?php
declare(strict_types=1);

/** Die Spielseite benötigt immer eine neue vollständige Freigabe. */
function portalSpieler(): ?array
{
    return portalZugang('', '');
}

/** Nur der lokale Entwicklungsrouter ermöglicht den bisherigen Betrieb ohne App-Portal. */
function portalZugang(string $aktion, string $token): ?array
{
    if (PHP_SAPI === 'cli-server' && defined('LOKALES_SPIEL') && LOKALES_SPIEL === true)
    {
        return null;
    }
    header('Cache-Control: no-store');
    try
    {
        require_once dirname(__DIR__, 2) . '/zugang/src/apps.php';
        auth_session();
        if (session_status() !== PHP_SESSION_ACTIVE)
        {
            throw new RuntimeException('App-Sitzung nicht verfügbar.');
        }
        return $aktion === '' ? oeffneSpielseite() : pruefeSpielanfrage($aktion, $token);
    }
    catch (Throwable)
    {
        http_response_code(503);
        exit('Der Zugang ist derzeit nicht verfügbar.');
    }
}

/** Jeder Seitenaufruf erhält einen eigenen Nachweis. Parallele Tabs teilen keine Partiefreigabe. */
function oeffneSpielseite(): array
{
    $spieler = app_zugriff_erfordern('schiffeversenken');
    $nachweis = bin2hex(random_bytes(32));
    $schluessel = schluesselDerSpielseite($nachweis);
    $_SESSION['schiffe_seiten'][$schluessel] = ['kennung' => $spieler['kennung']];
    // Verwaiste Tabs dürfen die PHP-Sitzung nicht unbegrenzt vergrößern.
    $_SESSION['schiffe_seiten'] = array_slice($_SESSION['schiffe_seiten'], -16, null, true);
    session_write_close();
    return $spieler + ['nachweis' => $nachweis];
}

/** Eine erneuerte App-Sitzung oder ein Wechsel des CSRF-Geheimnisses entwertet frühere Seiten. */
function schluesselDerSpielseite(string $nachweis): string
{
    return hash_hmac('sha256', $nachweis, csrf_token());
}

/** Ohne explizit bestätigte Teilnahme bleibt die vollständige Portalprüfung vorgeschaltet. */
function pruefeSpielanfrage(string $aktion, string $token): array
{
    $schluessel = schluesselDerSpielseite($_SERVER['HTTP_X_SPIELSEITE'] ?? '');
    $seite = $_SESSION['schiffe_seiten'][$schluessel] ?? null;
    if ($seite !== null && laufendePartie($seite, $aktion, $token))
    {
        return $seite['spieler'] + ['seite' => $schluessel];
    }
    $spieler = app_zugriff_erfordern('schiffeversenken');
    if ($seite === null || $seite['kennung'] !== $spieler['kennung'])
    {
        unset($_SESSION['schiffe_seiten'][$schluessel]);
        http_response_code(403);
        exit('Bitte öffne das Spiel erneut über Meine Apps.');
    }
    return $spieler + ['seite' => $schluessel];
}

/** Nur Aktionen in genau dieser Partie dürfen die bereits bestätigte Spieleridentität verwenden. */
function laufendePartie(array $seite, string $aktion, string $token): bool
{
    return $token !== '' && isset($seite['spieler'], $seite['token'])
        && hash_equals($seite['token'], $token)
        && in_array($aktion, [
            'GET /api/game', 'POST /api/game', 'POST /api/nation',
            'POST /api/placement', 'DELETE /api/placement', 'POST /api/placement/random',
            'POST /api/shot', 'POST /api/computer',
        ], true);
}

/** Nur die bestätigte Spielansicht liefert die Teilnahme-ID. Einladungen allein reichen nicht. */
function aktualisierePartiezugang(?array $spieler, array $antwort): void
{
    if ($spieler === null)
    {
        return;
    }
    $daten = $antwort[1];
    if (in_array($antwort[0], [200, 201], true) && isset($daten['id'], $daten['mode'], $daten['phase']))
    {
        $seite = &$_SESSION['schiffe_seiten'][$spieler['seite']];
        if ($daten['finished'] ?? false)
        {
            unset($seite['token'], $seite['spieler']);
        }
        else
        {
            $seite['token'] = $daten['id'];
            $seite['spieler'] = ['kennung' => $spieler['kennung'], 'anzeigename' => $spieler['anzeigename']];
        }
    }
    session_write_close();
}
