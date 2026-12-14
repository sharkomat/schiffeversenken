<?php

declare(strict_types=1);

$ordner = getenv('SCHIFFE_TEST_ORDNER');
$datenbankDatei = getenv('SCHIFFE_TEST_DB_KONFIG');
$datenbank = $datenbankDatei ? require $datenbankDatei : ['dsn' => 'sqlite:' . $ordner . '/test.sqlite'];
return [
    'basispfad' => '/Apps/schiffeversenken',
    'uhr' => static fn(): int => (int) file_get_contents($ordner . '/uhr'),
    'zufall' => new Random\Randomizer(new Random\Engine\Mt19937(42)),
] + $datenbank;
