<p align="center">
  <img src="iosApp/notED/Assets.xcassets/AppIcon.appiconset/AppIcon.png" alt="Icône notED" width="128" style="border-radius: 28px;" />
</p>

<h1 align="center">not<span style="color:#DC2626;">ED</span></h1>

<p align="center">
  <strong>Client EcoleDirecte clair, rapide et sans publicité</strong><br />
  Application native <strong>iPhone, iPad &amp; Mac</strong> (et prochainement <strong>Android</strong>), respectueuse de la vie privée et open source (MIT).
</p>

<p align="center">
  <img alt="Licence MIT" src="https://img.shields.io/badge/licence-MIT-blue.svg" />
  <img alt="Kotlin Multiplatform" src="https://img.shields.io/badge/KMP-Kotlin%20Multiplatform-7F52FF.svg" />
  <img alt="SwiftUI Liquid Glass" src="https://img.shields.io/badge/SwiftUI-Liquid%20Glass-red.svg" />
  <img alt="Zéro pub · Zéro tracking" src="https://img.shields.io/badge/pub%20%2F%20tracking-0-16A34A.svg" />
</p>

<p align="center">
  <a href="https://rrigaud.github.io/notED/"><strong>Site vitrine</strong></a> ·
  <a href="https://rrigaud.github.io/notED/privacy.html">Politique de confidentialité</a> ·
  <a href="https://rrigaud.github.io/notED/support.html">Support</a>
</p>

---

## Aperçu

<p align="center">
  <img src="docs/screenshots/frames/iphone-accueil-noted.png" alt="Accueil notED" width="185" />
  <img src="docs/screenshots/frames/iphone-notes-noted.png" alt="Notes — thème notED" width="185" />
  <img src="docs/screenshots/frames/iphone-notes-neonbleu.png" alt="Notes — thème Néon Bleu" width="185" />
  <img src="docs/screenshots/frames/iphone-notes-surligneur.png" alt="Notes — thème Surligneur" width="185" />
</p>

<p align="center">
  <img src="docs/screenshots/frames/iphone-graphiques-noted.png" alt="Graphiques et diagramme radar" width="185" />
  <img src="docs/screenshots/frames/iphone-devoirs-noted.png" alt="Devoirs et contrôles repérés" width="185" />
  <img src="docs/screenshots/frames/iphone-edt-noted.png" alt="Emploi du temps Semaines A / B" width="185" />
  <img src="docs/screenshots/frames/iphone-messages-noted.png" alt="Messagerie claire" width="185" />
</p>

<p align="center">
  <img src="docs/screenshots/frames/ipad-notes-noted.png" alt="notED sur iPad" width="320" />
  <img src="docs/screenshots/frames/mac-notes-sombre.png" alt="notED sur Mac" width="460" />
</p>

---

## Confidentialité & Transparence

Le code source de **notED** est public sous licence **MIT** afin que n'importe quel élève, parent ou enseignant puisse vérifier son fonctionnement :

- **Aucun serveur tiers** : l'application communique directement en HTTPS avec l'API d'EcoleDirecte (`api.ecoledirecte.com/v3`).
- **Identifiants chiffrés en local** : identifiant, mot de passe et jetons de double authentification (`cn` / `cv`) sont stockés uniquement dans le **Keychain iOS** (et ultérieurement le **Keystore Android**).
- **Zéro pub, zéro suivi** : aucun traceur publicitaire, analytique ou marketing.
- **Rapport d'incident anonymisé (facultatif)** : bouton *Réglages → Signaler un problème* envoyant uniquement des métadonnées techniques anonymisées (codes HTTP, compteurs, noms de clés JSON) avec aperçu exact avant envoi.
- **Mode démo intégré et 100 % dynamique** : *« Tester avec un profil exemple → »* fonctionne quelle que soit la date ou l'année (11 matières, 73 notes sur 3 trimestres, devoirs/contenus sur jours de cours à venir, messages récents et emploi du temps A/B).

---

## Fonctionnalités (v1 — 100 % gratuite au lancement)

