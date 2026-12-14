<?php

declare(strict_types=1);

/** Speichert Partien und Tokens und übernimmt fertige Ergebnisse innerhalb derselben Transaktion.
 * AI generated
 */
final readonly class SpielRepository
{
    public const AUFBEWAHRUNG = 7 * 86_400_000;

    public function __construct(private Datenbank $datenbank, private Random\Randomizer $zufall)
    {
    }

    /** Lädt eine Sitzung unter Schreibsperre. Beide Rollen teilen dieselbe gesperrte Partienzeile. */
    public function lade(string $token): ?array
    {
        $zeile = $this->datenbank->abfrage(
            'SELECT p.id, p.zustand, p.aktiv_am, s.seite FROM sitzungen s JOIN partien p ON s.partie = p.id'
                . ' WHERE s.token = ?' . $this->datenbank->sperre(),
            [$token]
        )->fetch();
        if (!$zeile)
        {
            return null;
        }
        $daten = json_decode($zeile['zustand'], true, flags: JSON_THROW_ON_ERROR);
        return [$zeile['id'], (int) $zeile['seite'], new Partie($daten, $this->zufall), (int) $zeile['aktiv_am']];
    }

    public function erstelle(Partie $partie, array $tokens, int $jetzt): void
    {
        $id = self::uuid();
        $this->datenbank->abfrage('INSERT INTO partien (id, zustand, aktiv_am) VALUES (?, ?, ?)',
            [$id, json_encode($partie->daten(), JSON_THROW_ON_ERROR), $jetzt]);
        foreach ($tokens as $seite => $token)
        {
            $this->datenbank->abfrage('INSERT INTO sitzungen (token, partie, seite) VALUES (?, ?, ?)',
                [$token, $id, $seite]);
        }
    }

    public function ersetzeToken(string $token): void
    {
        $this->datenbank->abfrage('DELETE FROM sitzungen WHERE token = ?', [$token]);
    }

    /** Speichert fachliche Änderungen sofort und erneuert die Lebensdauer aktiver Partien periodisch. */
    public function speichere(array $sitzung, array $vorher, int $jetzt): void
    {
        [$id, , $partie, $aktivAm] = $sitzung;
        $this->erfasseErgebnis($partie, $jetzt);
        if ($partie->daten() !== $vorher || (!$partie->daten()['fertig'] && $jetzt - $aktivAm >= 60_000))
        {
            $this->datenbank->abfrage('UPDATE partien SET zustand = ?, aktiv_am = ? WHERE id = ?',
                [json_encode($partie->daten(), JSON_THROW_ON_ERROR), $jetzt, $id]);
        }
    }

    /** Erfasst menschliche Spielseiten einmalig, solange die Partienzeile gesperrt ist. */
    private function erfasseErgebnis(Partie $partie, int $jetzt): void
    {
        $daten = $partie->daten();
        if (!$daten['fertig'] || $daten['erfasst'])
        {
            return;
        }
        $datum = date('Y-m-d', intdiv($jetzt, 1_000));
        foreach ($partie->mehrspieler() ? [0, 1] : [0] as $seite)
        {
            $name = $daten['seiten'][$seite]['name'];
            $this->speichereBestwert([$name, $daten['stufe'], $partie->punkte($seite), $datum]);
        }
        $partie->markiereErfasst();
    }

    private function speichereBestwert(array $werte): void
    {
        // Ein neuer Bestwert reiht sich wie in Java hinter bereits gleich hohe Ergebnisse ein.
        $this->datenbank->abfrage('DELETE FROM bestenliste WHERE name = ? AND punkte < ?', [$werte[0], $werte[2]]);
        $konflikt = $this->datenbank->sqlite
            ? 'ON CONFLICT(name) DO NOTHING'
            : 'ON DUPLICATE KEY UPDATE name = name';
        $this->datenbank->abfrage(
            'INSERT INTO bestenliste (name, stufe, punkte, datum) VALUES (?, ?, ?, ?) ' . $konflikt,
            $werte
        );
    }

    public function bestenliste(): array
    {
        $zeilen = $this->datenbank->abfrage(
            'SELECT name, stufe, punkte, datum FROM bestenliste ORDER BY punkte DESC, reihenfolge ASC'
        )->fetchAll();
        return array_map(static fn(array $zeile): array => [
            'name' => $zeile['name'], 'difficulty' => Spielregeln::STUFEN[$zeile['stufe']][0],
            'points' => (int) $zeile['punkte'], 'date' => $zeile['datum'],
        ], $zeilen);
    }

    /** Erzeugt ein kryptografisch zufälliges Token im UUID-v4-Format. */
    public static function uuid(): string
    {
        $bytes = random_bytes(16);
        $bytes[6] = chr((ord($bytes[6]) & 15) | 64);
        $bytes[8] = chr((ord($bytes[8]) & 63) | 128);
        return vsprintf('%s%s-%s-%s-%s-%s%s%s', str_split(bin2hex($bytes), 4));
    }
}
