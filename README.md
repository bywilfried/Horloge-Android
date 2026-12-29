# <img width="24" height="24" alt="" src="fastlane/metadata/android/en-US/images/icon.png" /> Horloge – Clock for Android

[Français](#français) | [English](#english) | [Screenshots / Captures d’écran](#screenshots--captures-décran)

<div align="center">

[![Latest release](https://img.shields.io/github/v/release/bywilfried/Horloge-Android?label=Latest%20release)](https://github.com/bywilfried/Horloge-Android/releases/latest)
[![Download APK](https://img.shields.io/badge/Download-APK-blue)](https://github.com/bywilfried/Horloge-Android/releases/latest)
![Android 7.0+ (API 24)](https://img.shields.io/badge/Android-7.0%2B-3ddc84)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue)](LICENSE)

[![Add to Obtainium](https://img.shields.io/badge/Obtainium-Add%20app-3949ab)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/bywilfried/Horloge-Android)
[![Add F-Droid / Neo Store repository](https://img.shields.io/badge/F--Droid%20%2F%20Neo%20Store-Add%20repository-287b45)](https://fdroid.link/#https://bywilfried-fdroid.netlify.app/fdroid/repo?fingerprint=45856715E3E255BF1C2347FD9AE9C6E660208785635F514634787F944B843C1F)

[Explore the source](https://github.com/bywilfried/Horloge-Android/tree/main) · [Releases](https://github.com/bywilfried/Horloge-Android/releases) · [Report an issue](https://github.com/bywilfried/Horloge-Android/issues) · [☕ Support development](https://buymeacoffee.com/bywilfried)

[Verify APK](#apk-signature-verification) · [Privacy policy](PRIVACY.md) · [Other apps](https://apps.bywilfried.fr)

</div>

## Français

Horloge est une application Android de réveil et d'horloge personnalisable, basée sur le projet open source [Clock de BlackyHawky](https://github.com/BlackyHawky/Clock), lui-même issu d'AOSP Clock.

Ce fork indépendant ajoute des réveils avec Spotify (intégration expérimentale), des flux audio Internet et des webradios, ainsi que des mécanismes de secours audio. Les alarmes classiques restent utilisables sans Spotify, sans compte Spotify et sans Internet.

### Versions et installation

- **[GitHub Actions](https://github.com/bywilfried/Horloge-Android/actions)** : retrouver les APK des builds DEV et RELEASE dans les artefacts des exécutions réussies, tant qu'ils sont disponibles. Une connexion à GitHub peut être nécessaire. Ces artefacts ne sont pas des releases.

Les distributions F-Droid et IzzyOnDroid du projet d'origine ne distribuent pas ce fork.

La compatibilité de Spotify dépend également de l'application Spotify installée.

| Variante | Identifiant Android | Usage |
| --- | --- | --- |
| RELEASE | `com.bywilfried.clock` | Version destinée à la diffusion |
| DEV | `com.bywilfried.clock.dev` | Tests et diagnostics, fonctionnalités en développement |

Les deux variantes peuvent être installées côte à côte. Pour mettre à jour une variante, utiliser un APK portant le même identifiant et signé avec la même clé. Les données de l'application d'origine ne sont pas automatiquement transférées.

### Fonctionnalités

- Réveils : dates précises, répétition, sonneries personnalisées ou aléatoires, volume et méthodes de report ou d'arrêt (boutons, gestes, calculs).
- Personnalisation : thèmes clair, sombre ou AMOLED, couleurs dynamiques, horloges analogiques et numériques, widgets et économiseur d'écran.
- Horloge mondiale, minuteur et chronomètre.
- Minuteurs sur mobile : quatre modes d’affichage (normal, compact, grille et grille compacte à deux colonnes en mode portrait), avec cartes de hauteur stable en modes compacts, modification directe de la durée au toucher et réorganisation par glisser-déposer en mode de tri manuel.
- Suppression des réveils et minuteurs par glisser-déposer vers la corbeille (confirmation requise) ; restauration des notifications des minuteurs et du chronomètre après une mise à jour.
- Tuiles de paramètres rapides, sauvegarde et restauration des réglages, réveils, minuteurs et fichiers de sonneries personnalisées.
- Gestion centralisée des autorisations nécessaires aux réveils.
- Spotify : playlists, albums ou chansons par réveil, lecture aléatoire des playlists et albums, répétition d’une chanson, sonnerie locale de secours, options de poursuite de la musique et de volume après l'arrêt de l'alarme.
- Flux audio Internet et webradios via URL HTTPS directe, avec vérification du signal, sonnerie locale de secours et possibilité de continuer l’écoute après le réveil.
- Sécurité audio à plusieurs niveaux pour les réveils : sonnerie locale, son embarqué et tonalité synthétisée en dernier recours.
- Rapport de diagnostic après utilisation d'une sonnerie de secours, icône de la source réellement jouée sur l'écran de réveil et export des journaux techniques.
- Interface de sélection de la source audio avec pages dédiées Spotify et webradio, adaptée au thème actif, aux couleurs d'accentuation et aux options d'arrière-plan.

### Sauvegarde et restauration

Le ZIP de sauvegarde contient les réglages, les réveils et leurs liens Spotify (playlist, album ou chanson) et flux Internet, actifs ou mémorisés (y compris les options de poursuite de l’écoute), les minuteurs (restaurés à zéro), les polices et images personnalisées, les fichiers de sonneries personnalisées accessibles et le Client ID Spotify. Les anciennes sauvegardes restent lisibles dans cette version. Les liens vers un album ou une chanson nécessitent une version qui prend en charge ces formats. Les autorisations Android et la validation de la connexion Spotify doivent être configurées à nouveau sur le nouvel appareil. Le ZIP n'est pas chiffré : conserver ce fichier personnel en lieu sûr (certaines URL de flux peuvent contenir des jetons d'accès). Si une sonnerie personnalisée n'est plus accessible, il faut la réparer ou la retirer avant de créer une sauvegarde complète. Les sons système peuvent être remplacés par un son disponible sur le téléphone de destination. L'import continue si un fichier audio ou une image manque : une sonnerie de remplacement est utilisée si nécessaire et le rapport final liste les éléments concernés. En cas d'erreur fatale pendant l'import, l'application tente de rétablir les données locales précédentes à partir d'un instantané temporaire. Ce mécanisme ne protège pas contre un arrêt brutal du processus.

### Configurer Spotify

Spotify est facultatif. Horloge utilise le [SDK Spotify App Remote](https://developer.spotify.com/documentation/android) pour piloter l'application Spotify installée sur le téléphone. Elle ne diffuse pas elle-même les morceaux.

#### Obtenir son propre Client ID

1. Installer Spotify sur le téléphone, ouvrir l'application et se connecter à son compte. Prévoir un compte Premium pour l'utilisation de cette intégration ; l'accès est soumis aux conditions et limitations de Spotify.
2. Dans Horloge, ouvrir **Paramètres → Spotify**. Repérer le nom du package Android, l'empreinte SHA-1 et l'URI de redirection affichés.
3. Se connecter au [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) avec son compte Spotify, puis choisir **Create app**.
4. Choisir un nom et une description pour son application (par exemple « Horloge personnelle »), renseigner l'URI de redirection indiquée par Horloge, sélectionner **Android** si le choix du SDK est proposé et accepter les conditions de Spotify.
5. Ouvrir les paramètres de l'application créée dans le Dashboard. Dans la section des packages Android, ajouter le nom du package et l'empreinte SHA-1 affichés dans Horloge, puis enregistrer. Si Spotify impose une liste d'utilisateurs autorisés, y ajouter le compte utilisé sur le téléphone.
6. Copier le **Client ID** de cette application (32 caractères hexadécimaux), puis le coller dans les paramètres Spotify de Horloge.
7. Appuyer sur le bouton de connexion à Spotify et accepter l'autorisation demandée. Vérifier que la connexion a bien été validée.

| Variante | URI de redirection |
| --- | --- |
| RELEASE | `com.bywilfried.clock://spotify-callback` |
| DEV | `com.bywilfried.clock.dev://spotify-callback` |

Toujours utiliser les valeurs de l'application installée, en particulier le SHA-1 de sa signature réelle. Pour utiliser les deux variantes, enregistrer les deux packages, leurs empreintes respectives et leurs URI.

Aucun Client ID personnel n'est fourni dans cette documentation. Aucun **Client Secret** n'est nécessaire dans Horloge : ne pas le saisir ni le publier.

Documentation officielle : [configuration du SDK Android](https://developer.spotify.com/documentation/android/tutorials/getting-started) · [empreintes Android](https://developer.spotify.com/documentation/android/tutorials/application-fingerprints).

#### Utiliser Spotify pour un réveil

1. Dans Spotify, partager une playlist, un album ou une chanson et copier son lien direct (`https://open.spotify.com/playlist/…`, `/album/…` ou `/track/…`). Les URI `spotify:playlist:…`, `spotify:album:…` et `spotify:track:…` sont également acceptées.
2. Dans Horloge, modifier la sonnerie du réveil, choisir Spotify et ouvrir **Paramètres Spotify · Lien et lecture** pour renseigner le lien Spotify.
3. Configurer la lecture aléatoire pour une playlist ou un album si souhaité. Pour une chanson, cette option est désactivée : le titre redémarre du début et se répète pendant le réveil. Choisir le comportement après l'arrêt (arrêter Spotify, demander ou continuer l'écoute) et, si souhaité, conserver le volume atteint. Enregistrer et choisir une sonnerie locale de secours dans la liste.
4. Tester un réveil quelques minutes à l'avance, téléphone verrouillé, avec le volume et les périphériques audio habituels.

La page de gestion des autorisations donne également accès à la configuration et indique si une connexion Spotify a déjà été validée. Ce statut ne garantit pas que Spotify sera joignable au déclenchement du réveil.

> [!IMPORTANT]
**Sécurité du routage audio :** lorsque la lecture audio avancée est activée et que le réveil est réglé pour sonner sur le haut-parleur du téléphone (routage automatique vers les appareils externes désactivé), Horloge vérifie la présence d'une sortie audio externe (Bluetooth, casque filaire/jack ou USB compatible). Si une telle sortie est détectée avant ou pendant la lecture Spotify, Horloge abandonne la lecture Spotify au profit de la sonnerie locale de secours, afin de privilégier le haut-parleur du téléphone. Cette précaution évite de dépendre d'un casque ou d'une enceinte externe pour entendre le réveil.

> Spotify est une fonctionnalité expérimentale. Le démarrage de la lecture dépend notamment de Spotify, de la connexion, de l'état du téléphone, des restrictions Android et du routage audio. Horloge prévoit une sonnerie locale de secours lorsque la lecture Spotify échoue. Certaines configurations audio peuvent privilégier directement cette sonnerie. Vérifier son fonctionnement avant de compter sur un réveil important, et prévoir un réveil indépendant si nécessaire.

### Flux audio Internet et webradio

Dans la sonnerie d'un réveil, choisir **Flux audio Internet / webradio**, ouvrir **Paramètres du flux audio**, puis saisir une adresse HTTPS directe vers un fichier ou un flux audio (par exemple MP3, AAC, OGG, ou HLS avec une URL `.m3u8`). Les pages web (YouTube, pages de stations), les liens HTTP non chiffrés et les fichiers de listes de stations M3U/PLS ne sont pas pris en charge. Aucun compte ni application tierce n'est nécessaire.

- Sélectionner également une sonnerie locale de secours dans la liste. La lecture automatique de cette liste sert uniquement à écouter les sons locaux avant de les choisir. Les liens Internet et Spotify restent mémorisés indépendamment, même lorsque la source choisie est locale.
- Le lecteur surveille la progression de la sortie audio, le signal PCM décodé (seuil RMS approximatif de −60 dBFS), le volume et les périphériques audio, sans microphone. Les fichiers audio sont joués en boucle ; les webradios restent en direct.
- La sonnerie locale prend définitivement le relais en cas d'erreur, après 15 secondes sans démarrage audible, après 5 secondes de blocage ou après 10 secondes de silence prolongé. Une modification ou incompatibilité du routage audio entraîne également le secours. Si la sortie externe est indisponible ou muette, le secours privilégie le haut-parleur. Le démarrage avant le premier déverrouillage utilise directement la sonnerie locale.
- Le flux respecte le routage automatique lorsqu'il est activé dans la lecture avancée ; sinon, un périphérique externe connecté déclenche le secours pour privilégier le haut-parleur du téléphone. Le volume progressif reste disponible.
- Pour chaque réveil, choisir **Toujours arrêter la lecture**, **Demander à chaque fois** ou **Toujours continuer l'écoute** après l'arrêt du réveil. L'option de conservation du volume atteint applique approximativement le volume du réveil au canal multimédia ; sinon, le volume multimédia précédent est utilisé.
- Tant que le lecteur Internet est actif (même en cours de chargement), l'écoute peut continuer en arrière-plan avec une notification multimédia permettant de l'arrêter. Après l'arrêt du réveil, le routage audio normal d'Android reprend et aucun secours ne se déclenche si le flux échoue. Un nouveau réveil interrompt la lecture. Le report, le silence automatique et le balayage de la notification ne prolongent pas la lecture ; le choix interactif est disponible sur l'écran de réveil et lors de son aperçu avec simulation audio.
- La détection du signal numérique ne peut pas garantir que le haut-parleur émet physiquement du son. Tester la configuration sur son propre appareil, écran verrouillé, avant de compter sur un réveil important.

### Sonnerie de secours ultime

Pour tout réveil sonore, Horloge surveille également le lecteur local. En cas d'erreur ou après environ 8 secondes sans progression, elle utilise la sonnerie OGG embarquée dans l'APK, sans dépendre d'un fichier utilisateur, de Spotify ou d'Internet. Si cette lecture échoue à son tour, une tonalité Android est générée et répétée jusqu'à l'arrêt ou au report du réveil. Les secours ultimes utilisent le canal de volume des alarmes, sans crescendo ; si ce volume est à zéro, il est temporairement réglé à environ la moitié du maximum, puis le volume et l'état muet sont restaurés à l'arrêt. La sonnerie embarquée privilégie le haut-parleur à partir d'Android 9 lorsque le système le permet ; le routage de la tonalité finale reste géré par Android.

Les réveils volontairement silencieux ne sont pas concernés. La surveillance locale vérifie les erreurs et la progression de la lecture, pas le contenu sonore d'un fichier silencieux ni le son réellement émis. Aucune protection logicielle ne garantit le réveil si Android, le matériel audio ou le téléphone est hors service.

Lorsqu’une sonnerie de remplacement a été nécessaire, une notification silencieuse s’affiche à la fin de la sonnerie. Touchez-la pour consulter la cause détectée, les différentes étapes de secours (y compris les échecs du son local ou intégré) et les vérifications proposées. Ce rapport est également disponible après l’arrêt ou le report explicite d’un aperçu avec simulation audio. L’autorisation de notification est nécessaire ; les détails techniques restent dans les journaux de diagnostic.

### Autorisations et dépannage

- Vérifier les autorisations dans **Paramètres → Gestion des autorisations** : alarmes exactes, notifications, affichage plein écran et restrictions de batterie, selon la version d'Android.
- Sur certains appareils (MIUI, HyperOS, ZTE…), autoriser le fonctionnement en arrière-plan et le démarrage automatique si nécessaire.
- Après un redémarrage, certaines fonctions peuvent attendre le premier déverrouillage. La prise en charge du Direct Boot et des alarmes téléphone éteint dépend du matériel et du système. Ne pas supposer que Spotify fonctionne avant le déverrouillage ou sans réseau.
- En cas d'échec Spotify, vérifier le Client ID, le package, le SHA-1, l'URI de redirection et le compte Spotify, puis relancer la connexion dans Horloge.

#### Le réveil sonne mais la fenêtre ne s'affiche pas (écran éteint)

Sur certains appareils Android, le réveil peut sonner normalement sans allumer l'écran ni afficher les commandes d'arrêt et de report, notamment lorsque la catégorie de notifications des alarmes est configurée en mode silencieux ou sans affichage contextuel. Cela peut arriver avec une sonnerie classique comme avec Spotify.

Si cela se produit, vérifier la catégorie de notifications des alarmes et minuteurs :

1. Ouvrir les **Paramètres Android → Applications → Horloge** (ou **Clock DEV** si la variante DEV est installée) **→ Notifications → Catégories de notification**.
2. Ouvrir la catégorie correspondant aux **alarmes et minuteurs en cours**.
3. Vérifier que les notifications sont autorisées et sélectionner **Alerte**, et non **Silencieux**.
4. Si l'option existe, activer explicitement **Affichage sous forme de pop-up** (ou son équivalent). Sur One UI, repasser de Silencieux à Alerte peut laisser cette option désactivée.
5. Pour ne pas ajouter de son de notification à la sonnerie du réveil, choisir **Aucun** dans le réglage du son si disponible, plutôt que de passer la catégorie en mode Silencieux.
6. Sur les versions d'Android qui le proposent, vérifier également l'autorisation de notifications plein écran dans Horloge.
7. Programmer un réveil de test, verrouiller le téléphone et éteindre l'écran pour vérifier que la fenêtre s'affiche.

Ce contournement a fonctionné sur plusieurs téléphones Samsung, dont un Galaxy S20 sous Android 13 d'après les derniers essais. Il peut également s'appliquer à d'autres appareils Android. Les intitulés et chemins peuvent varier selon le constructeur et la version du système. Si le problème persiste, exporter les journaux après un essai et joindre le ZIP à un signalement.

Un problème similaire est documenté dans l'[issue #491 du projet d'origine](https://github.com/BlackyHawky/Clock/issues/491).

#### Exporter les journaux

Dans **À propos**, utiliser l'icône de diagnostic (insecte) pour exporter le fichier ZIP. Sur une version RELEASE, toucher cinq fois le numéro de version pour accéder au mode de diagnostic ; reproduire ensuite le problème avant l'export. Le ZIP peut contenir les événements Spotify.

Indiquer la version et le numéro de build (pour DEV), le modèle du téléphone, la version Android, l'heure du réveil et le comportement observé. Vérifier le contenu du ZIP et retirer les données personnelles avant de le joindre à un ticket public.

### Contribuer

Consulter le [guide de contribution](CONTRIBUTING.md). Pour les modifications liées à Spotify, la branche de développement est [dev/next-version](https://github.com/bywilfried/Horloge-Android/tree/dev/next-version).

---

## English

Horloge is a customizable Android alarm clock based on the open-source [Clock by BlackyHawky](https://github.com/BlackyHawky/Clock), itself derived from AOSP Clock.

This independent fork adds experimental Spotify alarms, Internet audio and web radio, and multi-stage audio fallback safeguards. Conventional alarms remain usable without Spotify, a Spotify account or Internet access.

### Builds and installation

- [GitHub Actions](https://github.com/bywilfried/Horloge-Android/actions): download available APK artifacts from successful DEV or RELEASE workflow runs. GitHub sign-in may be necessary. These artifacts are not releases.

The upstream F-Droid and IzzyOnDroid listings do not distribute this fork.

Spotify compatibility also depends on the installed Spotify app.

| Variant | Android application ID | Purpose |
| --- | --- | --- |
| RELEASE | `com.bywilfried.clock` | Distribution build |
| DEV | `com.bywilfried.clock.dev` | Development, testing and diagnostics |

Both variants can coexist. Updating requires the same application ID and signing key. Data from the upstream app is not automatically transferred.

### Features

- Advanced alarms, custom and random ringtones, alarm volume, flexible snooze and dismissal options.
- Light, dark and AMOLED themes, dynamic colors, digital and analog clocks, widgets and screensaver.
- World clock, timer, stopwatch, quick settings tiles and backup/restore of settings, alarms, timers and custom ringtone files.
- Timers on phones: four display modes (normal, compact, grid and compact grid with two columns in portrait orientation), with stable compact card heights, tap-to-edit duration and drag-and-drop reordering when manual sorting is enabled.
- Drag alarms and timers onto a trash target to delete them with confirmation; timer and stopwatch notifications are restored after app updates.
- Centralized permission management.
- Spotify playlists, albums or tracks per alarm, shuffle for playlists and albums, track repeat, local fallback ringtone and options for continued playback and volume after dismissal.
- Internet audio and web radio via direct HTTPS URLs, with signal checks, a local fallback ringtone and optional continued listening after dismissal.
- Multi-stage alarm audio safeguards: local ringtone, bundled sound and synthesized tone as a last resort.
- Post-alarm fallback reports, an icon showing the actual sound source on the ringing screen, and exportable diagnostic logs.
- Contextual audio source picker and dedicated Spotify and web radio settings pages that follow the active theme, accent colors and card background preferences.

### Backup and restore

The backup ZIP includes settings, alarms and their Spotify links (playlist, album or track) and Internet streams, whether active or remembered (including continued-listening options), timers (restored to their reset state), custom fonts and images, readable custom ringtone files and the Spotify Client ID. Older backups remain readable in this version. Album and track links require a version that supports these formats. Android permissions and Spotify connection validation must be configured again on the destination device. The ZIP is not encrypted: keep this personal file somewhere safe (some stream URLs can contain access tokens). If a custom ringtone is no longer accessible, fix or remove it before making a complete backup. System ringtones may be replaced by an available sound on the destination phone. If audio or a picture is missing, the import continues, uses a fallback ringtone when needed, and lists affected items in a final report. If a fatal import error occurs, the app attempts to restore the previous local data from a temporary snapshot. This does not protect against abrupt process termination.

### Spotify setup

Spotify is optional. Horloge uses the [Spotify App Remote SDK](https://developer.spotify.com/documentation/android) to control the installed Spotify app, rather than streaming music itself.

#### Get your own Client ID

1. Install Spotify, open it and sign in. Plan to use a Premium account; access is subject to Spotify's requirements and limitations.
2. In Horloge, open **Settings → Spotify** and locate the Android package name, SHA-1 fingerprint and redirect URI.
3. Sign into the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard), then choose **Create app**.
4. Choose an app name and description (for example, “Personal alarm clock”), enter the redirect URI shown in Horloge, select **Android** if the SDK selection is shown, and accept Spotify's terms.
5. In your new app's Dashboard settings, register the Android package and SHA-1 fingerprint displayed in Horloge. Save the settings. Add the account used on your phone to the allowed-users list if required by Spotify.
6. Copy your app's **Client ID** (32 hexadecimal characters) and enter it in Horloge's Spotify settings.
7. Use the Spotify connection button, accept the authorization request and verify that the connection was validated.

| Variant | Redirect URI |
| --- | --- |
| RELEASE | `com.bywilfried.clock://spotify-callback` |
| DEV | `com.bywilfried.clock.dev://spotify-callback` |

Use the values displayed by the installed app, especially the fingerprint of its actual signing certificate. To use both variants, register both packages, their respective fingerprints and both redirect URIs.

No personal Client ID is provided here. Horloge does not require a **Client Secret**; never enter or publish it.

Official documentation: [Android SDK setup](https://developer.spotify.com/documentation/android/tutorials/getting-started) · [Android fingerprints](https://developer.spotify.com/documentation/android/tutorials/application-fingerprints).

#### Set a Spotify alarm

1. Copy a playlist, album or track's direct share link in Spotify (`https://open.spotify.com/playlist/…`, `/album/…` or `/track/…`). Spotify URIs (`spotify:playlist:…`, `spotify:album:…`, `spotify:track:…`) are also accepted.
2. Edit an alarm's ringtone in Horloge, select Spotify and open **Spotify settings · Link and playback** to enter the Spotify link.
3. Set shuffle for playlists or albums if desired. For a single track, shuffle is disabled: the track starts from the beginning and repeats during the alarm. Choose whether to stop Spotify, ask each time or continue listening after dismissal, and optionally keep the reached volume. Save and choose a local fallback ringtone from the list.
4. Test an alarm a few minutes ahead with your phone locked, using your usual volume and audio devices.

The permissions management page also provides access to Spotify setup and shows whether a connection was previously validated. It does not guarantee that Spotify is currently reachable.

> [!IMPORTANT]
**Audio routing safeguard:** when advanced audio playback is enabled and the alarm is configured to ring through the phone speaker (automatic routing to external devices disabled), Horloge checks for connected external audio outputs (Bluetooth, wired headphones/headset or compatible USB audio). If one is detected before or during Spotify playback, Horloge abandons Spotify playback and switches to the local fallback ringtone to prioritize the phone speaker. This safeguard avoids relying on headphones or an external speaker to hear the alarm.

> Spotify support is experimental. Playback depends on Spotify, connectivity, phone state, Android restrictions and audio routing. Horloge is designed to use a local fallback ringtone if Spotify playback fails; some audio configurations may use the fallback immediately. Test it before relying on an important alarm and use an independent backup alarm when necessary.

### Internet audio and web radio

In an alarm's ringtone picker, select **Internet audio / radio**, open **Internet audio settings** and enter a direct HTTPS audio file or stream URL (for example MP3, AAC, OGG, or HLS with an `.m3u8` URL). Web pages (YouTube or station websites), unencrypted HTTP links and M3U/PLS station directory files are not supported. No account or third-party application is required.

- Also select a local fallback ringtone from the list. Automatic preview only applies to local ringtones. Internet and Spotify links are remembered separately, even when a local sound is selected.
- The player monitors audio output progression, decoded PCM signal (approximately −60 dBFS RMS threshold), volume and audio devices, without the microphone. Audio files are repeated; live radio stays live.
- The local fallback permanently takes over on an error, after 15 seconds without audible startup, 5 seconds of stalled playback or 10 seconds of prolonged silence. A routing change or conflict also triggers fallback. If the external output is unavailable or muted, the fallback prioritizes the speaker. Before the first unlock, the local ringtone is used directly.
- The stream uses automatic routing when enabled in advanced audio playback; otherwise a connected external device triggers the fallback to prioritize the phone speaker. Crescendo remains available.
- For each alarm, choose **Always stop playback**, **Ask every time** or **Always continue listening** after dismissal. Keeping the reached volume maps the approximate alarm loudness to the media volume; otherwise the previous media volume is used.
- While the Internet player is still active (including while buffering), listening can continue in the background with a media notification to stop it. Normal Android audio routing resumes and a stream failure no longer triggers an alarm fallback. A new alarm interrupts playback. Snoozing, automatic timeout and swiping away the notification do not continue playback; the interactive choice is available on the alarm screen and its audio-enabled preview.
- Digital signal detection cannot prove that the speaker physically emits sound. Test on your own locked device before relying on an important alarm.

### Ultimate fallback ringtone

For every audible alarm, Horloge also monitors the local player. On a playback error or after approximately 8 seconds with no progress, it switches to an OGG ringtone bundled in the APK, independent of user files, Spotify and Internet access. If that playback also fails, an Android-generated tone repeats until the alarm is dismissed or snoozed. The final fallbacks use the alarm volume stream without crescendo; if the volume is zero, it is temporarily raised to about half the maximum, and the previous volume and mute state are restored when the alarm stops. The bundled ringtone prefers the phone speaker on Android 9 and later when supported; the final tone's routing is managed by Android.

Intentionally silent alarms are unaffected. Local monitoring checks playback errors and progression, not whether a file contains silence or whether sound physically reaches the listener. No software safeguard can guarantee an alarm if Android, the audio hardware or the phone itself is unavailable.

A notification is posted when a ringing attempt ends if a backup sound was required. Tap it to read the detected cause, the sequence of replacement sounds (including failures of the local or bundled sound), and troubleshooting suggestions. The report is also available after explicitly stopping or snoozing an audio preview. It is silent and requires notification permission; technical details remain in the diagnostic logs.

### Permissions and troubleshooting

- Check exact alarms, notifications, full-screen alerts and battery restrictions in Horloge's permission management page, as applicable to your Android version.
- On devices with aggressive battery management, including MIUI, HyperOS and ZTE devices, allow background operation and auto-start if necessary.
- Some features may require the first unlock after a reboot. Direct Boot and powered-off alarms depend on the device and OS. Do not assume Spotify can work before unlocking or without connectivity.
- For Spotify connection failures, verify the Client ID, package, SHA-1, redirect URI and account, then retry the connection.

#### Alarm rings but the alarm screen does not appear (screen off)

On some Android devices, the alarm may ring normally without waking the screen or displaying the dismiss and snooze controls, particularly when the alarm notification category is set to Silent or pop-up notifications are disabled. This can occur with either a conventional ringtone or Spotify.

If this happens, check the firing alarms and timers notification category:

1. Open **Android Settings → Apps → Horloge** (or **Clock DEV** if using the DEV variant) **→ Notifications → Notification categories**.
2. Open the category for **firing alarms and timers**.
3. Ensure notifications are enabled and select **Alert**, not **Silent**.
4. If available, explicitly enable **Show as pop-up** (or the equivalent setting). On One UI, switching from Silent back to Alert may leave this option disabled.
5. To avoid a notification sound in addition to the alarm ringtone, select **None** as the notification sound if available, rather than setting the category to Silent.
6. On Android versions that offer it, also check the full-screen notification permission in Horloge.
7. Set a test alarm, lock the phone and turn off the screen to verify that the alarm screen appears.

This workaround has worked on multiple Samsung phones, including a Galaxy S20 running Android 13 according to the latest tests. It may also apply to other Android devices. Setting names and paths may vary by manufacturer and OS version. If the problem persists, export the diagnostic logs after reproducing it and attach the ZIP to an issue.

A similar problem is described in [upstream issue #491](https://github.com/BlackyHawky/Clock/issues/491).

#### Export logs

In **About**, use the bug icon to export a diagnostic ZIP. On RELEASE builds, tap the version number five times to access diagnostics, then reproduce the issue before exporting. The ZIP can include Spotify events.

Include the app version and build number (for DEV), phone model, Android version, affected alarm time and observed behavior. Review logs and remove personal information before attaching them to a public issue.

### Contributing

See the [contribution guide](CONTRIBUTING.md). Spotify development takes place on [dev/next-version](https://github.com/bywilfried/Horloge-Android/tree/dev/next-version).

---

## Screenshots / Captures d’écran

Screenshots of this fork, followed by two original Clock widget previews retained to illustrate the inherited widgets.

Captures de ce fork, suivies de deux aperçus des widgets d’origine de Clock, conservés pour illustrer les widgets hérités.

<details>
<summary><b>Screenshots / Captures d’écran</b></summary>
<br>
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/01-alarmes.png" alt="Alarmes / Alarms" width="200" />
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/02-horloge.png" alt="Horloge / Clock" width="200" />
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/03-minuteurs.png" alt="Minuteurs / Timers" width="200" />
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/04-chronometre.png" alt="Chronomètre / Stopwatch" width="200" />
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/05-icones.png" alt="Icônes de l’application / App icons" width="200" />
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/06-widgets.jpg" alt="Widgets (original Clock)" width="200" />
 <img src="fdroid/metadata/android/en-US/images/phoneScreenshots/07-widgets.jpg" alt="Widgets (original Clock)" width="200" />
</details>

## APK signature verification

**Official release package:** `com.bywilfried.clock`

**SHA-256 signing certificate fingerprint:**

```text
CB:D0:15:A5:33:52:E1:C7:C3:D7:D0:D1:13:C4:88:ED:E8:7A:93:85:0B:E2:EE:60:C9:42:27:1E:D3:32:A6:EF
```

With the Android SDK Build Tools installed, check the signature of your downloaded APK (replace the example filename with its actual local filename):

```bash
apksigner verify --verbose --print-certs "app.apk"
```

Verify that the command succeeds and that the SHA-256 certificate digest matches the expected value above. The signing certificate fingerprint remains the same while the same signing key is used; the SHA-256 checksum of the APK file itself generally changes with each build. This fingerprint is for the official release package, not the F-Droid repository signing certificate. Debug builds may have different signing keys.

Reference: [Release build v1.3.0](https://github.com/bywilfried/Horloge-Android/actions/runs/52416353733).

**Français :** vérifiez la signature de l'APK téléchargé avec la commande ci-dessus (en remplaçant le nom du fichier). Le résultat doit être valide et l'empreinte SHA-256 du certificat doit correspondre à la valeur indiquée. Elle reste identique tant que la même clé de signature est utilisée, contrairement à la somme SHA-256 du fichier APK, qui change généralement à chaque compilation. Il s'agit du certificat de la version RELEASE, et non de la signature du dépôt F-Droid.

## License / Licence

Horloge is distributed under the [GNU General Public License v3.0](LICENSE). The original AOSP code is covered by the [Apache License 2.0](LICENSE-Apache-2.0). The Spotify SDK is subject to its own terms; see [Spotify for Developers](https://developer.spotify.com/documentation/android).

Horloge est distribuée sous [licence GNU GPL v3.0](LICENSE). Le code AOSP d'origine est couvert par la [licence Apache 2.0](LICENSE-Apache-2.0). Le SDK Spotify est soumis à ses propres conditions.

## Credits / Remerciements

- [by Wilfried](https://github.com/bywilfried) — fork maintainer / mainteneur du fork.
- [BlackyHawky/Clock](https://github.com/BlackyHawky/Clock) and its [contributors](https://github.com/BlackyHawky/Clock/graphs/contributors) — upstream project / projet d'origine.
- AOSP Clock, [LineageOS DeskClock](https://github.com/LineageOS/android_packages_apps_DeskClock) and [crDroid](https://github.com/crdroidandroid/android_packages_apps_DeskClock) — code and inspiration.
- App icon adapted by BlackyHawky from LineageOS DeskClock.
- Original translations from the community via [Weblate](https://translate.codeberg.org/projects/clock/).
- [Spotify Android SDK](https://github.com/spotify/android-sdk) — App Remote integration.

Horloge is an independent fork, not an official Spotify application. / Horloge est un fork indépendant, non affilié à Spotify.
