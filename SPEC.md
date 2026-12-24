# Cahier des charges : notED (iOS/iPadOS + Android)

**notED** (jeu de mots entre l'anglais *« Noted »* = *Noté* et les initiales **ED** d'EcoleDirecte) est une application mobile native **minimaliste, sans publicité et ultra-rapide** permettant aux élèves et aux parents de consulter les notes et moyennes d'EcoleDirecte (y compris lorsqu'elles sont masquées par l'établissement), de suivre leur évolution et de simuler de futures notes.

---

## 1. Identité & Architecture technique (Monorepo KMP)

- **Nom de l'application :** `notED` (sous-titre store : *Moyennes & Notes pour EcoleDirecte*).
- **Identifiant de package / Bundle ID :** `app.noted.client`.
- **Priorité de développement :** **iPhone d'abord (`/iosApp`)**, puis iPad/paysage, puis **Android (`/androidApp`)** une fois la version iPhone finalisée.
- **Structure du monorepo :**
  - **`/shared` (Kotlin Multiplatform — déjà initialisé et compilé) :**
    - Kotlin `2.4.21` + **SKIE `0.10.16`** (framework statique `NotEdShared.xcframework`).
    - Réseau : `Ktor Client 3.6.3` (Darwin sur iOS, CIO sur JVM) + `kotlinx.serialization 1.13.0` (`ignoreUnknownKeys = true`, `coerceInputValues = true`, `isLenient = true`).
    - Asynchrone : `kotlinx.coroutines 1.11.0`.
    - Stockage sécurisé : `multiplatform-settings 1.3.0` (`KeychainSettings` sur iOS, `Keystore` plus tard sur Android).
    - Cache hors ligne : sauvegarde locale du dernier JSON valide des notes par élève.
    - Tests unitaires JVM validés (`./gradlew :shared:jvmTest`).
  - **`/iosApp` (priorité actuelle) :**
    - Interface 100 % native **SwiftUI** adoptant **Liquid Glass** (iOS/iPadOS 26+ via les composants système standard sans surcharges opaques, et `.glassEffect(...)` uniquement pour d'éventuels contrôles personnalisés).
    - Adaptative **Portrait** (1 colonne), **Paysage / pliable / iPad** (2 colonnes / `NavigationSplitView` via `horizontalSizeClass`).
    - Signature locale : `Automatic Signing` compatible *Personal Team* gratuit (test USB sur iPhone avant App Store Connect).
  - **`/androidApp` (différé après la version iPhone) :**
    - Interface 100 % native **Jetpack Compose** avec **Material 3 Expressive** (Compose Material 3 `1.5.0+`, animations à ressorts, formes expressives, couleurs dynamiques Material You).
    - Réutilisera directement le même module `/shared`.

---

## 2. Intégration API EcoleDirecte (v3) & Sécurité

Sources communautaires de référence : `EduWireApps/ecoledirecte-api-docs`, `PapillonApp/Papillon-ED-Core`, `py-ecoledirecte`.

- **Base URL :** `https://api.ecoledirecte.com/v3`.
- **Headers & format :** `User-Agent` constant de la connexion à la session, `Content-Type: application/x-www-form-urlencoded`, body `data={...}`, `X-Token` une fois connecté.
- **Flux préalable CSRF / GTK :** `GET /v3/login.awp?gtk=1&v={version}` → récupération du cookie `gtk` → réinjection dans le header `X-Gtk` au login.
- **Authentification & Double Auth QCM (`code == 250`) :**
  1. `POST /v3/login.awp?v={version}` avec `identifiant`, `motdepasse`, `isRelogin: false`, `uuid` et `fa: [{ cn, cv }]` si appareil déjà reconnu.
  2. Si code `250` : appel `/v3/connexion/doubleauth.awp?verbe=get` (avec le `token` temporaire) → décodage Base64 UTF-8 de la question et des propositions.
  3. Envoi de la réponse encodée en Base64 à `/v3/connexion/doubleauth.awp?verbe=post` → récupération de `cn` et `cv`.
  4. Sauvegarde chiffrée de `cn` / `cv` dans le Keychain / Keystore et relance du login avec ces jetons (évite de redemander le QCM à chaque expiration `520`/`525`).
- **Récupération des notes :**
  - `POST /v3/eleves/{idEleve}/notes.awp?verbe=get` avec `{ "anneeScolaire": "" }`.
  - **Même endpoint** pour un compte **Élève** (`typeCompte == "E"`) et pour chaque enfant (`profile.eleves[]`) d'un compte **Famille / Parent** (`typeCompte == "1"` ou `"2"`).
- **Points techniques à blinder avant les tests sur compte réel :**
  - Ne pas envoyer `"fa": null` quand aucun jeton n'est enregistré (omettre le champ ou envoyer `[]`).
  - Vérifier le paramètre `v=` actif (sinon code erreur `517`).
  - Ajouter des tests unitaires `ktor-client-mock` sur `EcoleDirecteApi` (codes `200`, `250`, `505`, `517`, Élève & Parent).
  - Vérifier la gestion réelle des notes « bonus » / options (`nonSignificatif`, `valeurisee`, `disciplines[].option`) grâce à l'export JSON brut anonymisé.

---

## 3. Moteur de calcul (`/shared/domain/calculator`)

- **Parsing robuste :** virgules → points (`"14,5"` → `14.5`), normalisation systématique sur **20** (`(valeur / noteSur) * 20.0`), exclusion automatique de `nonSignificatif == true` et des statuts spéciaux (`Abs`, `Disp`, `NE`, `EA`, `ND`, `N.Not`…).
- **Moyenne par matière :** moyenne pondérée `Σ(noteSur20 * coef) / Σ(coef)` arrondie à 2 décimales, gestion des sous-matières (`codeSousMatiere`).
- **Moyenne générale :** moyenne pondérée des matières (coef de `disciplines[]`, sinon `1.0`) + calcul parallèle de la **moyenne générale de la classe** et de l'écart.
- **Périodes dynamiques (trimestres ET semestres) :**
  - Les périodes ne sont **jamais** codées en dur : elles sont lues dynamiquement dans `data.periodes[]` (via `AverageCalculator.selectablePeriods`).
  - Établissement en **trimestres** → `T1 | T2 | T3 | Année`.
  - Établissement en **semestres** → `S1 | S2 | Année`.
- **Simulateur « Et si… » :** ajout de notes fictives (matière, note, barème `/10` ou `/20`, coef) → recalcul instantané de la nouvelle moyenne de la **matière** *et* de la **moyenne générale** (+ deltas en points).
- **Calculateur d'objectif :**
  - *Matière :* moyenne cible + coef du prochain devoir → note exacte à obtenir (ou *déjà garanti* / *hors de portée*).
  - *Générale (à ajouter dans `/shared`) :* moyenne générale cible + choix de la « matière à booster » + coef → note exacte à obtenir dans cette matière.

---

## 4. Design & Ergonomie validés

### Principes généraux
- **Identité :** typographie contrastée `not` (léger) + `ED` (accentué), zéro publicité, langage clair et direct pour les collégiens comme pour les parents.
- **Composants visuels signatures :**
  1. **Radar « toile d'araignée » à anneau central dédié :** le disque central porte la moyenne générale (bien lisible **sans `/20`**) ; l'échelle `0 → 20` démarre au **bord du disque** pour éviter que les notes basses n'écrasent le chiffre central. Contour rouge (élève) vs contour noir/neutre (classe). Labels courts (`MATH`, `FRAN`…) si beaucoup de matières.
  2. **Barre de note « bulle BD + droite graduée »** (3 tailles : `compact`, `normal`, `hero`) :
     - Bulle pointant vers la fin de la barre de l'élève avec la note obtenue.
     - Suffixe de barème (`/10`, `/5`…) **uniquement** sur les évaluations individuelles quand ≠ `/20` (**jamais** `/20` sur les moyennes).
     - Plage `min → max` de la classe en discret derrière + tiret vertical pour la moyenne de la classe + étiquettes discrètes en dessous (avec gestion anti-chevauchement quand `min`/`moy`/`max` sont proches).
  3. **Typographie des coefficients :** `(coef X)` toujours **en poids normal et discret** (jamais en gras).

### Structure globale & Navigation
- **En-tête persistant en 2 fines lignes** (sur les vues de données) :
  - *Ligne 1 :* logo **`notED`** à gauche · pastille sélecteur d'élève **`Prénom · Classe ▾`** à droite (100 % gratuit pour toute la fratrie).
  - *Ligne 2 :* sélecteur segmenté **dynamique** en pleine largeur (`T1 | T2 | T3 | Année` ou `S1 | S2 | Année`).
- **4 onglets en bas** (barre flottante Liquid Glass sur iPhone, Navigation Bar Material 3 sur Android) : **`Bilan`**, **`Matières`**, **`Et si…`**, **`Réglages`** *(nommé **`Paramètres`** sur Android pour respecter les conventions natives Apple / Google)*.
- **Mode Paysage / téléphone pliable / iPad :** 2 colonnes automatiques (Bilan : carte principale | dernières notes ; Matières : liste | détail ; Et si… : simulateur | objectif ; Réglages : thèmes | réglages avancés).

### Détail des écrans

1. **Connexion & QCM (plein écran tant que non connecté)**
   - Formulaire simple (identifiant, mot de passe) + modal QCM Base64 si code `250`.
   - Bouton discret **« Tester avec un profil exemple »** (données fictives réalistes sur 3 trimestres pour démo et validation App Store / Play Store).

2. **Bilan (Accueil)**
   - **1 seul encart principal en haut** *(sans titre « Moyenne générale » redondant)* regroupant :
     - Le **radar toile d'araignée** (moyenne générale centrée sans `/20`).
     - La légende en bas : `Élève` · `Classe (xx,xx)` + **écart coloré** juste à côté (`+2,30` vert / `-1,40` rouge).
     - La **courbe d'évolution** de la moyenne générale (avec courbe de classe en pointillés).
     - À partir de la **2e période** (`T2`, `T3`, `S2`, `Année`), un **histogramme compact** (`T1/T2`, `T1/T2/T3` ou `S1/S2`) sans titre « Comparatif trimestres ».
   - Section **« Dernières notes »** affichant les **3 dernières évaluations** :
     - *Ligne 1 :* **`Matière`** (gras) `(coef X)` (discret) à gauche · `date` simplifiée à droite.
     - *Ligne 2 :* `Nom de l'évaluation` `(coef X)` (discret).
     - Barre bulle BD taille `normal`.
   - Bouton **« Voir toutes les notes (N) → »** ouvrant l'historique chronologique complet.

3. **Toutes les notes (sous-vue depuis Bilan)**
   - Liste chronologique de toutes les évaluations toutes matières confondues (même format 2 lignes + barre bulle BD).
   - **Séparateurs en pointillés** (`T3 / T2 / T1` ou `S2 / S1`) affichés **uniquement en mode `Année`**.

4. **Matières**
   - Liste **compacte et épurée** (sans mini-courbes d'évolution).
   - Chaque carte : `Matière` (gras) `(coef X)` (discret) à gauche · nombre de notes à droite + barre bulle BD taille `compact`.
   - Taper une matière ouvre son détail.

5. **Détail d'une matière (push en Portrait, panneau droit en Paysage)**
   - **Encart bilan en haut :** `Matière` (gras) `(coef X)` (discret) à gauche · `T1`/`T2`/`S1`/`Année` à droite + **grande barre bulle BD** (`hero`, moyenne sans `/20`) + **courbe d'évolution de la matière** (pas d'histogramme dedans).
   - Section **« Évaluations »** : chaque devoir avec `Titre` `(coef X)` (discret) à gauche · `date` simplifiée à droite + barre bulle BD taille `normal` (suffixe `/10` ou `/5` uniquement si ≠ `/20`).
   - **Séparateurs en pointillés** entre périodes **uniquement en mode `Année`**.

6. **Et si… (Pack Pro)**
   - *Portrait :* sélecteur 2 modes **`Simuler une note`** | **`Atteindre un objectif`** (avec sous-sélecteur `Matière | Générale`).
   - *Paysage :* les 2 cartes côte à côte.
   - *En Gratuit :* **aperçu réel visible** (l'utilisateur peut basculer entre les modes pour découvrir les outils, curseurs désactivés/atténués) + **bandeau flottant Pack Pro · 0,99 €** juste au-dessus des onglets.

7. **Réglages (simplifiés pour les collégiens)**
   - **En haut :** encart **Thème** en grille de miniatures 2 colonnes.
   - **Si Pack Pro actif :** encart **Pack Pro actif** (rappel `0,99 € · À vie`, bouton *Restaurer*) juste sous Thème — aucun bandeau flottant.
   - **Si Gratuit :** **bandeau flottant Pack Pro · 0,99 €** en bas au-dessus des onglets (listing concis + *Achat unique* + vrai bouton **Activer**, jamais un interrupteur toggle).
   - **Bouton repliable « Réglages avancés ▾ »** (fermé par défaut) :
     - *Compte & Connexion* (compte actif, statut Keychain/QCM, renouveler la session/QCM, se déconnecter).
     - *Affichage & Calcul* (afficher/masquer les notes `nonSignificatif`, gestion du cache hors ligne).
     - *Archives multi-années* (export / import `.json` — Pack Pro).
     - *Diagnostic* : **Exporter le JSON brut anonymisé** (remplace nom, prénom, identifiant, token et commentaires).

---

## 5. Système de Thèmes (12 thèmes — grille symétrique 6×2)

- **Gratuits (4) :**
  1. **Natif (auto)** (par défaut — suit les préférences clair/sombre du système, Liquid Glass iOS/iPadOS 26+).
  2. **Clair** (force le mode clair).
  3. **Sombre** (force le mode sombre).
  4. **Évaluation** *(ex-Copie d'élève)* : papier à carreaux, marge rouge, notes entourées d'un geste vif de stylo rouge.
- **Pack Pro (8 — avec preview live gratuite de 20 secondes) :**
  5. **Néon Rose** (fond sombre + accents rose néon / cyan).
  6. **Néon Bleu** (fond sombre + accents bleu électrique / cyan).
  7. **Surligneur Jaune** (papier clair + écriture manuscrite + surlignage jaune fluo).
  8. **Surligneur Vert** (papier clair + écriture manuscrite + surlignage vert fluo).
  9. **Surligneur Rose** (papier clair + écriture manuscrite + surlignage rose fluo).
  10. **Tableau noir** (ardoise vert foncé + écriture façon craie jaune/blanche).
  11. **Carton kraft** (texture carton chaleureuse).
  12. **Rétro** (esprit console portable pixel/mono vert olive + bordures nettes).
- **Preview live 20 s :** en mode Gratuit, taper un thème Pro l'applique immédiatement à toute l'interface avec une **pilule flottante discrète** affichant le décompte (`20 s…`) et un bouton `Garder · 0,99 €`, sans bloquer la navigation. À `0 s`, retour fluide au thème précédent.

---

## 6. Modèle économique — Gratuit vs Pack Pro (`0,99 €` achat unique)

Produit non consommable **`noted_pro_lifetime`** — **0,99 €**, lié au compte Apple (StoreKit 2) ou au compte Google (Play Billing), restaurable à vie sur le même OS *(pas de transfert automatique entre iOS et Android)*.

- **Gratuit (sans publicité — toute l'année en cours + fratrie) :**
  - Connexion, QCM mémorisé (Keychain), mode Démo.
  - Notes, moyennes, **fratrie / multi-enfants** sur un compte Parent.
  - Radar (avec anneau central dédié), barres bulle BD, **courbe d'évolution de l'année**, histogramme dès la 2e période, vue *Toutes les notes* (avec séparateurs en mode `Année`).
  - Thèmes *Natif* et *Dark*.
- **Pack Pro (`0,99 €` achat unique — futur, passé et personnalisation — inclus en v1) :**
  - *Futur :* Simulateur **« Et si… »**, Calculateur d'objectif (**Matière & Générale**), **Mode Brevet** (projection « Et si… » dédiée, barème officiel en vigueur à vérifier).
  - *Passé :* **Archives & comparaison multi-années** (6e → 5e → 4e → 3e…, avec import/export `.json` et comparaison sur l'histogramme).
  - *Style & raccourcis :* Thèmes créatifs (*Néon Rose*, *Néon Bleu*, *Surligneur Jaune*, *Surligneur Vert*, *Surligneur Rose*, *Tableau noir*, *Carton kraft*, *Rétro*) avec preview live 20 s, **icônes d'app assorties aux thèmes**, **Widgets iOS & Android**.

### Exigences Store & Achats
- **StoreKit 2 (iOS) :** écouter `Transaction.updates` au lancement, vérifier `Transaction.currentEntitlements`, gérer explicitement `PurchaseResult.pending` (*« Demander l'autorisation d'achat »* pour les mineurs), inclure un bouton **« Restaurer les achats »**.
- **Google Play Billing (Android, plus tard) :** gérer `PurchaseState.PENDING` (*Google Family Link*) et `queryPurchasesAsync` au démarrage.

---

## 7. Feuille de route

### Étape actuelle — **v1 iPhone (`/iosApp`)**
1. Compléter `/shared` :
   - Ne pas envoyer `"fa": null`, ajouter tests `ktor-client-mock` sur `EcoleDirecteApi`.
   - Ajouter le calcul d'objectif sur la **moyenne générale** dans `TargetGradeCalculator`.
   - Exposer les modèles/helpers utiles pour l'histogramme trimestriel/semestriel et les courbes par matière.
2. Créer le projet Xcode **`/iosApp`** (`app.noted.client`, `Automatic Signing`, intégration `NotEdShared.xcframework`).
3. Implémenter l'UI **SwiftUI Liquid Glass** (Connexion & QCM + Démo, barre globale 2 lignes, 4 onglets, radar anneau central, barres bulle BD `compact`/`normal`/`hero`, courbes Swift Charts, histogramme dès P2, *Et si…* + aperçu verrouillé, *Réglages* simplifiés + *Réglages avancés* + export JSON anonymisé).
4. Implémenter le **moteur de thèmes** (5 thèmes + preview live 20 s avec compte à rebours flottant).
5. Intégrer **StoreKit 2** (`noted_pro_lifetime`, `pending`, restauration) et adapter le mode **Paysage / iPad** (`NavigationSplitView`).
6. Tester sur iPhone physique (USB) + calibrer les règles de calcul grâce à l'export JSON anonymisé d'un vrai compte.

### Restant pour compléter la **v1 iPhone**
- **Archives locales multi-années** (stockage par `anneeScolaire` + export / import `.json` + comparaison N-1 sur l'histogramme).
- **Mode Brevet** (3e mode dans *Et si…* : contrôle continu + simulation des épreuves finales → total & mention *AB / B / TB*).
- **Icônes d'app alternatives** assorties aux thèmes (`setAlternateIconName`).
- **Widgets iOS** (moyenne générale + dernière note, via App Group + WidgetKit).
- Test sur iPhone physique (USB) + calibration sur un vrai compte EcoleDirecte (export JSON anonymisé).

### **Phase Android (`/androidApp`)**
- Une fois la version iPhone terminée : activer la cible Android dans `/shared`, construire l'UI **Jetpack Compose Material 3 Expressive** et brancher Google Play Billing.
