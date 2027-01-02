<p align="center">
  <img src="iosApp/notED/Assets.xcassets/AppIcon.appiconset/AppIcon.png" alt="Icône notED" width="128" style="border-radius: 28px;" />
</p>

<h1 align="center">not<span style="color:#DC2626;">ED</span></h1>

<p align="center">
  <strong>Client EcoleDirecte clair, rapide et sans publicité</strong><br />
  Application native <strong>iPhone, iPhone Duo, iPad, Mac &amp; Android</strong>, respectueuse de la vie privée et open source (MIT).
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
  <img src="docs/screenshots/frames/ipad-notes-noted.png" alt="notED sur iPad (thème Surligneur)" width="300" />
  <img src="docs/screenshots/frames/mac-notes-shadow.png" alt="notED sur Mac (thème Shadow)" width="420" />
  <img src="docs/screenshots/frames/android-accueil-noted.png" alt="notED sur Android" width="165" />
</p>

<p align="center">
  <img src="docs/screenshots/frames/iphone-duo-notes-noted.png" alt="notED sur iPhone Duo déplié" width="760" />
</p>

---

## Confidentialité & Transparence

Le code source de **notED** est public sous licence **MIT** afin que n'importe quel élève, parent ou enseignant puisse vérifier son fonctionnement :

- **Aucun serveur tiers** : l'application communique directement en HTTPS avec l'API d'EcoleDirecte (`api.ecoledirecte.com/v3`).
- **Identifiants chiffrés en local** : identifiant, mot de passe et jetons de double authentification (`cn` / `cv`) sont stockés uniquement dans le **Keychain iOS** (et ultérieurement le **Keystore Android**).
- **Zéro pub, zéro suivi** : aucun traceur publicitaire, analytique ou marketing.
- **Bug ou idée d'amélioration (facultatif)** : *Réglages → Bug ou idée d'amélioration* — signalement technique 100 % anonymisé pour un bug (avec aperçu exact avant envoi), ou simple suggestion sans journal technique pour une idée.
- **Mode démo intégré et 100 % dynamique** : *« Tester avec un profil exemple → »* fonctionne quelle que soit la date ou l'année (11 matières, 73 notes sur 3 trimestres, devoirs/contenus sur jours de cours à venir, messages récents et emploi du temps A/B).

---

## Modèle & Fonctionnalités (UX v3)

- **Gratuit à vie** : **Notes** (moyennes, courbes interactives, radar), **Emploi du temps (EdT)** (parité A / B, alertes *New*) et les 4 thèmes classiques (**`notED`**, **`iOS (Auto / Clair / Sombre)`** / **`Natif`**).
- **Pack PRO (`noted_pro_lifetime` · 3,99 € à vie, sans abonnement)** : **30 jours offerts** dès la première vraie connexion (sans carte bancaire) — inclut **Devoirs** (contenus de séance, suivi fait/non fait, badges *New*), **Messages** (dossiers, filtres par matière, PJ), simulateur **« Et si… »** et les 4 thèmes créatifs (**`Surligneur`**, **`Shadow`**, **`Néon Bleu`**, **`Néon Rose`**).
- **Mode Démo intégré** (*Camille* & *Lucas*) : 100 % débloqué sans limite ni identifiants.

### 5 onglets principaux
- **Accueil** : timeline compacte des **devoirs restants** (badges d'évaluation), widget **Messages** (3 derniers reçus), widget **Moyenne et notes** adaptatif (`MOY-GEN` + dernières notes + zoom flouté + boutons *Voir plus…* et *Et si…*).
- **EdT** : navigation semaine & bouton retour à aujourd'hui (`↺`) intégrés dans l'en-tête, glissement fluide jour par jour, icônes centrées (évaluations & changements *New*), parité A / B.
- **Devoirs** : sous-pages *Devoirs* et *Contenu*, badges *New*, contrôles repérés automatiquement, coche *Fait / Non fait* synchronisée, aperçu natif des PJ.
- **Messages** : dossiers & compteurs en en-tête, lecture en *bottom sheet* native, fils de réponses en cascade, pièces jointes natives.
- **Notes** : vue *List–Detail* (radar + `MOY-GEN` + matières compactes → courbe haute synchronisée + évaluations compactes + zoom flouté). **Simulateur « Et si… »** gauche/droite avec bulles d'aide et *Note imaginée*.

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
├── androidApp/   # Application native Jetpack Compose (Material 3, Google Play Billing 9.2.1)
└── docs/         # Site vitrine GitHub Pages (index.html, privacy.html, support.html, galerie screenshots/)
```

- **Bundle ID / Package :** `app.noted.client`
- **Produit In-App Purchase :** `noted_pro_lifetime` (`StoreKit 2` sur iOS, `Google Play Billing 9.2.1` sur Android)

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
