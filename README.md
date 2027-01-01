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


## 1.1.0 – AI Voice
- **AI accuracy** (default): Vietnamese uses quantized PhoWhisper Small; English,
  Chinese, Japanese, Korean and other supported languages use one shared multilingual
  Whisper Small. Downloads are about 190 MB each, HTTPS + SHA-256 verification.
  No audio is uploaded; recognition uses a native whisper.cpp CPU engine.
- **Quick**: previous Vosk models; **device mic**: Android on-device recognition.
- Noise suppression is requested if supported, with adaptive silence detection;
  manual Finish speaking remains available. Review before translating is optional.
  The source sentence can also be corrected after translation.
- The APK supports arm64-v8a and x86_64, Android 12+. Install Android NDK
  28.2.13676358 and CMake 3.22.1 to build. CMake fetches whisper.cpp v1.8.2
  from https://github.com/ggml-org/whisper.cpp (MIT).
- PhoWhisper: Thanh-Thien Le, Linh The Nguyen and Dat Quoc Nguyen,
  *PhoWhisper: Automatic Speech Recognition for Vietnamese*, ICLR Tiny Papers 2024.
  Source checkpoint and BSD-3-Clause license: https://github.com/VinAIResearch/PhoWhisper.
  Quantized GGML weights from https://huggingface.co/byteview-co/zizi-models
  (only ggml-phowhisper-small-q5_1.bin, not proprietary Zizi weights).
  Whisper (MIT): https://github.com/openai/whisper; converted GGML weights:
  https://huggingface.co/ggerganov/whisper.cpp. Models are separately downloaded,
  not bundled in the APK.
- Device acceptance: download both AI models, translation models and offline
  text-to-speech voices. Turn on airplane mode; test each direction for Vietnamese,
  English, Mandarin, Japanese and Korean in a quiet environment, then cafe noise.
  Check transcription, translation, voice, manual Finish, cancellation and correction.
  Do not claim benchmark accuracy from build-only checks. Log observed errors and latency.


## 1.2.0 – Hybrid AI (no company server)
- Default Auto mode checks Android's validated Internet capability and requests
  explicit consent before enabling the system's network-preferred recognizer.
  Android chooses its own recognition provider, which may process locally or
  remotely; the app cannot force or verify cloud processing. The text translation
  remains local ML Kit and speech playback remains local TTS. No API key, company
  server, or paid Cloud Translation API is required or configured.
- If the network disappears or the recognizer fails/times out, the app switches
  to the configured local engine. It may ask the user to repeat because Android
  system recognition does not expose the complete recorded audio stream.
- Optional Whisper Base multilingual Q5_1 (~60 MB) uses a SHA-256-verified
  official whisper.cpp conversion, and can be used for Vietnamese too at
  potentially reduced accuracy. PhoWhisper Small is retained for Vietnamese.
- Native model preparation overlaps the microphone recording; keep up to two
  models on high-RAM devices, one when memory-constrained; release on memory
  pressure. ML Kit clients are reused for up to two translation directions.
  Silence threshold is 1.1s; actual performance and accuracy require device tests.
- Test with consent declined, consent accepted, connected/disconnected Wi-Fi,
  airplane mode, missing packs, each language direction, and provider errors.
  No serverless Cloud Pro or direct online text translation in this version.
