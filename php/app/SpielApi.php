<?php

declare(strict_types=1);

/** Ordnet HTTP-Anfragen Lobby, Bestenliste und transaktionalen Spielaktionen zu.
 * AI generated
 */
final readonly class SpielApi
{
    private SpielRepository $partien;
    private Einladungen $einladungen;

    private Closure $uhr;
    private Random\Randomizer $zufall;

    public function __construct(private Datenbank $datenbank, array $konfiguration, private ?array $spieler)
    {
        $this->uhr = spielUhr($konfiguration);
        $this->zufall = $konfiguration['zufall'] ?? new Random\Randomizer();
        $this->partien = new SpielRepository($datenbank, $this->zufall, $spieler);
        $this->einladungen = new Einladungen($datenbank, $spieler['kennung'] ?? '');
    }

    /** Liefert Statuscode, JSON-Nutzdaten und gegebenenfalls zusätzliche HTTP-Header. */
    public function antworte(string $aktion, string $token, string $inhalt): array
    {
        return match ($aktion)
        {
            'GET /api/fortsetzen' => [200, ['id' => $this->partien->letztePartie(($this->uhr)())]],
            'GET /api/leaderboard' => [200, ['entries' => $this->partien->bestenliste()]],
            'GET /api/requests' => [200, $this->einladungen->liste(($this->uhr)())],
            'POST /api/requests' => $this->erstelle($inhalt, $token, true),
            'POST /api/setup' => $this->erstelle($inhalt, $token, false),
            default => $this->weitereAnfrage($aktion, $token, $inhalt),
        };
    }

    /** Erkennt Beitrittspfade mit öffentlicher UUID und delegiert andere Anfragen an die Partie. */
    private function weitereAnfrage(string $aktion, string $token, string $inhalt): array
    {
        if (str_ends_with($aktion, ' /api/requests'))
        {
            return [405, ['error' => 'Unbekannte Anfrage.'], ['Allow' => 'GET, POST']];
        }
        if (preg_match('~\APOST /api/requests/([0-9a-f-]{36})/join\z~D', $aktion, $teile))
        {
            return $this->beitreten($teile[1], $token, $inhalt);
        }
        return $this->datenbank->transaktion(fn(): array => $this->mitPartie($aktion, $token, $inhalt));
    }

    /** Prüft Namen und Schwierigkeit vor Erstellen einer neuen Sitzung oder Einladung. */
    private function erstelle(string $inhalt, string $token, bool $einladung): array
    {
        [$stufe, $name] = array_pad(explode("\n", substr($inhalt, 0, 512), 2), 2, $einladung ? '' : 'Spieler');
        $name = $this->spieler['anzeigename'] ?? self::name($name);
        if ($name === null)
        {
            return self::fehler(400, 'Geben Sie einen gültigen Spielernamen mit höchstens 60 Zeichen ein.');
        }
        if (!$einladung && $stufe === '')
        {
            $stufe = 'LEICHT';
        }
        if (!isset(Spielregeln::STUFEN[$stufe]))
        {
            return self::fehler(400, 'Unbekannte Schwierigkeitsstufe.');
        }
        return $einladung
            ? [201, $this->einladungen->erstelle($name, $stufe, ($this->uhr)())]
            : $this->einzelspiel([$stufe, $name, null], $token);
    }

    private function einzelspiel(array $auswahl, string $alt): array
    {
        return $this->datenbank->transaktion(function () use ($auswahl, $alt): array
        {
            $this->partien->ersetzeToken($alt);
            $jetzt = ($this->uhr)();
            $partie = Partie::neu($auswahl, $jetzt, $this->zufall);
            $token = SpielRepository::uuid();
            $this->partien->erstelle($partie, [[$token, $this->spieler['kennung'] ?? '']], $jetzt);
            return [201, (new Spielansicht($partie, 0))->zustand($token, $jetzt)];
        });
    }

    /** Legt eine gemeinsame Partie und beide Sitzungen in der Beitrittstransaktion an. */
    private function beitreten(string $id, string $token, string $inhalt): array
    {
        $name = $this->spieler['anzeigename'] ?? self::name(substr($inhalt, 0, 512));
        if ($name === null)
        {
            return self::fehler(400, 'Geben Sie zuerst einen gültigen Spielernamen ein.');
        }
        return $this->datenbank->transaktion(function () use ($id, $token, $name): array
        {
            $einladung = $this->einladungen->beanspruche($id, $token, $this->uhr);
            if ($einladung === null)
            {
                return self::fehler(409, 'Diese Spielanfrage ist nicht mehr verfügbar.');
            }
            $jetzt = ($this->uhr)();
            $partie = Partie::neu([$einladung['stufe'], $einladung['name'], $name], $jetzt, $this->zufall);
            $gast = SpielRepository::uuid();
            $teilnahmen = [
                [$einladung['token'], $einladung['kennung']],
                [$gast, $this->spieler['kennung'] ?? ''],
            ];
            $this->partien->erstelle($partie, $teilnahmen, $jetzt);
            return [201, (new Spielansicht($partie, 1))->zustand($gast, $jetzt)];
        });
    }

    /** Prüft Fristen unter der Partiensperre und speichert auch Änderungen aus abgelehnten Anfragen. */
    private function mitPartie(string $aktion, string $token, string $inhalt): array
    {
        $sitzung = $this->partien->lade($token);
        $jetzt = ($this->uhr)();
        $gueltig = $sitzung !== null && $jetzt - $sitzung[3] < SpielRepository::AUFBEWAHRUNG;
        if (!$gueltig || ($aktion === 'GET /api/requests/status' && !$sitzung[2]->mehrspieler()))
        {
            return $aktion === 'GET /api/requests/status'
                ? [200, ['phase' => $this->einladungen->wartet($token, $jetzt) ? 'WAITING' : 'EXPIRED']]
                : self::fehler(404, 'Partie nicht gefunden.');
        }
        [, $seite, $partie] = $sitzung;
        $vorher = $partie->daten();
        $partie->fristen($jetzt);
        $fehler = (new Spielaktion($partie, $seite, $jetzt))->ausfuehren($aktion, $inhalt);
        $this->partien->speichere($sitzung, $vorher, $jetzt);
        return $fehler ?? [200, (new Spielansicht($partie, $seite))->zustand($token, $jetzt)];
    }

    /** Entfernt Java-Whitespace am Rand, prüft die UTF-16-Länge und erkennt ISO-Steuerzeichen. */
    private static function name(string $name): ?string
    {
        $leerraum = '[\x{0009}-\x{000D}\x{001C}-\x{0020}\x{1680}\x{2000}-\x{2006}'
            . '\x{2008}-\x{200A}\x{2028}\x{2029}\x{205F}\x{3000}]';
        $name = preg_replace('~\A' . $leerraum . '+|' . $leerraum . '+\z~u', '', $name);
        if ($name === null || $name === '' || preg_match('~[\x{0000}-\x{001F}\x{007F}-\x{009F}]~u', $name))
        {
            return null;
        }
        // Javas String.length zählt Zeichen außerhalb der BMP als zwei UTF-16-Codeeinheiten.
        $laenge = preg_match_all('~.~us', $name) + preg_match_all('~[\x{10000}-\x{10FFFF}]~u', $name);
        return $laenge <= 60 ? $name : null;
    }

    public static function fehler(int $status, string $meldung): array
    {
        return [$status, ['error' => $meldung]];
    }
}
