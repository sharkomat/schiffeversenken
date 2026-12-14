<?php

declare(strict_types=1);

/** Verwaltet PDO-Verbindungen und atomare Schreibtransaktionen für beide Datenbanktypen.
 * AI generated
 */
final class Datenbank
{
    public readonly PDO $pdo;
    public readonly bool $sqlite;

    public function __construct(array $konfiguration)
    {
        $dsn = $konfiguration['dsn'];
        $treiber = explode(':', $dsn, 2)[0];
        if (!in_array($treiber, ['sqlite', 'mysql'], true))
        {
            throw new InvalidArgumentException('Datenbanktreiber muss explizit gewählt werden.');
        }
        $this->sqlite = $treiber === 'sqlite';
        if ($this->sqlite && (substr($dsn, 7) === '' || substr($dsn, 7) === ':memory:'))
        {
            throw new InvalidArgumentException('SQLite benötigt einen persistenten Dateipfad.');
        }
        $this->pdo = new PDO($dsn, $konfiguration['user'] ?? null, $konfiguration['password'] ?? null, [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        ]);
        if ($this->sqlite)
        {
            $this->pdo->exec('PRAGMA foreign_keys = ON');
            $this->pdo->exec('PRAGMA busy_timeout = 5000');
        }
        else
        {
            $this->pdo->setAttribute(PDO::ATTR_EMULATE_PREPARES, false);
        }
    }

    public function abfrage(string $sql, array $werte = []): PDOStatement
    {
        $anfrage = $this->pdo->prepare($sql);
        $anfrage->execute($werte);
        return $anfrage;
    }

    public function sperre(): string
    {
        return $this->sqlite ? '' : ' FOR UPDATE';
    }

    /** Sperrt SQLite-Schreiber vor dem ersten Lesen und wiederholt MariaDB-Deadlocks begrenzt. */
    public function transaktion(callable $aktion): mixed
    {
        for ($versuch = 0; ; $versuch++)
        {
            $this->sqlite ? $this->pdo->exec('BEGIN IMMEDIATE') : $this->pdo->beginTransaction();
            try
            {
                $antwort = $aktion();
                $this->sqlite ? $this->pdo->exec('COMMIT') : $this->pdo->commit();
                return $antwort;
            }
            catch (Throwable $fehler)
            {
                if ($this->sqlite || $this->pdo->inTransaction())
                {
                    $this->sqlite ? $this->pdo->exec('ROLLBACK') : $this->pdo->rollBack();
                }
                if ($versuch >= 2 || !$fehler instanceof PDOException
                    || !in_array((int) ($fehler->errorInfo[1] ?? 0), [1205, 1213], true))
                {
                    throw $fehler;
                }
            }
        }
    }
}
