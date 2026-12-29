# Horloge / Clock for Android — Privacy policy / Politique de confidentialité

This notice describes the Android fork maintained by by Wilfried, based on the reviewed source and documented features. It is not a privacy statement for Spotify or other external services.

## English

### Data used by the app

- Alarm and timer settings, alarm labels, world-clock choices, appearance preferences, selected sounds and custom audio/image/font files are managed on the device.
- The app uses Android permissions and capabilities to schedule alarms, show notifications and alarm screens, wake the device and play audio. Features such as vibration and flashlight may use the corresponding device capabilities.
- Conventional local alarms do not require a Spotify account or Internet access.

### Optional online features

- Spotify integration uses Spotify App Remote to control the installed Spotify application. The user supplies a Spotify Client ID and authorizes the connection. The app stores the Client ID and connection-validation status locally; Spotify handles its own account and playback data. Spotify's [privacy policy](https://www.spotify.com/legal/privacy-policy/) applies to its services.
- Internet audio and web radio connect to the HTTPS stream URL selected by the user. The stream provider may receive the IP address and normal connection/request metadata. URLs may contain private access tokens; avoid sharing them.
- Third-party integrations and their traffic depend on the selected service, installed applications and device configuration.

### Backups and diagnostic information

- The user can export a ZIP backup containing settings, alarms and timers, saved Spotify and stream links, the Client ID, and accessible custom media. The ZIP is not encrypted. Store it securely, and delete copies when no longer needed.
- Android system backup is disabled in the reviewed app manifest. Manual exports are separate from that mechanism.
- Diagnostic logs may contain technical events, alarm timings, device or application details and information about audio integrations. A diagnostic ZIP can be exported by the user for troubleshooting. Review and remove personal information before sending or publishing it.

### Your controls and contact

Manage Android permissions in system settings or in Horloge, remove optional connections or saved links, and use the app's settings to remove alarms and other stored items. Clearing app storage removes its local data; exported files and information held by third-party services must be managed separately.

For questions or reports, use [GitHub Issues](https://github.com/bywilfried/Horloge-Android/issues). Do not post personal data, access tokens or unreviewed logs publicly.

## Français

### Données utilisées

- Les réglages des réveils et minuteurs, libellés, horloges mondiales, préférences d'apparence, sons et fichiers personnalisés sont gérés sur l'appareil.
- Les autorisations Android servent notamment à programmer les réveils, afficher les notifications et l'écran de réveil, réveiller le téléphone et diffuser le son. Certaines options utilisent aussi la vibration ou le flash.
- Les réveils locaux classiques ne nécessitent ni Internet ni compte Spotify.

### Fonctionnalités en ligne facultatives

- Spotify App Remote pilote l'application Spotify installée. L'utilisateur fournit un Client ID et autorise la connexion. Le Client ID et l'état de validation sont stockés localement. Spotify gère ses propres données de compte et de lecture, selon sa [politique de confidentialité](https://www.spotify.com/legal/privacy-policy/).
- Les flux audio Internet et webradios se connectent à l'URL HTTPS sélectionnée. Le fournisseur peut recevoir l'adresse IP et les métadonnées de connexion usuelles. Certaines URL contiennent des jetons d'accès privés : ne les partagez pas.
- Les traitements des services tiers dépendent du fournisseur, des applications installées et de la configuration de l'appareil.

### Sauvegardes et diagnostics

- Le ZIP exporté par l'utilisateur peut contenir réglages, réveils, minuteurs, liens Spotify et flux mémorisés, Client ID et fichiers multimédias personnalisés accessibles. Il n'est pas chiffré : conservez-le en lieu sûr et supprimez les copies inutiles.
- La sauvegarde système Android est désactivée dans le manifeste examiné. Les exports manuels sont indépendants.
- Les journaux peuvent contenir des événements techniques, horaires de réveils, informations sur l'appareil ou l'application et les intégrations audio. L'utilisateur peut exporter un ZIP de diagnostic. Vérifiez-le et retirez les données personnelles avant de le transmettre.

### Contrôles et contact

Gérez les autorisations dans Android ou Horloge, retirez les connexions et liens facultatifs, et supprimez les éléments stockés depuis l'application. L'effacement du stockage de l'application supprime ses données locales ; les exports et les données des services tiers doivent être gérés séparément.

Pour toute question : [GitHub Issues](https://github.com/bywilfried/Horloge-Android/issues). Ne publiez pas de données personnelles, jetons ou journaux non vérifiés.

This notice is based on source review; it is not an exhaustive device or network audit. / Cette notice repose sur une lecture du code ; elle ne constitue pas un audit exhaustif sur appareil ou du réseau.
