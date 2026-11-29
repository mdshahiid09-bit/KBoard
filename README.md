# KBoard — AI Keyboard for Android

KBoard is a fast, private, Material 3 Android keyboard (`InputMethodService`) built 100% in Kotlin and Jetpack Compose, with an offline English + Hinglish suggestion engine, clipboard manager, emoji/GIF panels, voice typing, theme studio, and a collapsible AI toolbar (Live Translate, One-Tap Replace, Grammar Fix, Tone Rewrite, Smart Reply, and AI Chat).

---

## 1. Pushing from Termux to GitHub

```bash
# Install git & unzip in Termux (if not already installed)
pkg update && pkg install -y git unzip

# Extract KBoard.zip
unzip KBoard.zip -d KBoard
cd KBoard

# Initialize git and push to GitHub (replace with your repo URL)
git init -b main
git add .
git commit -m "Initial commit: KBoard AI Keyboard"
git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
git push -u origin main
```

Once pushed to `main`, **GitHub Actions** (`.github/workflows/build.yml`) automatically runs Gradle 8.11.1 on JDK 17 and builds both:
- `kboard-debug.apk`
- `kboard-release.apk`

Download both APKs from your repository's **Actions → Build KBoard APKs → Artifacts** tab.

---

## 2. Adding Release Signing Secrets (Optional)

If you don't add signing secrets, the workflow still succeeds by falling back to the debug signing config (and prints a warning). To sign `kboard-release.apk` with your own keystore:

1. Generate a keystore (on a computer or Termux with `openjdk-17`):
   ```bash
   keytool -genkeypair -v -keystore kboard-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias kboard
   base64 -w 0 kboard-release.jks > keystore.b64
   ```
2. In your GitHub repo, go to **Settings → Secrets and variables → Actions → New repository secret** and add:
   - `KEYSTORE_BASE64` — contents of `keystore.b64`
   - `KEYSTORE_PASSWORD` — keystore password
   - `KEY_ALIAS` — `kboard`
   - `KEY_PASSWORD` — key password

---

## 3. Enabling KBoard on Android

1. Install the downloaded APK (`kboard-release.apk` or `kboard-debug.apk`).
2. Open **KBoard** from your app drawer — the animated 4-step **Setup Wizard** will guide you:
   1. **Enable KBoard** in Android's *On-screen keyboard* settings (auto-detected on return).
   2. **Set as Default** via the input method picker (auto-detected).
   3. **Microphone permission** (optional — enables English/Hindi voice typing & Voice → Translate).
   4. **Add an AI provider key** (optional — unlocks AI Translate, Grammar, Tone, Smart Reply & AI Chat).

---

## 4. Getting API Keys

API keys are encrypted on-device with AES-256-GCM in the Android Keystore. You only need **one** AI provider (and optionally Giphy for GIFs):

- **Google Gemini**: Visit [Google AI Studio](https://aistudio.google.com/apikey) → Create API Key.
- **Groq**: Visit [Groq Console](https://console.groq.com/keys) → Create API Key.
- **OpenRouter**: Visit [OpenRouter Keys](https://openrouter.ai/keys) → Create Key.
- **Custom Provider**: Any OpenAI-compatible `/chat/completions` endpoint (Ollama, Together, DeepSeek, Fireworks, etc.) can be added under **AI → Add Custom Provider**.
- **Giphy (GIF Search)**: Visit [Giphy Developers](https://developers.giphy.com/dashboard/) → Create an App → API → copy your API Key into **AI & Services → Giphy API Key**.

---

## Privacy & Security

- Text is sent **only** to the AI provider you configure, and **only** when you tap an AI tool.
- Password fields (`TYPE_TEXT_VARIATION_PASSWORD`, `VISIBLE_PASSWORD`, `WEB_PASSWORD`, `NUMBER_VARIATION_PASSWORD`) automatically hide the AI toolbar and disable suggestions, learning, and clipboard capture.
- Incognito mode disables word learning, clipboard history, and AI chat history.
