<?php

declare(strict_types=1);

/** Verwaltet Aufstellung, Zugfolge und Beschuss einer persistenten Partie.
 * AI generated
 */
final class Partie
{
    public const AUFSTELLUNGSZEIT = 60_000;
    public const ZUGZEIT = 12_000;
    private const VERPASST_BIS_NIEDERLAGE = 5;
    private const VERPASST_BIS_ABBRUCH = 2;
    private const PUNKTE_PRO_VERSENKUNG = 60;
    private const ABZUG_PRO_VERPASSTEM_SCHUSS = 10;
    public const COMPUTERPAUSE = 1_100;

    public function __construct(private array $daten, private readonly Random\Randomizer $zufall)
    {
        // Ältere Spielstände enthalten nur die aktuelle Serie.
        $this->daten['verpasstGesamt'] ??= $daten['verpasst'] ?? [0, 0];
    }

    /** Initialisiert eine Partie mit absoluten Zeitwerten in Unix-Millisekunden. */
    public static function neu(array $auswahl, int $jetzt, Random\Randomizer $zufall): self
    {
        [$stufe, $gastgeber, $gast] = $auswahl;
        $nation = $gast !== null ? 'DEUTSCHLAND' : $zufall->pickArrayKeys(Spielregeln::nationen(), 1)[0];
        return new self([
            'stufe' => $stufe, 'mehrspieler' => $gast !== null,
            'seiten' => [self::neueSeite($gastgeber, 'DEUTSCHLAND'), self::neueSeite($gast, $nation)],
            'frist' => $jetzt + self::AUFSTELLUNGSZEIT, 'beginn' => null,
            'aktiv' => 0, 'zug' => 0, 'fertig' => false, 'sieger' => null,
            'letzter' => null, 'wiedergabe' => [], 'erfasst' => false,
        ], $zufall);
    }

    private static function neueSeite(?string $name, string $nation): array
    {
        return [
            'name' => $name, 'nation' => $nation, 'bereit' => false,
            'feld' => (new Spielfeld(Spielregeln::flotte($nation)))->zustand(),
            'wasser' => [], 'schuesse' => 0, 'treffer' => 0,
        ];
    }

    public function daten(): array
    {
        return $this->daten;
    }

    public function mehrspieler(): bool
    {
        return $this->daten['mehrspieler'];
    }

    public function spielfeld(int $seite): Spielfeld
    {
        $daten = $this->daten['seiten'][$seite];
        return new Spielfeld(Spielregeln::flotte($daten['nation']), $daten['feld']);
    }

    private function aenderbar(int $seite): bool
    {
        return $this->daten['beginn'] === null && !$this->daten['seiten'][$seite]['bereit'];
    }

    public function nation(int $seite, string $nation): bool
    {
        if (!$this->aenderbar($seite))
        {
            return false;
        }
        $spieler = &$this->daten['seiten'][$seite];
        if ($spieler['nation'] !== $nation)
        {
            $spieler = self::neueSeite($spieler['name'], $nation);
        }
        return true;
    }

    public function platziere(int $seite, int $index, array $wunsch): bool
    {
        $laenge = Spielregeln::flotte($this->daten['seiten'][$seite]['nation'])[$index]['length'];
        $position = new Schiffsplatzierung($wunsch[0], $wunsch[1], $laenge);
        return $this->aendereAufstellung($seite, fn(Spielfeld $feld): bool => $feld->platziere($index, $position));
    }

    public function entferne(int $seite, int $index): bool
    {
        return $this->aendereAufstellung($seite, fn(Spielfeld $feld): bool => $feld->entferne($index));
    }

    public function lose(int $seite, bool $alle): bool
    {
        $ersatz = $alle ? new Spielfeld(Spielregeln::flotte($this->daten['seiten'][$seite]['nation'])) : null;
        return $this->aendereAufstellung($seite, fn(Spielfeld $feld): bool => $feld->vervollstaendige($this->zufall),
            $ersatz);
    }