Toutes les fonctionnalités et les **8 thèmes** sont débloqués gratuitement au lancement. *(À terme, l'application pourra passer payante pour les nouveaux téléchargements tout en restant gratuite pour les utilisateurs déjà inscrits.)*

### 4 onglets principaux + Emploi du temps
- **Accueil / EDT** *(sélecteur natif en haut)* :
  - **Tableau de bord** : timeline compacte des **devoirs restants** (*Prochain cours* + 4 jours + cercle *Suite* avec badges `éval.`), encart **Moyenne et notes** (`MOY-GEN` + 3 dernières notes + bouton **« Et si… »**), encart **Messages** (3 derniers reçus, gras si non lus).
  - **Emploi du temps** : carrousel **3 semaines** (numéro ou *Sem. A / B* configurable), glissement fluide **jour par jour** (`TabView(.page)`), séparation Matin / Après-midi, pauses récréation, noms de salles nettoyés, détection locale des cours **modifiés / annulés** et badges **éval. / devoir**.
- **Devoirs** *(sous-pages `Devoirs` et `Contenu` à scroll indépendant)* :
  - Filtrage par matière (`TOUS` en Liquid Glass).
  - **Contrôles repérés** automatiquement (badge + surlignage des mots-clés d'évaluation).
  - Coche **Fait / Non fait** synchronisée avec EcoleDirecte.
  - Onglet **Contenu** préchargé en arrière-plan (7 derniers jours de cours + *Charger plus de contenu*) avec pastilles cliquables vers les devoirs donnés.
  - Aperçu natif des pièces jointes via **QuickLook**.
- **Notes** *(bilan & matières unifiés)* :
  - Périodes dynamiques (**trimestres** / **semestres** + vue **Année**).
  - Barres compactes **min / moyenne classe / max** avec pastille matière *Icône + Texte*.
  - **Courbe d'évolution** interactive, **graphique radar**, **histogramme** multi-périodes et **fiche détaillée** partagée avec l'Accueil.
  - **Simulateur « Et si… »** *(modal)* : barème **`/ 5`**, **`/ 10`**, **`/ 20`**, coefficients discrets (`0,25 → 4`), mode *Simuler* et *Calculateur d'objectif* (*Matière* ou *Générale*) avec sélecteurs natifs.
- **Messages** *(lecture seule sécurisée)* :
  - Dossiers (*Boîte de réception*, *Envoyés*, *Brouillons*, *Archives* + dossiers persos) avec compteurs `(N)`.
  - Identification des professeurs et affichage de la fonction réelle des autres personnels (*Vie scolaire*, *Direction*, etc.).
  - Stylisation des **fils de réponses en cascade** EcoleDirecte.
  - Téléchargement et ouverture native des pièces jointes (**QuickLook**).
- **Badges rouges natifs** sur `Devoirs` (nouveaux devoirs non vus), `Notes` (nouvelles notes non vues) et `Messages` (non lus).

### Personnalisation & Réglages (façon Apple HIG)
- **Écran principal compact** : réglages *Affichage* directement visibles + navigation par sous-pages natives (**Thème**, **Matières**, **Périodes**, **Réglages avancés**, **Signaler un problème**).
- **Matières sur mesure** : ordre personnalisable (A-Z, par coefficient, flèches `↑`/`↓`), bouton crayon explicite, 20 couleurs et 32 icônes natives ou emojis.
- **8 thèmes soignés** :
  1. **`notED`** *(par défaut — papier à carreaux, marge rouge, entourage à main levée)*
  2. **`Surligneur`** *(papier ligné fin, police `Chalkboard SE`, coups de Stabilo biseautés)*
  3. **`Néon Bleu`**
  4. **`Néon Rose`**
  5. **`Natif (Auto)`**
  6. **`Natif (Clair)`**
  7. **`Natif (Sombre)`**
  8. **`Shadow`**
- **Multi-enfants / fratrie** sur compte Parent, reconnexion silencieuse automatique (`Keychain`) et cache hors ligne.

### Feuille de route (v2)
- Application native **Android** (`androidApp/`, Jetpack Compose Material 3 Expressive) sur le même cœur KMP `:shared`.
- Archives locales multi-années.
- Mode Brevet (3e).
- Widgets iOS (`WidgetKit`) et icônes alternatives.

---

## Architecture du monorepo

```text
notED/
├── shared/       # Cœur Kotlin Multiplatform (API EcoleDirecte v3, QCM, Keychain, cache, calculateur, EDT, Messages, Démo dynamique, DiagnosticLogBuffer, tests JVM)
├── iosApp/       # Application native SwiftUI (iOS/iPadOS 18+, Liquid Glass iOS 26, QuickLook, Mac compatible)
├── androidApp/   # Placeholder Jetpack Compose (Material 3 Expressive) — prévu après la v1 iOS
└── docs/         # Site vitrine GitHub Pages (index.html, privacy.html, support.html, galerie screenshots/)
```

- **Bundle ID / Package :** `app.noted.client`
- **Produit StoreKit préparé :** `noted_pro_lifetime` *(désactivé au lancement via `StoreKitManager.paywallEnabled = false`)*

---

## Compiler en local

### Prérequis
- macOS avec **Xcode 16+** (ou 26+/27+ pour le rendu Liquid Glass natif)
- **JDK 21** (ex. Eclipse Temurin)

### 1. Tests unitaires & framework KMP (`/shared`)
```bash
./gradlew :shared:jvmTest
./gradlew :shared:assembleNotEdSharedDebugXCFramework
```
*(Pour une archive App Store Release : `./gradlew :shared:assembleNotEdSharedReleaseXCFramework`)*

### 2. Application iPhone / iPad (`/iosApp`)
1. Ouvrir `iosApp/notED.xcodeproj` dans Xcode.
2. Pour tester sur iPhone physique : sélectionner votre équipe Apple dans *Signing & Capabilities*.
3. Lancer **Run** (`⌘R`).

---

## Documentation & Licence

- Site vitrine : [https://rrigaud.github.io/notED/](https://rrigaud.github.io/notED/)
- Politique de confidentialité : [docs/privacy.html](docs/privacy.html)
- Cahier des charges (historique) : [SPEC.md](SPEC.md)
- Distribué sous licence **[MIT](LICENSE)**.
