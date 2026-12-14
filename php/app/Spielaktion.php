<?php

declare(strict_types=1);

/** Übersetzt validierte HTTP-Aktionen in Aufrufe der Spielregeln.
 * AI generated
 */
final readonly class Spielaktion
{
    public function __construct(private Partie $partie, private int $seite, private int $jetzt)
    {
    }

    /** Liefert im Fehlerfall die HTTP-Antwort, sonst die Freigabe zur Spielansicht. */
    public function ausfuehren(string $aktion, string $inhalt): ?array
    {
        return match ($aktion)
        {
            'GET /api/game', 'GET /api/requests/status' => null,
            'POST /api/nation' => $this->nation(substr($inhalt, 0, 32)),
            'POST /api/placement/random' => $this->lose(substr($inhalt, 0, 16)),
            'POST /api/placement' => $this->platziere(substr($inhalt, 0, 32)),
            'DELETE /api/placement' => $this->entferne(substr($inhalt, 0, 2)),
            'POST /api/game' => $this->konflikt($this->partie->starte($this->seite, $this->jetzt),
                'Platzieren Sie zuerst alle fünf Schiffe.'),
            'POST /api/shot' => $this->schuss(substr($inhalt, 0, 24)),
            'POST /api/computer' => $this->computer(),
            default => SpielApi::fehler(404, 'Unbekannte Anfrage.'),
        };
    }

    private function nation(string $nation): ?array
    {
        if (!isset(Spielregeln::nationen()[$nation]))
        {
            return SpielApi::fehler(400, 'Unbekannte Nation.');
        }
        return $this->konflikt($this->partie->nation($this->seite, $nation), 'Die Platzierung ist abgeschlossen.');
    }

    private function lose(string $modus): ?array
    {
        if (!in_array($modus, ['ALL', 'REMAINING'], true))
        {
            return SpielApi::fehler(400, 'Unbekannte Option für die Zufallsplatzierung.');
        }
        return $this->konflikt($this->partie->lose($this->seite, $modus === 'ALL'),
            'Zufallsplatzierung nicht möglich. Entfernen Sie ein Schiff oder losen Sie die ganze Flotte neu aus.');
    }

    /** Liest genau einen Schiffsindex, ein Feld mit bis zu zwei Ziffern und eine gültige Ausrichtung. */
    private function platziere(string $inhalt): ?array
    {
        if (!preg_match('~\A([0-4]) ([0-9]{1,2}) (HORIZONTAL|VERTICAL)\z~', $inhalt, $teile))
        {
            return SpielApi::fehler(400, 'Ungültige Platzierungsdaten.');
        }
        return $this->konflikt($this->partie->platziere($this->seite, (int) $teile[1], [(int) $teile[2], $teile[3]]),
            'Dieses Schiff kann dort nicht platziert werden.');
    }

    /** Akzeptiert als Schiffsindex ausschließlich die Ziffern 0 bis 4. */
    private function entferne(string $inhalt): ?array
    {
        if (!preg_match('~\A[0-4]\z~', $inhalt))
        {
            return SpielApi::fehler(400, 'Unbekanntes Schiff.');
        }
        return $this->konflikt($this->partie->entferne($this->seite, (int) $inhalt),
            'Dieses Schiff kann nicht entfernt werden.');
    }

    /** Liest die Koordinate und verlangt im Mehrspielermodus zusätzlich eine Zugnummer. */
    private function schuss(string $inhalt): ?array
    {
        $format = $this->partie->mehrspieler() ? '~\A([0-9]{1,2}) ([0-9]{1,18})\z~' : '~\A([0-9]{1,2})\z~';
        if (!preg_match($format, $inhalt, $teile))
        {
            return SpielApi::fehler(400, 'Ungültige Koordinate.');
        }
        $schuss = [(int) $teile[1], (int) ($teile[2] ?? 0)];
        return $this->konflikt($this->partie->spielerschuss($this->seite, $schuss, $this->jetzt),
            'Sie sind gerade nicht am Zug oder die Schusszeit ist abgelaufen.');
    }

    private function computer(): ?array
    {
        if ($this->partie->computerschuss($this->jetzt))
        {
            return null;
        }
        return SpielApi::fehler(409, $this->partie->computerWartezeit($this->jetzt) > 0
            ? 'Der Computer wartet noch auf seinen nächsten Schuss.'
            : 'Der Computer ist gerade nicht am Zug.');
    }

    private function konflikt(bool $erfolg, string $meldung): ?array
    {
        return $erfolg ? null : SpielApi::fehler(409, $meldung);
    }
}