    private function aendereAufstellung(int $seite, callable $aktion, ?Spielfeld $ersatz = null): bool
    {
        $feld = $ersatz ?? $this->spielfeld($seite);
        if (!$this->aenderbar($seite) || !$aktion($feld))
        {
            return false;
        }
        $this->daten['seiten'][$seite]['feld'] = $feld->zustand();
        return true;
    }

    /** Startet nach vollständiger Aufstellung beziehungsweise der Bereitschaft beider Spieler. */
    public function starte(int $seite, int $jetzt): bool
    {
        if ($this->daten['beginn'] !== null)
        {
            return true;
        }
        if ($this->spielfeld($seite)->anzahlSchiffe() !== 5)
        {
            return false;
        }
        $this->daten['seiten'][$seite]['bereit'] = true;
        if (!$this->mehrspieler() && !$this->lose(1, true))
        {
            throw new LogicException('Computerflotte kann nicht platziert werden.');
        }
        if (!$this->mehrspieler() || $this->daten['seiten'][1 - $seite]['bereit'])
        {
            $this->beginneGefecht($jetzt);
        }
        return true;
    }

    private function beginneGefecht(int $zeitpunkt): void
    {
        $this->daten['beginn'] = $zeitpunkt;
        $this->daten['zug'] = 1;
        $this->daten['frist'] = $zeitpunkt + self::ZUGZEIT;
        $gastgeber = $this->spielfeld(0)->anzahlSchiffe() > 0;
        $gast = $this->spielfeld(1)->anzahlSchiffe() > 0;
        if (!$gastgeber || !$gast)
        {
            $this->daten['fertig'] = true;
            $this->daten['sieger'] = $gastgeber === $gast ? null : ($gastgeber ? 0 : 1);
        }
    }

    /** Holt Aufstellungsende und abgelaufene Züge anhand ihrer ursprünglichen Fristen nach. */
    public function fristen(int $jetzt): void
    {
        if (!$this->mehrspieler() || $this->daten['fertig'] || $jetzt < $this->daten['frist'])
        {
            return;
        }
        if ($this->daten['beginn'] === null)
        {
            $this->beginneGefecht($this->daten['frist']);
        }
        // Auch bei längerer Pause zählt die erste entscheidende Frist, spätestens die neunte.
        while (!$this->daten['fertig'] && $jetzt >= $this->daten['frist'])
        {
            $this->zugVerpasst();
        }
    }

    /** Nach fünf verpassten eigenen Zügen entscheiden die letzten beiden Züge der Gegenseite. */
    private function zugVerpasst(): void
    {
        $seite = $this->daten['aktiv'];
        $gegner = 1 - $seite;
        $this->daten['verpasst'] ??= [0, 0];
        $this->daten['verpasst'][$seite]++;
        $this->daten['verpasstGesamt'][$seite]++;
        $this->daten['zug']++;
        if ($this->daten['verpasst'][$seite] >= self::VERPASST_BIS_NIEDERLAGE)
        {
            $this->daten['fertig'] = true;
            $this->daten['inaktivitaet'] = true;
            $abbruch = $this->daten['verpasst'][$gegner] >= self::VERPASST_BIS_ABBRUCH;
            $this->daten['sieger'] = $abbruch ? null : $gegner;
            return;
        }
        $this->daten['aktiv'] = $gegner;
        $this->daten['frist'] += self::ZUGZEIT;
    }

    public function abgebrochen(): bool
    {
        return ($this->daten['inaktivitaet'] ?? false) && $this->daten['sieger'] === null;
    }

    public function restzeit(int $jetzt): int
    {
        return max(0, $this->daten['frist'] - $jetzt);
    }

    public function computerWartezeit(int $jetzt): int
    {
        return !$this->mehrspieler() && $this->amZug(1) ? $this->restzeit($jetzt) : 0;
    }

    private function amZug(int $seite): bool
    {
        return $this->daten['beginn'] !== null && !$this->daten['fertig'] && $this->daten['aktiv'] === $seite;
    }

