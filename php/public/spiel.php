<?php
declare(strict_types=1);

ini_set('display_errors', '0');
require_once __DIR__ . '/server/portal.php';
$spieler = portalSpieler();
header('Content-Type: text/html; charset=utf-8');
header('Cache-Control: no-store');
header("Content-Security-Policy: frame-ancestors 'self'; base-uri 'none'");
header('X-Frame-Options: SAMEORIGIN');
$seite = file_get_contents(__DIR__ . '/server/spiel.html');
if ($spieler === null)
{
    $namensfeld = <<<'HTML'
        <label for="player-name">Spielername</label>
        <input id="player-name" name="player" type="text" maxlength="60" autocomplete="nickname" required>
        HTML;
    echo str_replace('<!-- lokaler-spielername -->', $namensfeld, $seite);
    return;
}

$nachweis = htmlspecialchars($spieler['nachweis'], ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
echo str_replace('data-nachweis=""', 'data-nachweis="' . $nachweis . '"', $seite);
