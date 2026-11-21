<div align="center">

# 🥽 Quest3Replika

![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Quest 3](https://img.shields.io/badge/Cible-Meta%20Quest%203%20%2F%203S-0064E0?logo=meta&logoColor=white)
![H.264](https://img.shields.io/badge/Vid%C3%A9o-H.264%201280x720%2030i%2Fs-0D0D0F)
![Sans Internet](https://img.shields.io/badge/Internet-non%20requis-43A047)

</div>

---

**Diffusez l'écran de votre Meta Quest 3 sur une tablette Android, en temps réel, sans Internet.**

Un seul APK à installer sur les deux appareils. Au lancement, choisissez **Émetteur** sur le Quest 3 et **Récepteur** sur la tablette : la tablette affiche ce que voit le joueur, en paysage 16:9, avec une latence minimale.

**Plusieurs paires dans la même pièce** : chaque tablette est **associée à son casque** (code unique) et ne se connecte qu'à lui ; un casque déjà utilisé refuse les autres tablettes. Deux casques et deux tablettes fonctionnent côte à côte sans se mélanger (version 1.3.0 et plus).

<p align="center">
  <img src="docs/screenshots/01-emetteur.png" width="49%" alt="Mode Émetteur sur le Quest 3" />
  <img src="docs/screenshots/06-flux.png" width="49%" alt="Flux reçu sur la tablette" />
</p>

> Les captures d'écran sont générées automatiquement dans un émulateur Android par le workflow `Captures d'écran` (dossier [`docs/screenshots`](docs/screenshots)).

## Sommaire

1. [Ce qu'il vous faut](#1-ce-quil-vous-faut)
2. [Télécharger l'APK](#2-télécharger-lapk)
3. [Installer sur le Meta Quest 3](#3-installer-sur-le-meta-quest-3)
4. [Installer sur la tablette](#4-installer-sur-la-tablette)
5. [Connexion directe, sans box](#5-connexion-directe-sans-box)
6. [Associer chaque casque à sa tablette](#6-associer-chaque-casque-à-sa-tablette)
7. [Diffuser : pas à pas](#7-diffuser--pas-à-pas)
8. [Diffusion discrète : rien dans le casque](#8-diffusion-discrète--rien-dans-le-casque)
9. [Régler l'image](#9-régler-limage)
10. [Dépannage](#10-dépannage)
11. [Pour les développeurs](#11-pour-les-développeurs)

## 1. Ce qu'il vous faut

- Un **Meta Quest 3** (ou 3S) avec le **mode développeur** activé (voir étape 3).
- Une **tablette Android 8.0 ou plus récente**.
- Une liaison entre les deux : le plus simple est le **lien direct Wi-Fi Direct** intégré à l'appli (aucune box, aucun point d'accès, voir l'étape 5). Le point d'accès de la tablette ou une box fonctionnent aussi. Aucun accès Internet n'est nécessaire.
- **La même version** de l'application sur tous les casques et toutes les tablettes (la 1.3.0 ne communique pas avec les versions précédentes).
- Un **PC** (Windows, macOS ou Linux) avec un câble USB-C pour installer l'APK sur le casque.

## 2. Télécharger l'APK

Ouvrez la page [**Releases**](https://darcat-prod.org/Ben_RS/Quest3Replika/releases) du dépôt et téléchargez le fichier `Quest3Replika-vX.Y.Z.apk` de la dernière version (par exemple `Quest3Replika-v1.3.0.apk`).

Le même APK s'installe sur le Quest 3 et sur la tablette.

## 3. Installer sur le Meta Quest 3

### 3.1 Activer le mode développeur (une seule fois)

1. Sur <https://developers.meta.com>, connectez-vous avec votre compte Meta et créez une **organisation** (n'importe quel nom).
2. Sur votre téléphone, ouvrez l'application **Meta Horizon** → **Appareils** → votre Quest 3 → **Paramètres du casque** → **Mode développeur** → activez-le.
3. Redémarrez le casque.

### 3.2 Installer l'APK avec adb

1. Installez les [**platform-tools Android**](https://developer.android.com/tools/releases/platform-tools) sur le PC (ils contiennent `adb`) et décompressez-les.
2. Branchez le Quest 3 au PC en USB-C, mettez le casque : acceptez **« Autoriser le débogage USB »** en cochant **« Toujours autoriser depuis cet ordinateur »**.
3. Ouvrez un terminal dans le dossier `platform-tools` et lancez :

```bash
adb devices
# List of devices attached
# 2G0YC1ZF8B0XXX    device      <- le Quest 3 doit apparaître comme "device"

adb install -r Quest3Replika-v1.3.0.apk
# Success
```

Si `adb devices` affiche `unauthorized`, remettez le casque : la fenêtre d'autorisation y attend votre réponse.

4. Dans le casque : **Bibliothèque** → menu déroulant en haut à droite → **Sources inconnues** → **Quest3Replika**.

> Astuce : pour les mises à jour sans câble, faites une fois `adb tcpip 5555` (câble branché), puis `adb connect <IP-du-Quest>:5555`.

## 4. Installer sur la tablette

Au choix :

- **Sans PC** : copiez l'APK sur la tablette (téléchargement direct depuis la page Releases, clé USB, Drive…), ouvrez-le et autorisez l'installation depuis cette source quand Android le demande.
- **Avec adb** : activez *Options pour les développeurs* → *Débogage USB* sur la tablette, branchez-la, puis `adb install -r Quest3Replika-….apk`.

## 5. Connexion directe, sans box

Le casque peut se connecter **directement à la tablette** : aucun routeur, aucune box, aucun Internet. Deux méthodes, au choix.

### Méthode A (recommandée) : lien direct Wi-Fi Direct, intégré à l'appli

Fonctionne même sur les tablettes sans point d'accès Wi-Fi (par exemple Samsung Galaxy Tab S8 Wi-Fi).

1. **Sur la tablette** (mode Récepteur) : touchez **« Créer le lien direct (Wi-Fi Direct) »**. Acceptez l'autorisation « Appareils Wi-Fi à proximité ».
   La tablette affiche alors son nom, par exemple **« Galaxy Tab S8 (A1:B2) »** : les 5 derniers caractères permettent de distinguer deux tablettes du même modèle.
2. **Dans le casque** (mode Émetteur) : touchez **« Connexion directe à la tablette »** (autorisation à accepter une seule fois). La première fois, le casque affiche la liste des tablettes : **touchez celle qui porte le même nom** que votre tablette. Le casque s'en souvient et ne se connectera plus qu'à elle.
3. **Sur la tablette** : une invitation de connexion s'affiche, **acceptez-la** (au premier lien seulement).
4. Le casque affiche « Connecté à la tablette en lien direct » : lancez la diffusion (étape 7). Le lien reste actif quand l'appli se ferme (mode discret).

**Plusieurs paires casque/tablette en même temps** : chaque tablette utilise son propre canal 5 GHz (bouton « Canal 5 GHz » sous « Créer le lien direct » : si deux tablettes affichent le même numéro, touchez-le sur l'une d'elles). Un casque ne rejoint jamais d'office une autre tablette que la sienne : si sa tablette habituelle n'est pas encore visible, il l'attend, et la liste permet d'en choisir une autre si besoin.

Pendant la diffusion, le casque peut perdre son accès Internet habituel si Android le décide : ce n'est pas nécessaire à la diffusion.

### Méthode B : point d'accès Wi-Fi de la tablette

Si votre tablette propose un point d'accès mobile :

1. **Sur la tablette** : activez le **point d'accès Wi-Fi** (Paramètres → Connexions → Point d'accès mobile), de préférence en **5 GHz**.
2. **Dans le casque** : *Paramètres → Wi-Fi* → choisissez le réseau de la tablette (une seule fois : le Quest le retient). « Pas d'Internet » est normal.
3. Lancez la diffusion : la tablette **trouve le casque toute seule** grâce à une petite balise (sans mDNS).

<p align="center"><img src="docs/screenshots/05b-connexion-directe.png" width="80%" alt="Carte « Connexion directe » du mode Récepteur" /></p>

## 6. Associer chaque casque à sa tablette

Chaque appareil possède un **code unique** de 4 caractères, tiré au hasard à la première ouverture (par exemple `7K3F`).

**Dans le casque** (mode Émetteur), la rubrique **« Nom de ce casque »** permet de lui donner un nom parlant : **« Casque 1 »**, **« Casque 2 »**… (par défaut « Casque 7K3F »). Son code est affiché juste en dessous.

**Sur la tablette** (mode Récepteur), quand le casque diffuse, il apparaît dans la liste avec son nom et son code. **Touchez votre casque une fois** : il devient le **casque associé** (★) de cette tablette.

Ensuite :

- la tablette **ne se connecte automatiquement qu'à son casque associé**, jamais « au premier trouvé » ;
- elle le suit par son code, même si son adresse IP change, et se reconnecte toute seule après une coupure ;
- **un casque en cours de diffusion est réservé à sa tablette** : une autre tablette qui essaie de s'y connecter affiche « Ce casque est déjà utilisé par Tablette XXXX ». Après une coupure, la place reste réservée 15 secondes pour que la bonne tablette revienne ;
- pour changer de casque : **« Oublier ce casque (en associer un autre) »**, puis touchez le nouveau.

Le code de la tablette est affiché sous le casque associé (« Code de cette tablette »).

L'adresse IP de la tablette est affichée dans cette carte, au cas où il faudrait saisir une connexion manuelle.

## 7. Diffuser : pas à pas

### Étape 1 : la tablette en mode Récepteur

Lancez Quest3Replika sur la tablette et choisissez **Récepteur (tablette)**. Laissez cochée l'option **« Se connecter automatiquement au casque associé »** : dès que son casque diffuse, la tablette passe en plein écran sur son image.

<p align="center"><img src="docs/screenshots/05-recepteur.png" width="80%" alt="Mode Récepteur : liste des casques trouvés" /></p>

La toute première fois, aucun casque n'est associé : touchez le vôtre dans la liste (voir [l'étape 6](#6-associer-chaque-casque-à-sa-tablette)).

Si la découverte automatique ne fonctionne pas sur votre réseau, tapez l'adresse IP affichée par le casque dans **Adresse IP manuelle** puis touchez **Connexion manuelle**.

### Étape 2 : le Quest 3 en mode Émetteur

Dans le casque, lancez Quest3Replika et choisissez **Émetteur (Meta Quest 3)**. Les réglages par défaut conviennent pour un premier essai : image entière en 16:9 (« Remplir »), 5 Mbit/s.

<p align="center"><img src="docs/screenshots/01-emetteur.png" width="80%" alt="Mode Émetteur et réglages" /></p>

Touchez **Démarrer la diffusion**, puis acceptez la fenêtre système de capture d'écran (**Commencer** / **Start now**). Elle est demandée à chaque démarrage, c'est une exigence d'Android.

<p align="center"><img src="docs/screenshots/02-consentement.png" width="80%" alt="Fenêtre de consentement à la capture d'écran" /></p>

**L'application se ferme aussitôt toute seule** : le casque revient à l'accueil et la diffusion continue en arrière-plan.

<p align="center"><img src="docs/screenshots/03-diffusion.png" width="80%" alt="Après le démarrage, l'application s'est fermée : le casque est libre" /></p>

### Étape 3 : jouez !

Lancez n'importe quel jeu ou application VR : la diffusion continue en arrière-plan, sans rien afficher dans le casque. Le joueur ne voit que son jeu ou sa vidéo (voir [l'étape 8](#8-diffusion-discrète--rien-dans-le-casque)).

Sur la tablette, l'image s'affiche en plein écran. Touchez l'écran pour afficher ou masquer les statistiques (résolution, images par seconde, débit).

<p align="center"><img src="docs/screenshots/06-flux.png" width="80%" alt="Flux reçu sur la tablette" /></p>

> Capture réalisée dans l'émulateur, où émetteur et récepteur tournent sur le même appareil : la tablette affiche donc son propre écran (effet miroir) et l'encodage logiciel limite la cadence. Sur un vrai Quest 3, vous verrez l'image du casque à 30 i/s.

**Pour arrêter, depuis la tablette** : touchez l'écran pour afficher les statistiques, puis **« Arrêter la diffusion du casque »**. Rien n'est à faire dans le casque. Si le Wi-Fi coupe, la tablette se reconnecte toute seule.

## 8. Diffusion discrète : rien dans le casque

Pendant la diffusion, le joueur ne doit voir que son jeu. Quest3Replika est conçu pour cela :

- **L'application se ferme** dès que la diffusion démarre (aucune fenêtre ne reste dans le casque).
- **Aucune notification visible** : le service de capture utilise une notification de priorité minimale, silencieuse, sans icône ni bulle. L'application ne demande jamais l'autorisation d'afficher des notifications (sous Android 13 et plus, sans cette autorisation, la notification n'apparaît pas).
- **Aucune fenêtre de permission** au lancement.
- **L'arrêt se fait depuis la tablette** (bouton « Arrêter la diffusion du casque »).

### Démarrer sans toucher à l'interface du casque

Depuis un PC (câble USB ou `adb connect`), cette commande ouvre l'application et lance la diffusion directement :

```bash
adb shell am start -n com.tiboard.quest3replika/.MainActivity --ez autostart true
```

### Ce qu'Android impose et que l'application ne peut pas masquer

- Au démarrage, Android affiche **une fenêtre de consentement** à la capture d'écran (« Commencer »). Elle apparaît une fois, avant que le joueur ne lance son jeu. Option avancée **à tester sur votre casque** : `adb shell appops set com.tiboard.quest3replika PROJECT_MEDIA allow` autorise l'application à capturer sans cette fenêtre sur certaines versions d'Android.
- Le système peut afficher son propre indicateur « enregistrement / diffusion en cours ». Il appartient au système et ne peut pas être retiré par une application.

## 9. Régler l'image

Le Quest 3 envoie une seule image (environ 4:5). La sortie est toujours en **paysage 1280x720 (16:9)**, adaptée à la tablette.

| Réglage | Effet |
|---|---|
| **Remplir l'écran de la tablette** | Activé : l'image occupe tout l'écran, un peu coupée en haut et en bas. Désactivé : image entière avec des bandes noires |
| **Zoom** (100 à 200 %) | Resserre l'image sur le centre |
| **Décalage horizontal / vertical** | Déplace la zone affichée (utile dès que l'image est coupée ou zoomée) |
| **Débit vidéo** (2 à 10 Mbit/s) | Qualité de l'image contre fluidité : baissez-le si l'image saccade, surtout avec plusieurs paires dans la même pièce |
| **Recadrer sur l'œil gauche** | Seulement si le casque envoie deux images côte à côte (désactivé par défaut) |

Tous ces réglages s'appliquent **en direct** pendant la diffusion : rouvrez Quest3Replika dans le casque, bougez les curseurs et regardez le résultat sur la tablette.

## 10. Dépannage

<details>
<summary><b>Un casque s'affiche sur la mauvaise tablette</b></summary>

Sur chaque tablette, vérifiez le **casque associé** (★, nom et code). Si ce n'est pas le bon : « Oublier ce casque », puis touchez le bon. Donnez des noms différents aux casques (« Casque 1 », « Casque 2 »).
</details>

<details>
<summary><b>« Ce casque est déjà utilisé par Tablette XXXX »</b></summary>

Une autre tablette diffuse déjà ce casque : associez cette tablette à l'autre casque, ou arrêtez la réception sur l'autre tablette (le casque se libère 15 s plus tard).
</details>

<details>
<summary><b>« Version incompatible »</b></summary>

Installez la même version sur tous les casques et toutes les tablettes.
</details>

<details>
<summary><b>La tablette ne trouve pas le casque</b></summary>

Vérifiez que le casque est bien connecté au Wi-Fi de la tablette (ou que les deux sont sur le même réseau). Certaines box bloquent la découverte (« isolation des clients ») : préférez le point d'accès de la tablette, ou utilisez la connexion manuelle avec l'adresse IP du casque.
</details>

<details>
<summary><b>Le casque ne se connecte pas au point d'accès de la tablette</b></summary>

Vérifiez le mot de passe, essayez la bande 2,4 GHz si la 5 GHz n'est pas visible, et gardez le point d'accès actif (certaines tablettes l'éteignent sans appareil connecté).
</details>

<details>
<summary><b>Image saccadée ou en retard</b></summary>

Passez en 5 GHz, donnez un canal différent à chaque tablette, baissez le débit à 3-4 Mbit/s.
</details>

<details>
<summary><b>Écran noir au début</b></summary>

Normal pendant moins d'une seconde : la tablette attend la première image complète.
</details>

<details>
<summary><b>La diffusion s'arrête quand le casque se met en veille</b></summary>

Le système coupe la capture : relancez la diffusion depuis l'application.
</details>

<details>
<summary><b>`adb install` répond `INSTALL_FAILED_UPDATE_INCOMPATIBLE`</b></summary>

L'ancienne version a une autre signature : `adb uninstall com.tiboard.quest3replika`, puis réinstallez.
</details>

<details>
<summary><b>L'application ne se réouvre pas dans le casque pendant la diffusion</b></summary>

C'est voulu. Pour la rouvrir (réglages de l'image), lancez-la depuis *Bibliothèque → Sources inconnues* : les curseurs agissent en direct.
</details>

Journaux utiles (casque ou tablette branchés au PC) :

```bash
adb logcat -s CaptureService StreamSender Beacon NsdScanner VideoEncoder ScreenCapturer GlCropRenderer StreamReceiver VideoDecoder
```

## 11. Pour les développeurs

### Fonctionnement

```
Quest 3 (Émetteur)                                                     Tablette (Récepteur)
MediaProjection → VirtualDisplay → GL (cadrage 16:9)                  TCP → MediaCodec (décodeur
→ MediaCodec H.264 (CBR, sans images B) → socket TCP (TCP_NODELAY)  ──▶  faible latence) → SurfaceView
                         annonce mDNS _questmirror._tcp  ◀── découverte NSD automatique
```

- **Vidéo** : H.264 matériel, 1280x720 à 30 i/s, débit de 2 à 10 Mbit/s (5 par défaut), image clé chaque seconde et à chaque connexion. Pas d'audio.
- **Latence** : aucun tampon de lecture. Si le Wi-Fi sature, l'émetteur jette le retard (plus de ~200 ms en file) et repart sur une image clé plutôt que d'accumuler du décalage.
- **Découverte** : Wi-Fi Direct (la tablette crée le groupe, 192.168.49.1), NSD/mDNS (`_questmirror._tcp`, port 47800, attribut TXT `id`), balise UDP `QM2|port|code|nom` du casque (port 47801), IP manuelle en secours.
- **Appairage** (protocole v2) : à la connexion, le casque envoie son code et son nom, la tablette répond par les siens. La tablette vérifie que c'est son casque associé ; le casque refuse (`BUSY`) toute autre tablette tant que la sienne est connectée, puis 15 s après une coupure. Une connexion morte (plus aucun envoi possible pendant 6 s) est libérée.
- **Arrière-plan** : service au premier plan de type `mediaProjection`, WakeLock, WifiLock basse latence, MulticastLock.
- **Aucune dépendance externe** : SDK Android et bibliothèque standard Kotlin uniquement.

### Compiler

Prérequis : Android Studio (Ladybug ou plus récent) ou JDK 17 + SDK Android (plateforme 35).

```bash
git clone https://darcat-prod.org/Ben_RS/Quest3Replika.git
cd Quest3Replika
./gradlew assembleRelease        # Windows : gradlew.bat assembleRelease
# APK : app/build/outputs/apk/release/app-release.apk
```

### Publier une version

Le nom de l'APK se termine par la version (`Quest3Replika-v1.3.0.apk`), lue dans `versionName` de `app/build.gradle.kts`. Pour publier : augmenter `versionName` et `versionCode`, pousser sur `main`, puis créer la release `vX.Y.Z` (tag identique à `versionName`) sur la page Releases du Gitea.

Le workflow `.github/workflows/build-apk.yml` tourne sur le runner Gitea Actions (Windows) : à chaque push sur `main`, il publie l'APK dans la prérelease `latest` ; pour une pull request, dans `pr-N` ; pour un tag `v*`, il joint l'APK à la release du tag.

### Signature

Le dépôt contient un keystore de debug (`keystore/debug.keystore`, mot de passe `android`) : toutes les compilations ont la même signature, donc `adb install -r` met à jour l'application sans la désinstaller. Pour une clé privée, définissez les variables d'environnement (ou secrets de CI) `QR_KEYSTORE_BASE64` (keystore encodé en base64), `QR_KEYSTORE_PASSWORD`, `QR_KEY_ALIAS` et `QR_KEY_PASSWORD` : le workflow les utilise automatiquement (il faudra alors désinstaller une fois l'ancienne version).

### Permissions

| Permission | Pourquoi |
|---|---|
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Service de capture qui tourne en arrière-plan (obligatoire depuis Android 14) |
| `POST_NOTIFICATIONS` (déclarée mais **jamais demandée**) | Notification du service de capture ; sans l'autorisation, elle reste invisible, ce qui garde le casque propre |
| `NEARBY_WIFI_DEVICES` (`neverForLocation`, Android 13+) | Wi-Fi local et lien direct, sans accès à la localisation (demandée une seule fois, au premier lien direct) |
| `CHANGE_WIFI_STATE`, `ACCESS_FINE_LOCATION` (jusqu'à Android 12 seulement) | Lien direct Wi-Fi Direct ; avant Android 13, Android impose l'autorisation de localisation pour chercher des appareils Wi-Fi |
| `CHANGE_WIFI_MULTICAST_STATE` | Réception des annonces mDNS |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Sockets TCP en réseau local (aucun accès Internet utilisé) |
| `WAKE_LOCK` | Empêcher la mise en veille du CPU / Wi-Fi pendant la diffusion |

La capture d'écran elle-même passe par la fenêtre de consentement système MediaProjection, à accepter à chaque démarrage de diffusion (exigence d'Android 14).

### Structure du projet

```
app/src/main/java/com/tiboard/quest3replika/
├── MainActivity.kt              Choix du mode, réglages, lancement émetteur / liste des émetteurs
├── common/
│   ├── Protocol.kt              Protocole binaire v2 (identités, CONFIG, FRAME, BUSY, image clé, arrêt)
│   ├── Permissions.kt           Utilitaires de permissions et adresses IP locales
│   └── Prefs.kt                 Réglages, code unique, nom du casque, casque associé, cadrage
├── discovery/
│   ├── NsdAdvertiser.kt         Annonce mDNS de l'émetteur
│   ├── NsdScanner.kt            Découverte et résolution des émetteurs
│   ├── Beacon.kt                Balise UDP casque → tablette (code + nom du casque)
│   └── WifiDirect.kt            Lien direct Wi-Fi Direct, canal 5 GHz, choix de la tablette
├── sender/
│   ├── CaptureService.kt        Service au premier plan mediaProjection, verrous, notification
│   ├── ScreenCapturer.kt        VirtualDisplay + reconstruction du pipeline à chaud
│   ├── GlCropRenderer.kt        Recadrage/redimensionnement GPU (OpenGL ES 2, texture externe)
│   ├── VideoEncoder.kt          Encodeur H.264 matériel faible latence
│   └── StreamSender.kt          Serveur TCP, une seule tablette à la fois, abandon du retard
└── receiver/
    ├── ReceiverActivity.kt      Affichage plein écran, ratio conservé, statistiques
    ├── StreamReceiver.kt        Client TCP, vérification du casque, reconnexion automatique
    └── VideoDecoder.kt          Décodeur H.264 matériel en mode faible latence
```

### Limites connues

- Pas d'audio (choix de conception pour cette version).
- Une seule tablette par casque à la fois (voulu : c'est ce qui empêche les paires de se mélanger).
- La fenêtre de consentement à la capture et l'indicateur système de diffusion ne peuvent pas être masqués (Android).