    /** Prüft die Spielseite und im Mehrspielermodus die Zugnummer, bevor der Schuss ausgeführt wird. */
    public function spielerschuss(int $seite, array $schuss, int $jetzt): bool
    {
        [$feld, $zug] = $schuss;
        if (!$this->amZug($seite) || $feld < 0 || $feld >= 100
            || ($this->mehrspieler() && $zug !== $this->daten['zug']))
        {
            return false;
        }
        if (isset($this->daten['verpasst']))
        {
            $this->daten['verpasst'][$seite] = 0;
        }
        $this->schiessen($seite, $feld, $jetzt);
        return true;
    }

    public function computerschuss(int $jetzt): bool
    {
        if ($this->mehrspieler() || !$this->amZug(1) || $this->computerWartezeit($jetzt) > 0)
        {
            return false;
        }
        $suche = new ComputerZielsuche($this->spielfeld(0), $this->daten['seiten'][1]['wasser']);
        $this->schiessen(1, $suche->waehle($this->daten['stufe'], $this->zufall), $jetzt);
        return true;
    }

    /** Speichert die Schusswirkung, aktualisiert den Zug und prüft auf Spielende. */
    private function schiessen(int $seite, int $feld, int $jetzt): void
    {
        $ziel = $this->spielfeld(1 - $seite);
        [$ergebnis, $versenkt] = $ziel->beschiesse($feld);
        $this->daten['seiten'][1 - $seite]['feld'] = $ziel->zustand();
        $statistik = &$this->daten['seiten'][$seite];
        $nummer = ++$statistik['schuesse'] + $this->daten['seiten'][1 - $seite]['schuesse'];
        if ($ergebnis === 'WATER')
        {
            $this->merkeWasser($seite, $feld);
            $this->daten['aktiv'] = 1 - $seite;
        }
        elseif ($ergebnis !== 'REPEAT')
        {
            $statistik['treffer']++;
            $this->daten['wiedergabe'][] = [$seite, $feld, $jetzt - $this->daten['beginn'], $ergebnis === 'SUNK'];
        }
        if ($versenkt !== null && !$ziel->verbleibendeIndizes())
        {
            $this->daten['sieger'] = $seite;
            $this->daten['fertig'] = true;
        }
        $typ = $versenkt === null ? null : $ziel->flotte([$versenkt])[0]['type'];
        $this->daten['letzter'] = [$nummer, $seite, $feld, $ergebnis, $typ];
        $this->daten['zug']++;
        $this->daten['frist'] = $jetzt + ($this->mehrspieler() ? self::ZUGZEIT : self::COMPUTERPAUSE);
    }

    private function merkeWasser(int $seite, int $feld): void
    {
        $wasser = &$this->daten['seiten'][$seite]['wasser'];
        $computer = !$this->mehrspieler() && $seite === 1;
        $historie = new WasserschussHistorie($wasser, Spielregeln::STUFEN[$this->daten['stufe']][$computer ? 2 : 1]);
        $wasser = $historie->merke($feld, $this->zufall);
    }

    /** Zieht die Zeitüberschreitungen nach der Rundung ab. Ein Abbruch bleibt ohne Wertung. */
    public function punkte(int $seite): int
    {
        if ($this->abgebrochen())
        {
            return 0;
        }
        $basis = ($this->daten['inaktivitaet'] ?? false)
            ? self::PUNKTE_PRO_VERSENKUNG * count($this->spielfeld(1 - $seite)->versenkteIndizes())
            : $this->regulaerePunkte($seite);
        return $basis - self::ABZUG_PRO_VERPASSTEM_SCHUSS * $this->daten['verpasstGesamt'][$seite];
    }

    private function regulaerePunkte(int $seite): int
    {
        $spieler = $this->daten['seiten'][$seite];
        return Punktewertung::berechne(
            [$spieler['schuesse'], $spieler['treffer'], $this->daten['sieger'] === $seite, $this->daten['stufe']],
            $this->spielfeld($seite)->schiffszustaende(),
            $this->spielfeld(1 - $seite)->schiffszustaende()
        );
    }

    public function markiereErfasst(): void
    {
        $this->daten['erfasst'] = true;
    }
}
