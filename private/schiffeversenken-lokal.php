<?php

declare(strict_types=1);

return [
    // Lokale SQLite-Datei in einem privaten Ordner. Alternativ ausdrücklich MariaDB konfigurieren:
    // 'dsn' => 'mysql:host=localhost;port=3306;dbname=schiffeversenken;charset=utf8mb4',
    // 'user' => 'SCHIFFE_DB_USER',
    // 'password' => 'SCHIFFE_DB_PASSWORT',
    'dsn' => 'sqlite:' . __DIR__ . '/schiffeversenken.sqlite',
    'zeitzone' => 'Europe/Berlin',
    // Für IONOS: '/Apps/schiffeversenken' (ohne abschließenden Schrägstrich).
    'basispfad' => '',
];
