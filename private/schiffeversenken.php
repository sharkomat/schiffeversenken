<?php

declare(strict_types=1);

return [
    // Lokale SQLite-Datei in einem privaten Ordner. Alternativ ausdrücklich MariaDB konfigurieren:
    'dsn' => 'mysql:host=db5022122158.hosting-data.io;port=3306;dbname=dbs16441389;charset=utf8mb4',
    'user' => '...',
    'password' => '...',
    //'dsn' => 'sqlite:' . __DIR__ . '/schiffeversenken.sqlite',
    'zeitzone' => 'Europe/Berlin',
    // Für IONOS: '/Apps/schiffeversenken' (ohne abschließenden Schrägstrich).
    'basispfad' => '/Apps/schiffeversenken',
];
