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

Un seul APK à installer sur les deux appareils. L'application reconnaît toute seule le casque (émetteur) et la tablette (récepteur), et les relie en **Wi-Fi Direct**, sans box ni Internet. Après le premier appairage, **chaque casque retrouve sa tablette tout seul**, même après un redémarrage (version 1.4.0).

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
5. [Premier appairage (une seule fois)](#5-premier-appairage-une-seule-fois)
6. [Au quotidien et après un redémarrage](#6-au-quotidien-et-après-un-redémarrage)
7. [Diffuser : pas à pas](#7-diffuser--pas-à-pas)
8. [Diffusion discrète : rien dans le casque](#8-diffusion-discrète--rien-dans-le-casque)
9. [Régler l'image](#9-régler-limage)
10. [Dépannage](#10-dépannage)
11. [Pour les développeurs](#11-pour-les-développeurs)

## 1. Ce qu'il vous faut

- Un **Meta Quest 3** (ou 3S) avec le **mode développeur** activé (voir étape 3).
- Une **tablette Android 8.0 ou plus récente**.
- Le **Wi-Fi activé** sur les deux appareils : ils se relient en **Wi-Fi Direct** (aucune box, aucun point d'accès, aucun Internet). Android 10 ou plus récent.
- **La même version** de l'application sur tous les casques et toutes les tablettes (la 1.4.0 ne se relie pas aux versions précédentes).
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

## 5. Premier appairage (une seule fois)

Plus de mode à choisir ni de réglage réseau : l'application sait si elle tourne sur un casque Meta Quest (émetteur) ou sur une tablette (récepteur). La liaison se fait **uniquement en Wi-Fi Direct**.

1. **Sur la tablette** : ouvrez Quest3Replika et acceptez l'autorisation « Appareils Wi-Fi à proximité ». La tablette affiche son nom en grand, par exemple **« Tablette A7K2 »**.
2. **Dans le casque** : ouvrez Quest3Replika (même autorisation). L'écran « Quelle est votre tablette ? » liste les tablettes proches : **touchez celle qui porte le nom affiché sur votre tablette**.
3. Le casque rejoint la tablette, sans invitation à accepter, et s'en souvient. Lancez la diffusion : la tablette **associe le premier casque qui la rejoint** et affiche son image.

**Plusieurs paires dans la même pièce** : chaque tablette a son propre nom, son propre lien Wi-Fi Direct et son canal 5 GHz (choisi tout seul). Un casque ne rejoint que sa tablette, une tablette n'affiche que son casque.

## 6. Au quotidien et après un redémarrage

Rien à refaire : ouvrez l'application sur la tablette et dans le casque.

- La **tablette** recrée son lien Wi-Fi Direct avec **toujours le même nom et le même mot de passe**, et affiche « Casque … associé ».
- Le **casque** rejoint sa tablette tout seul (il réessaie toutes les quelques secondes tant qu'elle n'est pas prête) et affiche « Connecté à Tablette … ». Il ne reste qu'à toucher **Démarrer la diffusion**.
- Pour changer : **« Changer de tablette »** en bas de l'écran du casque, ou **« Changer de casque »** en bas de l'écran de la tablette.

> Appui long sur le logo QR en haut à gauche : bascule émetteur / récepteur, au cas où la détection automatique se tromperait.

## 7. Diffuser : pas à pas

1. **Tablette** : ouvrez l'application, elle attend son casque.
2. **Casque** : ouvrez l'application, vérifiez « Connecté à Tablette … », touchez **Démarrer la diffusion** puis acceptez la fenêtre système de capture d'écran (**Commencer** / **Start now** ; Android l'exige à chaque démarrage).
3. **L'application se ferme aussitôt** dans le casque : lancez votre jeu. La tablette passe en plein écran sur l'image du casque.

<p align="center"><img src="docs/screenshots/06-flux.png" width="80%" alt="Flux reçu sur la tablette" /></p>

Sur la tablette, **touchez l'écran** pour afficher ou masquer :

- **Remplir l'écran / Image entière** : image plein écran (un peu coupée en haut et en bas) ou image entière avec des bandes noires, appliqué en direct ;
- **Arrêter la diffusion** : arrête le casque et revient à l'accueil, qui attend la prochaine diffusion ;
- le nom du casque et les images par seconde.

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

Le Quest 3 envoie une seule image (environ 4:5). La sortie est toujours en **paysage 1280x720 (16:9)** à 5 Mbit/s, sans réglage. Le seul choix, **Remplir l'écran / Image entière**, se fait sur la tablette pendant la diffusion (voir l'étape 7).

## 10. Dépannage

<details>
<summary><b>Un casque s'affiche sur la mauvaise tablette</b></summary>

Sur la tablette, touchez **« Changer de casque »** ; dans le casque, **« Changer de tablette »** puis touchez la bonne. La tablette associe ensuite le premier casque qui la rejoint.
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
<summary><b>Le casque ne retrouve pas sa tablette</b></summary>

Ouvrez l'application sur la tablette (c'est elle qui crée le lien) et vérifiez que le Wi-Fi est activé des deux côtés. Le casque réessaie tout seul toutes les 8 secondes. S'il ne la voit toujours pas : « Changer de tablette » puis touchez-la de nouveau.
</details>

<details>
<summary><b>Image saccadée ou en retard</b></summary>

Éloignez les paires les unes des autres et évitez les obstacles entre le casque et sa tablette.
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

C'est voulu. Pour la rouvrir, lancez-la depuis *Bibliothèque → Sources inconnues*. L'image se règle depuis la tablette.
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
- **Liaison** : Wi-Fi Direct uniquement. La tablette crée le groupe `DIRECT-QR-<code>` (192.168.49.1), mot de passe déduit du code, et annonce son code par un service DNS-SD Wi-Fi Direct (`_q3r._tcp`, TXT `c`). Le casque mémorise le code et rejoint le groupe avec `WifiP2pConfig.Builder` (nom + mot de passe), sans invitation.
- **Découverte du casque** : balise UDP `QM2|port|code|nom` (port 47801) sur l'interface p2p ; la tablette n'écoute que le sous-réseau 192.168.49.x.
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
