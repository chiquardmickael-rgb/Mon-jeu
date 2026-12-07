# Pop Party 🎈

Jeu d'arcade Android : des bulles colorées remontent l'écran, éclate-les avant qu'elles ne s'échappent !

- **20 niveaux** dans 4 mondes : Bonbons, Océan, Jungle, Espace
- **Combos** : éclate vite des bulles de la même couleur (jusqu'à x5)
- **Bombes** noires à éviter (3 vies)
- **Bonus** : étoile (ralenti), arc-en-ciel (éclate tout), cœur (+1 vie)
- Un **nouvel élément** par monde : bulle caramel (2 tapes), bulle poisson (zigzag), bulle graine (se divise), bulle OVNI (se téléporte)
- Graphismes, musique et sons **entièrement générés en code** — aucune image, aucun fichier audio
- 100 % hors connexion, aucune permission, aucune pub

## Récupérer l'APK depuis ton téléphone

**Le plus simple :** ouvre https://github.com/chiquardmickael-rgb/Mon-jeu/releases/latest
dans le navigateur du téléphone, touche **PopParty.apk** puis ouvre le fichier téléchargé.

Autre méthode (fichier zip dans les Artifacts) :

1. Sur GitHub, ouvre l'onglet **Actions** du dépôt.
2. Choisis le workflow **Build APK**. Il se lance tout seul à chaque push sur `main`.
   Pour le lancer à la main : bouton **Run workflow**.
3. Attends que la compilation soit verte ✅ (environ 3 à 5 minutes).
4. Ouvre cette exécution, descends jusqu'à **Artifacts** et télécharge **PopParty-apk**.
5. Le fichier téléchargé est un `.zip` : ouvre-le avec le gestionnaire de fichiers et extrais `app-debug.apk`.
6. Touche `app-debug.apk` pour l'installer. Android te demandera d'autoriser l'installation
   depuis cette source (navigateur ou gestionnaire de fichiers) : accepte.

> Sur Xiaomi / HyperOS, il peut y avoir un avertissement de sécurité supplémentaire :
> choisis « Installer quand même ».

## Organisation du code

| Fichier | Rôle |
|---|---|
| `MainActivity.kt` | Plein écran immersif, encoche, pause en arrière-plan |
| `GameView.kt` | SurfaceView + thread de jeu, entrées tactiles |
| `Game.kt` | Gestion des écrans, mise à l'échelle, transitions |
| `TitleScene.kt` / `MapScene.kt` / `PlayScene.kt` | Écran titre, carte des niveaux, partie |
| `Bubbles.kt` | Les bulles et leur dessin |
| `Effects.kt` | Particules, confettis, textes « +100 » |
| `Mascot.kt` | Popi, la mascotte |
| `Background.kt` | Fonds animés des 4 mondes |
| `SoundEngine.kt` | Musique chiptune et effets sonores (AudioTrack) |
| `Levels.kt` | Paramètres des 20 niveaux et des mondes |
| `Save.kt` | Sauvegarde (SharedPreferences) |

Compilation : Android Gradle Plugin 8.5.2, Gradle 8.7, Kotlin 1.9.24, JDK 17.
