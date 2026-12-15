<?php

declare(strict_types=1);

require __DIR__ . '/app/start.php';

/** Kopiert eine notwendige Datei in das Veröffentlichungsverzeichnis. */
function kopiereDatei(string $quelle, string $ziel): void
{
    $verzeichnis = dirname($ziel);
    if (!is_dir($verzeichnis) && !mkdir($verzeichnis, 0777, true))
    {
        throw new RuntimeException('Paketordner konnte nicht angelegt werden.');
    }
    if (!copy($quelle, $ziel))
    {
        throw new RuntimeException('Paketdatei konnte nicht kopiert werden.');
    }
}

$wurzel = dirname(__DIR__);
$ziel = $wurzel . '/target/php-site';
$sounds = __DIR__ . '/sounds';
kopiereDatei(__DIR__ . '/public/index.html', $ziel . '/server/spiel.html');
if (is_file($ziel . '/index.html') && !unlink($ziel . '/index.html'))
{
    throw new RuntimeException('Alte öffentliche Startseite konnte nicht entfernt werden.');
}
foreach (['spiel.php', 'style.css', 'game.js', 'abspann.js', '.htaccess', 'index.php'] as $datei)
{
    kopiereDatei(__DIR__ . '/public/' . $datei, $ziel . '/' . $datei);
}
foreach (glob(__DIR__ . '/app/*.php') as $datei)
{
    kopiereDatei($datei, $ziel . '/server/' . basename($datei));
}
kopiereDatei(__DIR__ . '/app/.htaccess', $ziel . '/server/.htaccess');
foreach (Spielregeln::nationen() as $id => $nation)
{
    foreach (Spielregeln::flotte($id) as $schiff)
    {
        $bild = $schiff['image'];
        kopiereDatei(__DIR__ . '/schiffsbilder/' . basename($bild), $ziel . '/' . $bild);
    }
}
foreach (glob($sounds . '/*.wav') as $datei)
{
    kopiereDatei($datei, $ziel . '/sounds/' . basename($datei));
}
foreach (glob($sounds . '/sos/SOS-*.wav') as $datei)
{
    kopiereDatei($datei, $ziel . '/sounds/sos/' . basename($datei));
}

foreach (['result-win.wav', 'hit.wav'] as $dateiname)
{
    $alteDatei = $ziel . '/sounds/' . $dateiname;
    if (is_file($alteDatei) && !unlink($alteDatei))
    {
        throw new RuntimeException('Veraltete Audiodatei konnte nicht aus dem Paket entfernt werden: ' . $dateiname);
    }
}
$siegermusik = $sounds . '/abspann/win-music.mp3';
$siegermusikImPaket = $ziel . '/sounds/result-win.mp3';
if (is_file($siegermusik))
{
    kopiereDatei($siegermusik, $siegermusikImPaket);
}
elseif (is_file($siegermusikImPaket) && !unlink($siegermusikImPaket))
{
    throw new RuntimeException('Die Siegermusik konnte nicht aus dem Paket entfernt werden.');
}
echo "Paket erstellt: target/php-site\n";
