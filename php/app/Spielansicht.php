<?php

declare(strict_types=1);

/** Bildet eine Partie entsprechend den Sichtbarkeitsregeln auf die öffentliche API ab.
 * AI generated
 */
final class Spielansicht
{
    private readonly array $daten;
    private readonly array $spieler;
    private readonly array $gegner;
    private readonly Spielfeld $eigenesFeld;
    private readonly Spielfeld $gegnerFeld;

    public function __construct(private readonly Partie $partie, private readonly int $seite)
    {
        $this->daten = $partie->daten();
        $this->spieler = $this->daten['seiten'][$seite];
        $this->gegner = $this->daten['seiten'][1 - $seite];
        $this->eigenesFeld = $partie->spielfeld($seite);
        $this->gegnerFeld = $partie->spielfeld(1 - $seite);
    }

    /** Erzeugt die öffentlichen Stammdaten und die zur Spielphase passende Ansicht. */
    public function zustand(string $token, int $jetzt): array
    {
        $mehrspieler = $this->partie->mehrspieler();
        $stamm = [
            'id' => $token, 'difficulty' => Spielregeln::STUFEN[$this->daten['stufe']][0],
            'mode' => $mehrspieler ? 'HUMAN' : 'COMPUTER', 'playerName' => $this->spieler['name'],
            'opponentName' => $mehrspieler ? $this->gegner['name'] : 'Computer',
            'remainingMillis' => $mehrspieler && !$this->daten['fertig'] ? $this->partie->restzeit($jetzt) : null,
            'ownFleet' => $this->eigenesFeld->flotte(),
        ];
        return $stamm + ($this->daten['beginn'] === null ? $this->aufstellung() : $this->gefecht($jetzt));
    }

    private function aufstellung(): array
    {
        $nationen = Spielregeln::nationen();
        return [
            'phase' => 'SETUP', 'nation' => $this->spieler['nation'],
            'own' => $this->eigenesFeld->sichtbareFelder(true, static fn(): bool => true),
            'placed' => $this->eigenesFeld->anzahlSchiffe(), 'ready' => $this->spieler['bereit'],
            'ships' => $this->eigenesFeld->optionen(),
            'nations' => array_map(
                static fn(string $id): array => ['id' => $id, 'label' => $nationen[$id]['label']],
                array_keys($nationen)
            ),
        ];
    }

    /** Filtert Zielfelder und Flotten aus Sicht des anfragenden Spielers. */
    private function gefecht(int $jetzt): array
    {
        $aufdecken = $this->daten['fertig'] && $this->daten['sieger'] === 1 - $this->seite;
        $verbleibend = $this->gegnerFeld->verbleibendeIndizes();
        return [
            'phase' => 'PLAY', 'nation' => Spielregeln::nationen()[$this->spieler['nation']]['label'],
            'own' => $this->eigenesFeld->sichtbareFelder(true, $this->eigenesFeld->schiffInDerNaehe(...)),
            'target' => $this->gegnerFeld->sichtbareFelder(
                $aufdecken,
                fn(int $feld): bool => in_array($feld, $this->spieler['wasser'], true)
            ),
            'turn' => $this->relativeSeite($this->daten['aktiv']), 'turnNumber' => $this->daten['zug'],
            'shots' => $this->spieler['schuesse'], 'hits' => $this->spieler['treffer'],
            'missedShots' => $this->daten['verpasstGesamt'][$this->seite],
            'opponentMissedShots' => $this->daten['verpasstGesamt'][1 - $this->seite],
            'opponentMissedTurns' => $this->daten['verpasst'][1 - $this->seite] ?? 0,
            'opponentShots' => $this->gegner['schuesse'], 'opponentHits' => $this->gegner['treffer'],
            'sunk' => $this->gegnerFeld->flotte($this->gegnerFeld->versenkteIndizes()),
            'revealed' => $aufdecken ? $this->gegnerFeld->flotte($verbleibend) : [],
            'unknown' => $aufdecken ? 0 : count($verbleibend),
            'computerWaitMillis' => $this->partie->computerWartezeit($jetzt),
            'lastShot' => $this->letzterSchuss(),
        ] + $this->ergebnis();
    }

    private function ergebnis(): array
    {
        $sieger = $this->daten['sieger'];
        $fertig = $this->daten['fertig'];
        $nation = $sieger === null ? null : $this->daten['seiten'][$sieger]['nation'];
        return [
            'winner' => $sieger === null ? null : $this->relativeSeite($sieger), 'finished' => $fertig,
            'inactivity' => $this->daten['inaktivitaet'] ?? false,
            'winnerCountryCode' => $nation === null ? null : Spielregeln::nationen()[$nation]['code'],
            'replayHits' => $fertig ? array_map($this->wiedergabetreffer(...), $this->daten['wiedergabe']) : [],
            'points' => $fertig ? $this->partie->punkte($this->seite) : null,
            'opponentPoints' => $fertig ? $this->partie->punkte(1 - $this->seite) : null,
        ];
    }

    private function wiedergabetreffer(array $treffer): array
    {
        [$schuetze, $feld, $zeit, $versenkt] = $treffer;
        return ['own' => $schuetze !== $this->seite, 'cell' => $feld, 'timeMillis' => $zeit, 'sunk' => $versenkt];
    }

    private function letzterSchuss(): ?array
    {
        if ($this->daten['letzter'] === null)
        {
            return null;
        }
        [$nummer, $schuetze, $feld, $ergebnis, $typ] = $this->daten['letzter'];
        $sichtbar = $schuetze === $this->seite || $ergebnis !== 'WATER' || $this->eigenesFeld->schiffInDerNaehe($feld);
        return [
            'number' => $nummer, 'shooter' => $this->relativeSeite($schuetze),
            'cell' => $sichtbar ? $feld : null, 'result' => $ergebnis, 'ship' => $typ,
        ];
    }

    private function relativeSeite(int $seite): string
    {
        return $seite === $this->seite ? 'PLAYER' : ($this->partie->mehrspieler() ? 'OPPONENT' : 'COMPUTER');
    }
}
