<div align="center">

<img src="docs/images/icon.png" width="96" alt="">

# Verrou

**Verrouille tes applis par un code, ton empreinte ou ton visage. Rien d'autre.**
Gratuit, open source, sans pub, sans traceur, sans accès à Internet.

[Télécharger l'APK](https://github.com/Zeldown/Verrou/releases/latest) · [Tuto d'installation illustré](https://zeldown.github.io/Verrou/install/) · [English](README.md)

<img src="docs/images/screens.png" alt="Écran de verrouillage, réglages, journal et notifications masquées">

</div>

## Pourquoi Verrou

Les verrous d'applis les plus installés affichent des pubs sur l'écran de verrouillage, revendent des données d'usage, et laissent quand même l'appli verrouillée s'afficher un instant avant le verrou. Verrou fait une seule chose, et il la fait bien.

- **Gratuit pour de bon.** Aucune pub, aucun abonnement, aucune fonction payante. Verrou n'a pas la permission Internet : rien ne peut quitter ton téléphone.
- **Le verrou arrive en premier.** Une appli protégée est couverte dès qu'elle s'ouvre : son contenu ne s'affiche jamais, même un instant. L'écran partagé, les fenêtres flottantes, l'image dans l'image et les bulles sont couverts aussi.
- **Ton code est vraiment protégé.** Il est haché avec Argon2id et une clé rangée dans la puce de sécurité du téléphone. L'empreinte et le visage sont liés à une clé cryptographique qu'Android invalide si une nouvelle empreinte ou un nouveau visage est ajouté.
- **Pas de porte dérobée.** Des délais croissants après plusieurs codes faux, comme Android, jusqu'à une heure entre deux essais ; une fois le délai passé, ton bon code marche toujours : personne ne peut te bloquer dehors pour de bon en se trompant exprès. Changer l'heure du téléphone ne les raccourcit pas. L'écran du code bloque les captures, l'enregistrement et les superpositions, et n'offre aucun lien, aucune pub, aucun raccourci pour sortir.
- **Impossible à couper en douce.** La protection renforcée, activée par défaut, demande ton code pour ouvrir les Paramètres, le désinstalleur et le Play Store : personne ne peut arrêter, effacer ou désinstaller Verrou sans lui. En option, Verrou peut aussi empêcher sa désinstallation, même depuis l'écran d'accueil. Si Verrou est quand même stoppé, il te prévient dès qu'il revient.
- **Code oublié ? Tu choisis comment revenir.** Une clé de secours à noter sur papier, deux questions de sécurité que tu écris toi-même, ton empreinte ou le code du téléphone : tu en choisis au moins un à l'installation. Les essais des questions de sécurité sont limités (10, puis 24 heures d'attente) ; la clé de secours ne l'est pas. Pas de compte, rien en ligne.
- **Honnête sur ses limites.** Verrou te dit ce qu'aucune appli sans root ne peut empêcher, le note dans son journal, et t'oriente vers l'Espace privé d'Android quand il te faut une isolation plus forte.

## Fonctionnalités

- Verrouiller n'importe quelle appli, avec une recherche rapide et les applis verrouillées en tête
- Reverrouiller en quittant l'appli, à l'extinction de l'écran, ou après 1 ou 5 minutes
- Masquer le contenu des notifications des applis verrouillées, activé dès qu'une appli est verrouillée
- Verrouiller une appli seulement sur des plages horaires, jour par jour
- Proposer de verrouiller chaque nouvelle appli installée
- Verrouiller l'écran des applis récentes, activé par défaut
- Protection renforcée : Paramètres, désinstalleur et Play Store demandent le code
- Tuile « Tout verrouiller » dans les réglages rapides
- Journal des codes faux, des nouvelles applis et des coupures de la protection, avec alerte
- Détection de secours qui prend le relais si l'accessibilité est coupée
- Pavé mélangé en option, français et anglais
- Thème système, clair ou sombre, aux couleurs du fond d'écran ou d'une des quatre palettes

## Installer

