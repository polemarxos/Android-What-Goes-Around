# Ρόδα είναι και γυρίζει / What Goes Around

<img src="art/app-icon.png" width="150" alt="A dizzy prize wheel with spiral eyes, sticking its tongue out">

[Ελληνικά](#ελληνικά) · [English](#english)

<p><img src="hub/screens/1.jpg" width="24%" alt="The board, the host and the 3D wheel">
<img src="hub/screens/2.jpg" width="24%" alt="Picking a letter">
<img src="hub/screens/3.jpg" width="24%" alt="Quick puzzle: first to tap answers">
<img src="hub/screens/en1.jpg" width="24%" alt="The game in English"></p>

## Ελληνικά

Παιχνίδι λέξεων με τροχό. Γύρνα, πες ένα γράμμα, βρες την κρυμμένη φράση πριν σε προλάβουν οι άλλοι.

- **3D τροχός** που τον γυρνάς με το δάχτυλο, με 24 λωρίδες: ποσά ως 200 €, δώρο, ερωτηματικό, 2η ευκαιρία και δύο χρεοκοπίες
- **Ως 3 παίκτες**: στο ίδιο κινητό, από διαφορετικά κινητά online ή στο ίδιο Wi‑Fi, ή bots σε 3 επίπεδα δυσκολίας
- Online με λίστα δωματίων, και με κωδικό αν θέλεις
- **Ελληνικά και αγγλικά**, πάνω από 1.200 φράσεις στην κάθε γλώσσα
- Γρήγορος γρίφος, γύροι και τελικός με φακέλους
- Παίζεται και χωρίς ίντερνετ, χωρίς διαφημίσεις

**Εγκατάσταση:** κατέβασε το `WhatGoesAround.apk` από τις [εκδόσεις](../../releases/latest). Θέλει Android 8 ή νεότερο. Μετά ενημερώνεται μόνο του.

## English

A word game with a wheel. Spin, call a letter, and solve the hidden phrase before the others do.

- **3D wheel** you spin with your finger, with 24 wedges: amounts up to 200 €, a gift, a mystery, a second chance and two bankrupts
- **Up to 3 players**: on one phone, on different phones online or on the same Wi‑Fi, or bots at 3 difficulty levels
- Online with a list of rooms, and a password if you like
- **Greek and English**, over 1,200 phrases in each
- Quick puzzles, rounds and a final with envelopes
- Also works offline, no ads

**Install:** get `WhatGoesAround.apk` from [Releases](../../releases/latest). Needs Android 8 or newer. After that it updates itself.

## How it is made
- `web/` is the whole game: one HTML page and three.js r128 (MIT). `tools/page.py` packs it into a single file
- `app/` is a small Android app in Java that shows it, with the self update
- `art/` has the Blender scripts for the icon, the host's faces and the studio
- `version.txt` holds the version name and code, `changelog.json` what is new. Every push builds an APK, and on `main` a new version gets a release and `hub/feed.json`
- Fonts: Sofia Sans, SIL Open Font License (`web/fonts/OFL.txt`)

Repository secrets: `ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASS` (key alias `whatgoesaround`).
