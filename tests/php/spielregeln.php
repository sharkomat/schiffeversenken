<?php

declare(strict_types=1);

require dirname(__DIR__, 2) . '/php/app/start.php';

function gleich(mixed $erwartet, mixed $wert, string $szenario): void
{
    if ($erwartet !== $wert)
    {
        throw new RuntimeException($szenario . ': erwartet ' . var_export($erwartet, true)
            . ', erhalten ' . var_export($wert, true));
    }
}

$zufall = new Random\Randomizer(new Random\Engine\Mt19937(42));
$horizontal = new Schiffsplatzierung(5, 'HORIZONTAL', 5);
gleich(true, $horizontal->passt(), 'Schiff endet am rechten Rand');
gleich(false, (new Schiffsplatzierung(6, 'HORIZONTAL', 5))->passt(), 'Schiff passt nicht über den rechten Rand');
gleich(false, (new Schiffsplatzierung(96, 'VERTICAL', 2))->passt(), 'Schiff passt nicht über den unteren Rand');
gleich(true, $horizontal->vertraeglich(new Schiffsplatzierung(15, 'HORIZONTAL', 4)), 'Parallele Nachbarreihe');
gleich(false, $horizontal->vertraeglich(new Schiffsplatzierung(15, 'VERTICAL', 4)), 'Senkrechte Berührung');
gleich(false, $horizontal->vertraeglich(new Schiffsplatzierung(7, 'HORIZONTAL', 3)), 'Überlappung');

$flotte = Spielregeln::flotte('DEUTSCHLAND');
$feld = new Spielfeld($flotte);
gleich(true, $feld->platziere(0, $horizontal), 'Manuelle Platzierung');
gleich(true, $feld->vervollstaendige($zufall), 'Restliche Schiffe ergänzen');
gleich(5, $feld->anzahlSchiffe(), 'Vollständige Flotte');
gleich(5, $feld->flotte()[0]['start'], 'Zufällige Ergänzung erhält vorhandene Schiffe');

$feld = new Spielfeld([['length' => 3], ['length' => 2]]);
$feld->platziere(0, new Schiffsplatzierung(53, 'HORIZONTAL', 3));
$feld->platziere(1, new Schiffsplatzierung(44, 'HORIZONTAL', 2));
gleich(['WATER', null], $feld->beschiesse(0), 'Wasserschuss');
gleich(['WATER', null], $feld->beschiesse(0), 'Wasserschuss wiederholt');
gleich(['HIT', null], $feld->beschiesse(54), 'Treffer');
gleich(['REPEAT', null], $feld->beschiesse(54), 'Wiederholung eines Treffers');
$feld->beschiesse(55);
$feld->beschiesse(44);
gleich(['SUNK', 1], $feld->beschiesse(45), 'Versenkung');
gleich('.', $feld->sichtbareFelder(false, static fn(): bool => false)[53], 'Ungetroffenes Gegnerschiff verborgen');
gleich('.', $feld->sichtbareFelder(true, static fn(): bool => false)[0], 'Wasser außerhalb der Sicht');
foreach (array_keys(Spielregeln::STUFEN) as $stufe)
{
    $ziel = (new ComputerZielsuche($feld, []))->waehle($stufe, $zufall);
    gleich(true, in_array($ziel, [53, 56], true), 'Computer verfolgt offene Treffer in ' . $stufe);
}

$historie = new WasserschussHistorie([0, 1], [1, 2, 113]);
gleich([0, 1], $historie->merke(1, $zufall), 'Bekanntes Wasser löst kein Vergessen aus');
$historie = new WasserschussHistorie(range(0, 10), [1, 2, 113]);
$gemerkt = $historie->merke(99, new Random\Randomizer(new Random\Engine\Mt19937(42)));
gleich(true, count($gemerkt) < 11 && in_array(99, $gemerkt, true), 'Unabhängige Vergessensprüfungen');
gleich([0, 1, 2], (new WasserschussHistorie([0, 1], [2, 3, 60]))->merke(2, $zufall),
    'Wasser bis zum garantierten Schwellenwert bleibt sichtbar');

gleich(1000, Punktewertung::berechne([2, 2, true, 'SCHWER'], [[2, 0]], [[2, 2]]), 'Perfekter Sieg');
gleich(800, Punktewertung::berechne([2, 2, true, 'LEICHT'], [[2, 0]], [[2, 2]]), 'Schwierigkeitsfaktor');
gleich(0, Punktewertung::berechne([0, 0, true, 'SCHWER'], [[2, 0]], []), 'Keine Schüsse');
gleich(523, Punktewertung::berechne([4, 2, false, 'SCHWER'], [[4, 0]], [[4, 2]]), 'Teiltreffer und Wiederholungen');

$partie = Partie::neu(['MITTEL', 'Kai', 'Gast'], 1_000_000, $zufall);
$partie->platziere(0, 0, [0, 'HORIZONTAL']);
$partie->platziere(1, 0, [0, 'HORIZONTAL']);
$partie->fristen(1_060_000);
gleich(1, $partie->daten()['zug'], 'Aufstellungsfrist startet das Gefecht');
$partie->fristen(1_084_000);
gleich(3, $partie->daten()['zug'], 'Zwei Fristen überspringen');
gleich(false, $partie->spielerschuss(0, [0, 1], 1_084_000), 'Veraltete Zugnummer');
gleich(true, $partie->spielerschuss(0, [0, 3], 1_084_001), 'Gültige Zugnummer');
gleich('HIT', $partie->daten()['letzter'][3], 'Neuer Treffer');
gleich(true, $partie->spielerschuss(0, [0, 4], 1_084_002), 'Wiederholung im Folgezug');
gleich('REPEAT', $partie->daten()['letzter'][3], 'Wiederholung hält den Zug');
gleich(0, $partie->daten()['aktiv'], 'Treffer und Wiederholungen wechseln die Seite nicht');
echo "PHP-Spielregeln erfolgreich geprüft.\n";