Le [tuto d'installation illustré](https://zeldown.github.io/Verrou/install/) montre chaque étape avec de vraies captures et une vidéo, en français et en anglais.

1. Télécharge `Verrou-x.y.z.apk` depuis la [dernière version](https://github.com/Zeldown/Verrou/releases/latest), ou ajoute ce dépôt à [Obtainium](https://github.com/ImranR98/Obtainium) pour recevoir les mises à jour automatiquement.
2. Ouvre le fichier et autorise l'installation.
3. Suis les étapes dans l'appli. Si Android grise le réglage d'accessibilité, Verrou te montre comment l'autoriser : ouvre les infos de Verrou, touche le menu en haut à droite, puis **Autoriser les paramètres restreints**.

Verrou demande Android 11 ou plus récent.

### Vérifier la signature

Chaque version est signée avec la même clé. L'empreinte SHA-256 de son certificat est :

```
28:A3:12:10:14:0B:D2:D8:72:E0:B4:CA:A7:34:60:13:CA:B1:98:18:07:3C:E5:61:8D:6C:A2:12:96:04:D8:9C
```

Tu peux la comparer avec [AppVerifier](https://github.com/soupslurpr/AppVerifier) ou `apksigner verify --print-certs Verrou-x.y.z.apk`.

## Autorisations

| Autorisation | Pourquoi |
|---|---|
| Accessibilité | Savoir quelle appli est à l'écran, pour afficher le verrou avant elle. Verrou lit seulement le nom de l'appli, jamais ce qu'elle affiche ni ce que tu tapes. |
| Affichage par-dessus | Couvrir l'appli pendant que le verrou s'ouvre. |
| Batterie sans restriction | Empêcher le téléphone de couper Verrou. |
| Accès à l'utilisation (facultatif) | Détection de secours quand l'accessibilité est coupée. |
| Accès aux notifications (facultatif) | Masquer le contenu des notifications des applis verrouillées. |
| Notifications | Alertes et propositions de verrouillage des nouvelles applis. |
| Administrateur de l'appareil (facultatif) | Bloquer la désinstallation de Verrou. Aucun autre pouvoir d'administrateur n'est utilisé. |

Pas d'Internet, pas de caméra, pas de localisation, pas de contacts.

## Limites

Aucune appli sans root ne peut empêcher quelqu'un qui connaît le code du téléphone de démarrer le téléphone en mode sans échec, où aucune appli tierce ne tourne, ou de le brancher à un ordinateur en mode débogage. Verrou te prévient quand le débogage USB est activé, et te signale au retour s'il a été stoppé. Ce que Verrou ne couvre pas non plus : les données d'une appli verrouillée montrées ailleurs (widgets de l'écran d'accueil, recherche du lanceur, sélecteur de photos, gestionnaire de fichiers), les notifications permanentes (musique, appels, navigation), le remplissage automatique, la tuile des réglages rapides ou le clavier d'une appli verrouillée utilisés dans les autres applis, les applis qui se cachent de l'accessibilité, comme certaines applis bancaires, si l'accès à l'utilisation n'est pas accordé, la lecture par un lecteur d'écran ou l'assistant de l'image dans l'image et des bulles que Verrou couvre, les actions faites sur une appli verrouillée sans l'ouvrir (commandes vocales de l'assistant, paiement sans contact), une appli installée exprès pour montrer une appli verrouillée à travers sa propre fenêtre transparente (en lecture seule), les premières secondes après le démarrage du téléphone, les écrans externes, et le son d'une appli qui joue déjà. Pour une isolation plus forte, utilise l'Espace privé d'Android 15.

Si tu désactives la protection renforcée, n'importe qui peut effacer les données de Verrou depuis les paramètres du téléphone (Paramètres, Applis, Verrou, Stockage, Effacer les données, après avoir désactivé Empêcher la désinstallation si l'option est activée) : tout est remis à zéro.

## Compiler

Prérequis : JDK 21 et le SDK Android (plateforme 37.1).

```
./gradlew assembleRelease
```

Tests unitaires : `./gradlew testDebugUnitTest`.

## Licence

[GPL-3.0](LICENSE). Toute copie redistribuée doit rester open source.
