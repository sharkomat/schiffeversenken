<?php

declare(strict_types=1);

require __DIR__ . '/app/start.php';

try
{
    $konfiguration = spielKonfiguration();
    $datenbank = new Datenbank($konfiguration);
    if (($argv[1] ?? '') === 'migrieren')
    {
        $schema = $datenbank->sqlite ? 'sqlite' : 'mariadb';
        $skript = file_get_contents(__DIR__ . '/migration/' . $schema . '.sql');
        if (!$datenbank->sqlite)
        {
            $skript .= "\n" . file_get_contents(__DIR__ . '/migration/portal.sql');
        }
        foreach (explode(';', $skript) as $sql)
        {
            if (trim($sql) !== '')
            {
                $datenbank->pdo->exec($sql);
            }
        }
        if ($datenbank->sqlite)
        {
            foreach (['sitzungen', 'einladungen'] as $tabelle)
            {
                $spalten = $datenbank->abfrage("PRAGMA table_info($tabelle)")->fetchAll();
                if (!in_array('kennung', array_column($spalten, 'name'), true))
                {
                    $datenbank->pdo->exec("ALTER TABLE $tabelle ADD COLUMN kennung TEXT NOT NULL DEFAULT ''");
                }
            }
            $datenbank->pdo->exec('PRAGMA journal_mode = WAL');
        }
        echo "Schema eingerichtet.\n";
    }
    elseif (($argv[1] ?? '') === 'bereinigen')
    {
        $jetzt = spielUhr($konfiguration)();
        $datenbank->transaktion(static function () use ($datenbank, $jetzt): void
        {
            $datenbank->abfrage('DELETE FROM einladungen WHERE erstellt_am <= ?', [$jetzt - Einladungen::LEBENSDAUER]);
            $datenbank->abfrage('DELETE FROM partien WHERE aktiv_am <= ?', [$jetzt - SpielRepository::AUFBEWAHRUNG]);
        });
        echo "Abgelaufene Einladungen und alte Partien entfernt.\n";
    }
    else
    {
        fwrite(STDERR, "Verwendung: php php/datenbank.php migrieren|bereinigen\n");
        exit(2);
    }
}
catch (Throwable $fehler)
{
    fwrite(STDERR, 'Datenbankbefehl fehlgeschlagen (' . get_class($fehler) . ', ' . $fehler->getCode() . ").\n");
    exit(1);
}
