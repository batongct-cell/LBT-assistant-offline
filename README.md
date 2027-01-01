# LBT Assistant Offline — v1.0.1
Android native Java UI, minimum Android 12 (API 31), compile/target API 35.
Uses Google ML Kit on-device text translation and bundled text recognition (Latin, Chinese, Japanese, Korean), Android's on-device SpeechRecognizer and offline TTS voices. No login/API key. English is the ML Kit pivot; translation quality may vary. App does not store audio. Translation history can be disabled or deleted.
## Build
Install Android Studio, Android SDK 35, build-tools 35.0.0, and JDK 17 or 21. Set SDK location in Android Studio (or ANDROID_HOME). Open this folder, sync Gradle and Build > Build APK(s). CLI: Gradle 8.9, `gradle assembleDebug`. APK: app/build/outputs/apk/debug/app-debug.apk. GitHub Actions workflow included; upload source files to a private repo, run workflow, download artifact.
## Use
1. Open Models, download Vietnamese and the desired target language online. English is built-in. Check installed models. For each language request speech download (Android 13+ if supported) and offline voice via device TTS settings. Some devices do not provide offline voice recognition for every language; text and phrasebook are always the fallback when downloaded.
2. Test **in airplane mode** on the Samsung S24 Ultra. Type two directions; test both microphones and speaker. Auto-turn alternates after translation playback; stop explicitly. Requires a working device recognizer and offline voice.
3. OCR: use image selection or camera thumbnail, choose script. Check and edit OCR text before translation. Camera thumbnail quality is limited. No automatic script detection.
4. Explore: 18 bilingual entries, searchable Vietnamese/English, bilingual/one-language mode, offline narration if voices installed, external map search and source links (map needs a suitable app; map data not embedded).
5. Quick phrases: 32 entries with Vietnamese, English, Mandarin, Japanese, Korean; third language follows right-hand conversation choice.
6. Updates: translation-model provider does not expose exact versions; refresh installed list or manually remove/redownload models. Travel data: set your own HTTPS manifest URL (none hosted by default); version + SHA256 checked, user confirms before apply. See updates/make_manifest.py. The checksum detects file corruption; trusted HTTPS host is necessary as there is no separate signing key.
7. The app does not contain photographs or offline maps, and does not promise verified real-time prices or opening hours. Content is introductory; confirm any visit details locally. Sources in each record. 
## Device QA checklist
- Install debug APK; switch VI/EN, dark theme, rotate screen and check Android back navigation.
- With network: download vi, zh, ja, ko; check pack list; delete and re-download; speech setup.
- Airplane mode: type and translate vi↔en/zh/ja/ko; speak two turns; no cloud fallback; missing offline voice must show error.
- Camera/selected photo: OCR and manually review, then translate.
- Phrase filters, search, text resize, voice; travel search + bilingual mode; map intents.
- Update test using a HTTPS-hosted manifest, valid newer dataset, invalid checksum, older revision and unavailable server. History off and clear; check app relaunch.
- Test in a noisy cafe, then in quiet room. Review translation accuracy with native speakers before live service. Never rely solely on translation for safety-critical details.
## Release
Debug build is for testing only, not Play Store production. Use owner-controlled release signing key for official releases. No independent Whisper model or automatic continuous listening; Android device on-device recognizer is used. Turn-taking auto mode depends on successful offline TTS.


### V1.0.1 — đàm thoại
- Gói mic Vosk tải riêng cho Việt, Anh, Trung, Nhật, Hàn, từ https://alphacephei.com/vosk/models (Apache 2.0); không gửi âm thanh qua mạng. Các ngôn ngữ khác dùng Android on-device recognizer.
- Nhấn mic của người nói, dừng khi nói xong; nhận dạng, dịch và tự đọc bản dịch. Nút loa cho cả hai ngôn ngữ. Giọng đọc TTS offline của Android phải cài riêng.
