# LAB13 — GPS Tracker Android

Application Android de suivi GPS en temps réel avec visualisation cartographique via OSMDroid.

## Fonctionnalités

- **Acquisition GPS** : récupère la position (latitude, longitude, altitude, précision) en temps réel
- **Envoi backend** : chaque fix GPS est transmis au serveur PHP via HTTP POST (Volley)
- **Carte interactive** : affiche tous les points enregistrés sur une carte OpenStreetMap
- **Détail des marqueurs** : tap sur un pin pour voir coordonnées et horodatage
- **Recentrage rapide** : bouton pour revenir au dernier point enregistré

## Architecture

```
app/
├── MainActivity.java         # Suivi GPS + envoi des positions
├── GoogleMapActivity.java    # Affichage carte OSMDroid + marqueurs
└── res/
    ├── layout/activity_main.xml
    └── layout/activity_google_map.xml
```

## Backend PHP requis

Deux endpoints à déployer dans `map_project/` sur un serveur local :

| Fichier               | Méthode | Rôle                          |
|-----------------------|---------|-------------------------------|
| `createPosition.php`  | POST    | Insère latitude, longitude, date, imei |
| `getPosition.php`     | POST    | Retourne la liste JSON `{ "positions": [...] }` |

### Schéma de base de données

```sql
CREATE TABLE positions (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    latitude  DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    date      DATETIME NOT NULL,
    imei      VARCHAR(64)
);
```

## Dépendances

```gradle
implementation 'com.android.volley:volley:1.2.1'
implementation 'org.osmdroid:osmdroid-android:6.1.18'
```

## Permissions

```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.INTERNET" />
```

## Lancement en émulateur

L'URL `10.0.2.2` redirige vers `localhost` de la machine hôte.  
Lancer XAMPP / WAMP avec le dossier `map_project/` dans `htdocs/`.
