<?php

declare(strict_types=1);

/** Verwaltet öffentliche Einladungen und separat gespeicherte Gastgeber-Tokens.
 * AI generated
 */
final readonly class Einladungen
{
    public const LEBENSDAUER = 180_000;

    public function __construct(private Datenbank $datenbank, private string $kennung)
    {
    }

    public function erstelle(string $name, string $stufe, int $jetzt): array
    {
        $id = SpielRepository::uuid();
        $token = SpielRepository::uuid();
        $this->datenbank->abfrage(
            'INSERT INTO einladungen (id, token, name, stufe, erstellt_am, kennung) VALUES (?, ?, ?, ?, ?, ?)',
            [$id, $token, $name, $stufe, $jetzt, $this->kennung]
        );
        return ['id' => $id, 'token' => $token, 'lifetimeMillis' => self::LEBENSDAUER];
    }

    public function liste(int $jetzt): array
    {
        $grenze = $jetzt - self::LEBENSDAUER;
        $zeilen = $this->datenbank->abfrage(
            'SELECT id, name, stufe, erstellt_am FROM einladungen WHERE erstellt_am > ?'
                . ($this->kennung === '' ? " AND kennung = ''" : " AND kennung <> '' AND kennung <> ?")
                . ' ORDER BY erstellt_am, id',
            $this->kennung === '' ? [$grenze] : [$grenze, $this->kennung]
        )->fetchAll();
        return ['lifetimeMillis' => self::LEBENSDAUER, 'requests' => array_map(static fn(array $zeile): array => [
            'id' => $zeile['id'], 'name' => $zeile['name'], 'difficulty' => Spielregeln::STUFEN[$zeile['stufe']][0],
            'ageMillis' => max(0, $jetzt - (int) $zeile['erstellt_am']),
        ], $zeilen)];
    }

    public function wartet(string $token, int $jetzt): bool
    {
        return (bool) $this->datenbank->abfrage(
            'SELECT 1 FROM einladungen WHERE token = ? AND kennung = ? AND erstellt_am > ?',
            [$token, $this->kennung, $jetzt - self::LEBENSDAUER])->fetchColumn();
    }

    /** Reserviert und entfernt eine Einladung unter Sperre innerhalb der Beitrittstransaktion. */
    public function beanspruche(string $id, string $anfrageToken, Closure $uhr): ?array
    {
        $zeile = $this->datenbank->abfrage(
            'SELECT token, name, stufe, erstellt_am, kennung FROM einladungen WHERE id = ?'
            . $this->datenbank->sperre(), [$id])->fetch();
        if (!$zeile || $zeile['token'] === $anfrageToken || $uhr() - (int) $zeile['erstellt_am'] >= self::LEBENSDAUER)
        {
            return null;
        }
        $eigeneAnfrage = $this->kennung !== '' && $zeile['kennung'] === $this->kennung;
        if ($eigeneAnfrage || ($this->kennung === '') !== ($zeile['kennung'] === ''))
        {
            return null;
        }
        $this->datenbank->abfrage('DELETE FROM einladungen WHERE id = ?', [$id]);
        return $zeile;
    }
}
