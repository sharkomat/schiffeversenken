<?php

declare(strict_types=1);

return [
    'DEUTSCHLAND' => [
        'label' => 'Deutschland', 'code' => 'DE',
        'flotte' => [
            ['Schlachtschiff', 'Bismarck-Klasse', 5, 'Schlachtschiff'],
            ['Schlachtschiff', 'Scharnhorst-Klasse', 4, 'Schlachtschiff'],
            ['Fregatte', 'Baden-Württemberg-Klasse', 3, 'Fregatte'],
            ['Fregatte', 'Sachsen-Klasse', 3, 'Fregatte'],
            ['U-Boot', 'Klasse 212A', 2, 'U-Boot'],
        ],
    ],
    'RUSSLAND' => [
        'label' => 'Russland', 'code' => 'RU',
        'flotte' => [
            ['Schwerer flugzeugtragender Kreuzer', 'Admiral-Kusnezow-Klasse', 5, 'Kreuzer'],
            ['Kreuzer', 'Slawa-Klasse', 4, 'Kreuzer'],
            ['Zerstörer', 'Udaloy-Klasse', 3, 'Zerstoerer'],
            ['Fregatte', 'Admiral-Grigorowitsch-Klasse', 3, 'Fregatte'],
            ['U-Boot', 'Improved-Kilo-Klasse', 2, 'U-Boot'],
        ],
    ],
    'USA' => [
        'label' => 'USA', 'code' => 'US',
        'flotte' => [
            ['Flugzeugträger', 'Gerald-R.-Ford-Klasse', 5, 'Flugzeugtraeger'],
            ['Schlachtschiff', 'South-Dakota-Klasse', 4, 'Schlachtschiff'],
            ['Leichter Kreuzer', 'Atlanta-Klasse', 3, 'Kreuzer'],
            ['Zerstörer', 'Fletcher-Klasse', 3, 'Zerstoerer'],
            ['U-Boot', 'Gato-Klasse', 2, 'U-Boot'],
        ],
    ],
    'JAPAN' => [
        'label' => 'Japan', 'code' => 'JP',
        'flotte' => [
            ['Hubschrauberträger', 'Izumo-Klasse', 5, 'Hubschraubertraeger'],
            ['Hubschrauberträger', 'Hyūga-Klasse', 4, 'Hubschraubertraeger'],
            ['Lenkwaffenzerstörer', 'Maya-Klasse', 3, 'Zerstoerer'],
            ['Fregatte', 'Mogami-Klasse', 3, 'Fregatte'],
            ['U-Boot', 'Taigei-Klasse', 2, 'U-Boot'],
        ],
    ],
    'FRANKREICH' => [
        'label' => 'Frankreich', 'code' => 'FR',
        'flotte' => [
            ['Flugzeugträger', 'Charles de Gaulle', 5, 'Flugzeugtraeger'],
            ['Amphibischer Hubschrauberträger', 'Mistral-Klasse', 4, 'Hubschraubertraeger'],
            ['Luftverteidigungsfregatte', 'Horizon-Klasse', 3, 'Fregatte'],
            ['Mehrzweckfregatte', 'Aquitaine-Klasse', 3, 'Fregatte'],
            ['U-Boot', 'Suffren-Klasse', 2, 'U-Boot'],
        ],
    ],
    'VEREINIGTES_KOENIGREICH' => [
        'label' => 'Vereinigtes Königreich', 'code' => 'GB',
        'flotte' => [
            ['Flugzeugträger', 'Queen-Elizabeth-Klasse', 5, 'Flugzeugtraeger'],
            ['Leichter Flugzeugträger', 'Invincible-Klasse', 4, 'Flugzeugtraeger'],
            ['Zerstörer', 'Daring-Klasse', 3, 'Zerstoerer'],
            ['Fregatte', 'Duke-Klasse', 3, 'Fregatte'],
            ['U-Boot', 'Astute-Klasse', 2, 'U-Boot'],
        ],
    ],
    'CHINA' => [
        'label' => 'China', 'code' => 'CN',
        'flotte' => [
            ['Flugzeugträger', 'Fujian (Typ 003)', 5, 'Flugzeugtraeger'],
            ['Amphibisches Docklandungsschiff', 'Typ 071', 4, 'Docklandungsschiff'],
            ['Lenkwaffenzerstörer', 'Typ 052D', 3, 'Zerstoerer'],
            ['Fregatte', 'Typ 054A', 3, 'Fregatte'],
            ['Korvette', 'Typ 056A', 2, 'Korvette'],
        ],
    ],
];
